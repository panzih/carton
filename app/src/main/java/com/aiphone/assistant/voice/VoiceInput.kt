package com.aiphone.assistant.voice

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.aiphone.assistant.llm.AsrClient
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** 语音输入的三态。界面只按这个画麦克风/进度条。 */
enum class VoicePhase {
    IDLE,
    RECORDING,
    TRANSCRIBING,
}

/** 开始录音时定格的配置：中途改设置不影响这一趟 */
data class VoiceConfig(
    val baseUrl: String,
    val apiKey: String,
    val allowPublicCleartext: Boolean,
    val useFreeModel: Boolean = false,
)

/**
 * 录音器的窄接口：[VoiceRecorder] 是唯一的生产实现，单测里可以换成假录音器，
 * 不必真的打开 AudioRecord。
 */
internal interface VoiceRecording {
    fun start(context: Context): Boolean
    fun elapsedSeconds(): Int
    fun stop(): ByteArray?
    fun cancel()
}

private class VoiceRecorderAdapter(private val delegate: VoiceRecorder) : VoiceRecording {
    override fun start(context: Context): Boolean = delegate.start(context)
    override fun elapsedSeconds(): Int = delegate.elapsedSeconds()
    override fun stop(): ByteArray? = delegate.stop()
    override fun cancel() = delegate.cancel()
}

private suspend fun transcribeViaAsr(wav: ByteArray, cfg: VoiceConfig): AsrClient.Result =
    withContext(Dispatchers.IO) {
        AsrClient.transcribe(
            baseUrl = cfg.baseUrl,
            apiKey = cfg.apiKey,
            wav = wav,
            allowPublicCleartext = cfg.allowPublicCleartext,
        )
    }

/**
 * 语音输入的界面状态与流程。
 *
 * 状态放在 Compose 的 [mutableStateOf] 里，因为它是**界面状态**：
 * 麦克风的颜色、"正在听 0:12"、"正在识别…"都直接读这里。
 *
 * ## 流程
 *
 *   IDLE --点麦克风--> RECORDING --再点/到 120 秒--> TRANSCRIBING --成功--> IDLE
 *                                                          └--失败--> IDLE + 提示
 *
 * 失败不弹对话框：一句提示条 + 一条运行日志就够了 —— 语音识别失败最常见的是
 * Key 没填、网络不通，用户改完再点一次即可，不值得打断整个界面。
 *
 * ## 取消
 *
 * 转写协程由 [transcribeJob] 跟踪：[cancel] 会直接取消它，并用 [generation]
 * （世代号）作废在飞的转写 —— 被取消的那一趟不再 onText / notify / 改状态，
 * 避免旧结果回填到输入框、或串进下一轮录音。
 */
