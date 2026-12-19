package com.aiphone.assistant.voice

import android.content.Context
import com.aiphone.assistant.llm.AsrClient
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withTimeout
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import kotlin.coroutines.Continuation
import kotlin.coroutines.resume
import kotlin.coroutines.suspendCoroutine

/**
 * `VoiceInputController` 的转写协程生命周期。
 *
 * 钉住：#14 的两条边界 ——
 *   1. cancel() 后，在飞的旧转写不许再 onText / notify / 改 phase；
 *   2. cancel() 后马上开始新录音，上一轮的结果不能串进这一轮。
 *
 * 用 `forTest` 注入假录音器和可控的挂起转写，不碰真的 AudioRecord / 网络。
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class VoiceInputControllerTest {

    private val cfg = VoiceConfig(
        baseUrl = "https://api.deepseek.com",
        apiKey = "sk-test",
        allowPublicCleartext = false,
    )

    private class FakeRecording : VoiceRecording {
        var starts = 0
        var cancels = 0
        var wav: ByteArray? = byteArrayOf(1, 2, 3)

        override fun start(context: Context): Boolean {
            starts++
            return true
        }

        override fun elapsedSeconds(): Int = 0

        override fun stop(): ByteArray? = wav

        override fun cancel() {
            cancels++
        }
    }

    @Test
    fun `转写中 cancel 的旧结果不 onText，状态保持 IDLE`() = runBlocking {
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
        val requests = Channel<Continuation<AsrClient.Result>>(Channel.UNLIMITED)
        val texts = mutableListOf<String>()
        val events = mutableListOf<String>()
        val c = VoiceInputController.forTest(
            context = RuntimeEnvironment.getApplication(),
            scope = scope,
            onText = { texts += it },
            onEvent = { events += it },
            createRecording = { FakeRecording() },
            transcribe = { _, _ ->
                // 非可取消挂起：模拟阻塞中的 HTTP 请求在 cancel 之后才跑完，
                // 协程的 cancellation 拦不住这一瞬 —— 要靠世代号把它作废。
                suspendCoroutine<AsrClient.Result> { requests.trySend(it) }
            },
        )

        c.start(cfg)
        c.stop()
        val stale = withTimeout(3_000) { requests.receive() }

        c.cancel()
        assertEquals(VoicePhase.IDLE, c.phase)
        assertEquals(0, c.seconds)
        assertNull(c.notice)

        stale.resume(AsrClient.Result.Ok("上一轮的文字"))

        assertTrue("旧结果不能填进输入框：$texts", texts.isEmpty())
        assertTrue("旧结果不能弹提示 / 写日志：$events", events.isEmpty())
        assertNull(c.notice)
        assertEquals(VoicePhase.IDLE, c.phase)
        assertEquals(0, c.seconds)
        scope.cancel()
    }

    @Test
    fun `cancel 后马上新录音，上一轮转写不会串进来`() = runBlocking {
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
        val requests = Channel<Continuation<AsrClient.Result>>(Channel.UNLIMITED)
        val texts = mutableListOf<String>()
        val c = VoiceInputController.forTest(
            context = RuntimeEnvironment.getApplication(),
            scope = scope,
            onText = { texts += it },
            onEvent = {},
            createRecording = { FakeRecording() },
            transcribe = { _, _ ->
                suspendCoroutine<AsrClient.Result> { requests.trySend(it) }
            },
        )

        c.start(cfg)
        c.stop()
        val first = withTimeout(3_000) { requests.receive() }

        c.cancel()
        // 用户马上又点了一次麦克风：新的一轮录音 / 转写
        c.start(cfg)
        assertEquals(VoicePhase.RECORDING, c.phase)
        c.stop()
        val second = withTimeout(3_000) { requests.receive() }

        // 上一轮的请求此时才返回：不许动新一轮的状态和输入框
        first.resume(AsrClient.Result.Ok("上一轮的文字"))
        assertTrue("上一轮的文字不能串进来：$texts", texts.isEmpty())
        assertEquals(VoicePhase.TRANSCRIBING, c.phase)

        second.resume(AsrClient.Result.Ok("新一轮的文字"))
        assertEquals(listOf("新一轮的文字"), texts)
        assertEquals(VoicePhase.IDLE, c.phase)
        assertEquals(0, c.seconds)
        assertEquals("已转成文字，确认或修改后点发送", c.notice)
        scope.cancel()
    }

    @Test
    fun `cancel 会取消在飞的转写 Job`() = runBlocking {
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
        val entered = CompletableDeferred<Unit>()
        val canceled = CompletableDeferred<Unit>()
        val c = VoiceInputController.forTest(
            context = RuntimeEnvironment.getApplication(),
            scope = scope,
            onText = {},
            onEvent = {},
            createRecording = { FakeRecording() },
            transcribe = { _, _ ->
                entered.complete(Unit)
                suspendCancellableCoroutine { cont ->
                    cont.invokeOnCancellation { canceled.complete(Unit) }
                }
            },
        )

        c.start(cfg)
        c.stop()
        assertEquals(VoicePhase.TRANSCRIBING, c.phase)
        // 等转写真正开始（withContext(Dispatchers.IO) 收完录音后才会进 transcribe）
        withTimeout(3_000) { entered.await() }

        c.cancel()
        withTimeout(3_000) { canceled.await() }
        assertTrue("transcribeJob 必须被 cancel() 取消", canceled.isCompleted)
        assertEquals(VoicePhase.IDLE, c.phase)
        assertNull(c.notice)
        scope.cancel()
    }

    @Test
    fun `转写成功正常回填文字并回到 IDLE`() = runBlocking {
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
        val requests = Channel<Continuation<AsrClient.Result>>(Channel.UNLIMITED)
        val texts = mutableListOf<String>()
        val c = VoiceInputController.forTest(
            context = RuntimeEnvironment.getApplication(),
            scope = scope,
            onText = { texts += it },
            onEvent = {},
            createRecording = { FakeRecording() },
            transcribe = { _, _ ->
                suspendCoroutine<AsrClient.Result> { requests.trySend(it) }
            },
        )

        c.start(cfg)
        assertEquals(VoicePhase.RECORDING, c.phase)
        c.stop()
        val pending = withTimeout(3_000) { requests.receive() }
        pending.resume(AsrClient.Result.Ok("上海今天天气怎么样？"))

        assertEquals(listOf("上海今天天气怎么样？"), texts)
        assertEquals(VoicePhase.IDLE, c.phase)
        assertEquals(0, c.seconds)
        assertEquals("已转成文字，确认或修改后点发送", c.notice)
        scope.cancel()
    }

    @Test
    fun `没录到声音时回到 IDLE 并提示重试`() = runBlocking {
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
        val events = mutableListOf<String>()
        val c = VoiceInputController.forTest(
            context = RuntimeEnvironment.getApplication(),
            scope = scope,
            onText = {},
            onEvent = { events += it },
            createRecording = { FakeRecording().apply { wav = null } },
            transcribe = { _, _ -> error("没录到声音时不应发转写请求") },
        )

        c.start(cfg)
        c.stop()
        // withContext(Dispatchers.IO) 里的 rec.stop() 返回后收尾；等它落到 IDLE
        withTimeout(3_000) {
            while (c.phase != VoicePhase.IDLE) delay(5)
        }
        assertEquals(VoicePhase.IDLE, c.phase)
        assertEquals(0, c.seconds)
        assertEquals("没有录到声音，请靠近麦克风再说一次", c.notice)
        assertEquals(listOf("没有录到声音，请靠近麦克风再说一次"), events)
        scope.cancel()
    }
}