class VoiceInputController private constructor(
    private val context: Context,
    private val scope: CoroutineScope,
    private val onText: (String) -> Unit,
    private val onEvent: (String) -> Unit,
    private val createRecording: () -> VoiceRecording,
    private val transcribe: suspend (ByteArray, VoiceConfig) -> AsrClient.Result,
) {

    constructor(
        context: Context,
        scope: CoroutineScope,
        onText: (String) -> Unit,
        onEvent: (String) -> Unit,
    ) : this(
        context = context,
        scope = scope,
        onText = onText,
        onEvent = onEvent,
        createRecording = { VoiceRecorderAdapter(VoiceRecorder()) },
        transcribe = ::transcribeViaAsr,
    )

    var phase by mutableStateOf(VoicePhase.IDLE)
        private set

    /** 已录秒数，给界面显示 */
    var seconds by mutableIntStateOf(0)
        private set

    /** 一次性提示（错误 / 结果），若干秒后自动消失 */
    var notice by mutableStateOf<String?>(null)
        private set

    private var recorder: VoiceRecording? = null
    private var ticker: Job? = null
    private var noticeJob: Job? = null
    private var transcribeJob: Job? = null
    private var config: VoiceConfig? = null

    /**
     * 转写的世代号。
     *
     * stop() 起协程时把当时的世代号记在闭包里；cancel() 或开始新录音会自增。
     * 在飞的旧协程在每个会改状态 / 回调的节点都核对一次，对不上就安静退出，
     * 不再 onText、notify，也不把新一趟的 phase / seconds 改乱。
     */
    private var generation = 0

    fun start(cfg: VoiceConfig) {
        if (phase != VoicePhase.IDLE) return

        if (cfg.useFreeModel) {
            notify(
                "语音输入只走 DeepSeek 官方接口：先到「设置 → 模型」切回自定义模型并填 API Key" +
                    "（免费通道不含语音识别）",
                log = true,
            )
            return
        }

        if (cfg.apiKey.isBlank()) {
            notify("语音输入需要 DeepSeek API Key：到「设置 → 模型」里填一个再试", log = true)
            return
        }

        val rec = createRecording()
        if (!rec.start(context)) {
            notify(
                "麦克风打不开：确认「权限」页的录音授权已开启，并检查是否被别的应用占用",
                log = true,
            )
            return
        }

        // 新一趟开始：上一趟残留的转写（若还有）一律作废
        generation++
        config = cfg
        recorder = rec
        phase = VoicePhase.RECORDING
        seconds = 0
        clearNotice()
        ticker = scope.launch {
            while (isActive && phase == VoicePhase.RECORDING) {
                delay(200)
                seconds = rec.elapsedSeconds()
                // 接口上限 120 秒，到了自动收尾，不让用户对着手机说到超时被拒
                if (seconds >= VoiceRecorder.MAX_SECONDS) {
                    stop()
                    break
                }
            }
        }
    }

    /** 结束录音并开始转写 */
    fun stop() {
        if (phase != VoicePhase.RECORDING) return
        phase = VoicePhase.TRANSCRIBING
        ticker?.cancel()
        ticker = null

        val rec = recorder
        val cfg = config
        recorder = null
        config = null
        if (rec == null || cfg == null) {
            phase = VoicePhase.IDLE
            return
        }

        val attempt = generation
        // 停录音要 join 读线程，转写要走网络 —— 两件都放 IO，
        // 不让主线程为了收尾卡住一帧。Job 要存下来，cancel() 才拦得住它。
        transcribeJob = scope.launch {
            try {
                val wav = withContext(Dispatchers.IO) { rec.stop() }
                if (attempt != generation) return@launch
                if (wav == null) {
                    phase = VoicePhase.IDLE
                    seconds = 0
                    notify("没有录到声音，请靠近麦克风再说一次", log = true)
                    return@launch
                }

                val result = transcribe(wav, cfg)
                // 转写期间可能已经 cancel() 或开了新一趟：结果作废，
                // 绝不能把上一轮的文字填进输入框 / 弹出提示。
                if (attempt != generation) return@launch
                when (result) {
                    is AsrClient.Result.Ok -> {
                        onText(result.text)
                        notify("已转成文字，确认或修改后点发送")
                    }

                    is AsrClient.Result.Fail -> notify(result.message, log = true)
                }
                // 仍是最新一趟才收尾；旧世代不得覆盖新一趟的状态
                if (attempt != generation) return@launch
                phase = VoicePhase.IDLE
                seconds = 0
            } finally {
                // 只清自己；旧协程的 finally 不能把新一趟的 Job 清掉
                if (transcribeJob === coroutineContext[Job]) transcribeJob = null
            }
        }
    }

    /** 离开界面 / Activity 销毁：丢弃当前录音与在飞的转写，不留后台线程 */
    fun cancel() {
        transcribeJob?.cancel()
        transcribeJob = null
        generation++
        ticker?.cancel()
        ticker = null
        recorder?.cancel()
        recorder = null
        config = null
        phase = VoicePhase.IDLE
        seconds = 0
        clearNotice()
    }

    private fun clearNotice() {
        noticeJob?.cancel()
        noticeJob = null
        notice = null
    }

    private fun notify(message: String, log: Boolean = false) {
        notice = message
        if (log) onEvent(message)
        noticeJob?.cancel()
        noticeJob = scope.launch {
            delay(8_000)
            if (notice == message) notice = null
        }
    }

    internal companion object {
        /**
         * 单测入口：换掉真实录音器与真实 ASR 请求，状态机 / 世代号逻辑与
         * 生产路径完全一致。生产代码只用公开构造器。
         */
        fun forTest(
            context: Context,
            scope: CoroutineScope,
            onText: (String) -> Unit,
            onEvent: (String) -> Unit,
            createRecording: () -> VoiceRecording,
            transcribe: suspend (ByteArray, VoiceConfig) -> AsrClient.Result,
        ): VoiceInputController = VoiceInputController(
            context, scope, onText, onEvent, createRecording, transcribe,
        )
    }
}
