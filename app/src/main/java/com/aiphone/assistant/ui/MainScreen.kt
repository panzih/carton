package com.aiphone.assistant.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.AddComment
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.FiberManualRecord
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material.icons.filled.TaskAlt
import androidx.compose.material.icons.filled.TouchApp
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.aiphone.assistant.R
import com.aiphone.assistant.ui.design.AppAlertDialog
import com.aiphone.assistant.ui.design.AppButton
import com.aiphone.assistant.ui.design.AppTheme
import com.aiphone.assistant.ui.design.ButtonVariant
import com.aiphone.assistant.ui.design.Radius
import com.aiphone.assistant.ui.design.Size
import com.aiphone.assistant.ui.design.Space
import com.aiphone.assistant.ui.design.Tone
import com.aiphone.assistant.voice.VoicePhase

@Composable
fun MainScreen(
    state: MainUiState,
    onInputChange: (String) -> Unit,
    onSubmit: () -> Unit,
    onVoiceClick: () -> Unit,
    onStop: () -> Unit,
    onPauseToggle: () -> Unit,
    isPaused: Boolean,
    supplementTick: Long = 0L,
    onRecording: () -> Unit,
    onNewConversation: () -> Unit,
    onPermissionsClick: () -> Unit,
    onAboutClick: () -> Unit,
) {
    var showClearConfirm by remember { mutableStateOf(false) }

    Scaffold(
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            MainTopBar(
                state = state,
                recordingEntry = state.settings.recordingEntry,
                onNewConversation = { showClearConfirm = true },
                onRecording = onRecording,
                onAbout = onAboutClick,
            )
        },
        bottomBar = {
            Composer(
                value = state.input,
                onValueChange = onInputChange,
                onSubmit = onSubmit,
                onVoiceClick = onVoiceClick,
                voiceEnabled = state.settings.voiceInput,
                voicePhase = state.voicePhase,
                voiceSeconds = state.voiceSeconds,
                voiceNotice = state.voiceNotice,
                onStop = onStop,
                onPauseToggle = onPauseToggle,
                isRunning = state.isRunning,
                isPaused = isPaused,
                supplementTick = supplementTick,
                runningHint = state.progress.ifBlank { stringResource(R.string.running_hint) },
            )
        },
    ) { innerPadding ->
        Box(modifier = Modifier.fillMaxSize().padding(innerPadding)) {
            val nothingToShow = state.logs.all { it.kind == LogKind.SYSTEM }
            if (nothingToShow) {
                Welcome(
                    state = state,
                    onSuggestion = onInputChange,
                    onPermissionsClick = onPermissionsClick,
                )
            } else {
                Conversation(
                    state = state,
                    onSuggestion = onInputChange,
                    modifier = Modifier.fillMaxSize(),
                )
            }
        }
    }

    if (showClearConfirm) {
        AppAlertDialog(
            title = "新开对话",
            body = "确定清空当前对话和操作记录、新开一段吗？此操作不可撤销。",
            confirmText = "清空并新开",
            confirmDestructive = true,
            onConfirm = {
                showClearConfirm = false
                onNewConversation()
            },
            onDismiss = { showClearConfirm = false },
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun MainTopBar(
    state: MainUiState,
    recordingEntry: Boolean,
    onNewConversation: () -> Unit,
    onRecording: () -> Unit,
    onAbout: () -> Unit,
) {
    var menuOpen by remember { mutableStateOf(false) }
    TopAppBar(
        title = {
            Column {
                Text(
                    text = stringResource(R.string.app_name),
                    style = MaterialTheme.typography.titleLarge,
                )
                Text(
                    text = buildString {
                        append(if (state.settings.useFreeModel) "免费通道 Beta · " else "自定义模型 · ")
                        append(state.settings.modelName.ifBlank { "还没选模型" })
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        },
        navigationIcon = {
            Box(
                modifier = Modifier.padding(start = Space.lg).size(36.dp),
                contentAlignment = Alignment.Center,
            ) {
                Image(
                    painter = painterResource(R.drawable.ic_box_logo),
                    contentDescription = stringResource(R.string.main_logo_desc),
                    modifier = Modifier.size(28.dp),
                    colorFilter = ColorFilter.tint(MaterialTheme.colorScheme.primary),
                )
            }
        },
        actions = {
            IconButton(
                onClick = onNewConversation,
                enabled = state.logs.isNotEmpty(),
                modifier = Modifier.testTag("new_conversation"),
            ) {
                Icon(Icons.Filled.AddComment, contentDescription = "新开对话")
            }
            Box {
                IconButton(onClick = { menuOpen = true }) {
                    Icon(Icons.Filled.MoreVert, contentDescription = "更多操作")
                }
                DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                    if (recordingEntry) {
                        DropdownMenuItem(
                            text = { Text(stringResource(R.string.drawer_recording)) },
                            leadingIcon = { Icon(Icons.Filled.FiberManualRecord, null) },
                            onClick = {
                                menuOpen = false
                                onRecording()
                            },
                        )
                    }
                    DropdownMenuItem(
                        text = { Text(stringResource(R.string.drawer_about)) },
                        leadingIcon = { Icon(Icons.Filled.Info, null) },
                        onClick = {
                            menuOpen = false
                            onAbout()
                        },
                    )
                }
            }
        },
        colors = TopAppBarDefaults.topAppBarColors(
            containerColor = MaterialTheme.colorScheme.background,
        ),
    )
}

private val SUGGESTIONS = listOf(
    "打开设置，看看还剩多少存储空间",
    "看看今天天气，顺便提醒我带伞",
    "把屏幕亮度调到最高",
)

@Composable
private fun Welcome(
    state: MainUiState,
    onSuggestion: (String) -> Unit,
    onPermissionsClick: () -> Unit,
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(Space.xl),
        verticalArrangement = Arrangement.spacedBy(Space.md),
    ) {
        state.logs.filter { it.kind == LogKind.SYSTEM }.takeLast(2).forEach { entry ->
            item(key = "sys-${entry.id}") {
                QuietLine(Icons.Filled.Info, Tone.Neutral, entry.label, entry.text)
            }
        }
        item {
            Column(modifier = Modifier.padding(vertical = Space.lg)) {
                Surface(
                    color = MaterialTheme.colorScheme.primaryContainer,
                    shape = MaterialTheme.shapes.large,
                ) {
                    Image(
                        painter = painterResource(R.drawable.ic_box_logo),
                        contentDescription = null,
                        modifier = Modifier.padding(Space.md).size(40.dp),
                        colorFilter = ColorFilter.tint(MaterialTheme.colorScheme.primary),
                    )
                }
                Spacer(Modifier.height(Space.xl))
                Text(
                    text = "说一句话，剩下的交给它",
                    style = MaterialTheme.typography.headlineMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Spacer(Modifier.height(Space.sm))
                Text(
                    text = "AI 在你的手机上点、滑、输入，每一步都看得见。",
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        if (!state.authorized) {
            item {
                Card(
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.errorContainer,
                    ),
                ) {
                    Column(modifier = Modifier.padding(Space.lg)) {
                        Text(
                            text = "先开启无障碍服务",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onErrorContainer,
                        )
                        Spacer(Modifier.height(Space.xs))
                        Text(
                            text = "AI 需要它读取屏幕和点击按钮，授权后就能开始。",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onErrorContainer,
                        )
                        Spacer(Modifier.height(Space.md))
                        AppButton(
                            text = "去开启",
                            onClick = onPermissionsClick,
                            modifier = Modifier.testTag("open_permissions"),
                        )
                    }
                }
            }
        }
        item {
            Text(
                text = "试试这样说",
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.padding(top = Space.sm),
            )
        }
        items(SUGGESTIONS) { text ->
            SuggestionRow(text = text, onClick = { onSuggestion(text) })
        }
    }
}

@Composable
private fun SuggestionRow(text: String, onClick: () -> Unit) {
    OutlinedCard(onClick = onClick, modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.padding(horizontal = Space.lg, vertical = Space.md),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = text,
                style = MaterialTheme.typography.bodyLarge,
                modifier = Modifier.weight(1f),
            )
            Spacer(Modifier.width(Space.md))
            Icon(
                imageVector = Icons.Filled.ChevronRight,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun Conversation(
    state: MainUiState,
    onSuggestion: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val logs = state.logs
    val listState = rememberLazyListState()
    val atTail by remember {
        derivedStateOf {
            val info = listState.layoutInfo
            val newest = info.visibleItemsInfo.firstOrNull()
            newest != null && newest.index == 0 && newest.offset >= info.viewportStartOffset
        }
    }
    val wasAtTail = atTail

    LaunchedEffect(logs.size) {
        if (logs.isNotEmpty() && wasAtTail && listState.layoutInfo.totalItemsCount > 0) {
            listState.animateScrollToItem(0)
        }
    }
    LaunchedEffect(state.isRunning) {
        if (state.isRunning && listState.layoutInfo.totalItemsCount > 0) {
            listState.scrollToItem(0)
        }
    }

    LazyColumn(
        state = listState,
        modifier = modifier,
        reverseLayout = true,
        contentPadding = PaddingValues(Space.lg),
        verticalArrangement = Arrangement.spacedBy(Space.sm),
    ) {
        if (state.suggestions.isNotEmpty()) {
            item(key = "suggestions") {
                SuggestionBlock(items = state.suggestions, onPick = onSuggestion)
            }
        }
        items(logs.asReversed(), key = { it.id }) { entry -> LogEntryRow(entry) }
    }
}

@Composable
private fun SuggestionBlock(items: List<String>, onPick: (String) -> Unit) {
    Column(
        modifier = Modifier.fillMaxWidth().padding(top = Space.md),
        verticalArrangement = Arrangement.spacedBy(Space.sm),
    ) {
        Text(
            text = "接下来你可能想做什么",
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.primary,
        )
        items.forEach { text -> SuggestionRow(text = text, onClick = { onPick(text) }) }
    }
}

private val USER_SIDE_LABELS = setOf(LABEL_COMMAND, LABEL_SCHEDULE)
private val ROUTINE_STEP_LABEL = Regex("^第 \\d+ 步( · (思考|动作))?$")
private val STATUS_STEP_LABEL = Regex("^第 \\d+ 步$")

@Composable
private fun LogEntryRow(entry: LogEntry) {
    val caption = entry.label?.takeIf { !ROUTINE_STEP_LABEL.matches(it) }
    val status = entry.kind == LogKind.THOUGHT &&
        entry.label != null && STATUS_STEP_LABEL.matches(entry.label)
    when {
        caption != null && caption in USER_SIDE_LABELS ->
            CommandBubble(text = entry.text, caption = caption)
        status -> QuietLine(Icons.Filled.Sync, Tone.Neutral, null, entry.text)
        entry.kind == LogKind.THOUGHT -> Narration(entry.text, caption)
        else -> QuietLine(
            icon = when (entry.kind) {
                LogKind.ACTION -> Icons.Filled.TouchApp
                LogKind.RESULT -> Icons.Filled.TaskAlt
                LogKind.ERROR -> Icons.Filled.ErrorOutline
                else -> Icons.Filled.Info
            },
            tone = when (entry.kind) {
                LogKind.ERROR -> Tone.Negative
                LogKind.RESULT -> Tone.Positive
                LogKind.ACTION -> Tone.Info
                else -> Tone.Neutral
            },
            title = caption,
            body = entry.text,
        )
    }
}

@Composable
private fun Narration(text: String, caption: String?) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = Space.sm),
        verticalAlignment = Alignment.Top,
    ) {
        Surface(
            color = MaterialTheme.colorScheme.primaryContainer,
            shape = CircleShape,
        ) {
            Icon(
                imageVector = Icons.Filled.AutoAwesome,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onPrimaryContainer,
                modifier = Modifier.padding(6.dp).size(Size.iconSm),
            )
        }
        Spacer(Modifier.width(Space.md))
        Column(modifier = Modifier.weight(1f)) {
            if (caption != null) {
                Text(
                    text = caption,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary,
                )
                Spacer(Modifier.height(Space.xxs))
            }
            // 模型会输出 **加粗**、列表、`代码` 等 Markdown；以前直接 Text
            // 原样显示成星号（2026-12-18 截图里 `**纸盒**` 就是）。这里走
            // 统一的块级 + 行内 Markdown 渲染。
            MarkdownText(text = text, style = MaterialTheme.typography.bodyLarge)
        }
    }
}

@Composable
private fun QuietLine(icon: ImageVector, tone: Tone, title: String?, body: String) {
    val color = when (tone) {
        Tone.Neutral -> MaterialTheme.colorScheme.onSurfaceVariant
        Tone.Positive -> AppTheme.accents.success
        Tone.Warning -> AppTheme.accents.warning
        Tone.Negative -> MaterialTheme.colorScheme.error
        Tone.Info -> MaterialTheme.colorScheme.primary
    }
    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = Space.xs),
        verticalAlignment = Alignment.Top,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = color,
            modifier = Modifier.padding(top = 2.dp).size(Size.iconSm),
        )
        Spacer(Modifier.width(Space.sm))
        Column(modifier = Modifier.weight(1f)) {
            if (title != null) {
                Text(text = title, style = MaterialTheme.typography.labelMedium, color = color)
            }
            // 任务结论（QuietLine 的 body）也是模型生成的 Markdown；
            // 错误/系统提示是纯文本，MarkdownText 会原样保留。
            MarkdownText(text = body, style = MaterialTheme.typography.bodyMedium, color = color)
        }
    }
}

@Composable
private fun CommandBubble(text: String, caption: String) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = Space.sm),
        horizontalArrangement = Arrangement.End,
    ) {
        Spacer(Modifier.width(48.dp))
        Surface(
            color = MaterialTheme.colorScheme.primaryContainer,
            contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
            shape = RoundedCornerShape(
                topStart = Radius.lg,
                topEnd = Radius.lg,
                bottomStart = Radius.lg,
                bottomEnd = Radius.xs,
            ),
            modifier = Modifier.weight(1f, fill = false),
        ) {
            Column(modifier = Modifier.padding(horizontal = Space.lg, vertical = Space.md)) {
                if (caption != LABEL_COMMAND) {
                    Text(text = caption, style = MaterialTheme.typography.labelMedium)
                    Spacer(Modifier.height(Space.xxs))
                }
                Text(text = text, style = MaterialTheme.typography.bodyLarge)
            }
        }
    }
}

@Composable
private fun Composer(
    value: String,
    onValueChange: (String) -> Unit,
    onSubmit: () -> Unit,
    onVoiceClick: () -> Unit,
    voiceEnabled: Boolean,
    voicePhase: VoicePhase,
    voiceSeconds: Int,
    voiceNotice: String?,
    onStop: () -> Unit,
    onPauseToggle: () -> Unit,
    isRunning: Boolean,
    isPaused: Boolean,
    supplementTick: Long,
    runningHint: String,
) {
    val inputFocus = remember { FocusRequester() }
    val keyboard = LocalSoftwareKeyboardController.current
    LaunchedEffect(supplementTick) {
        if (supplementTick == 0L) return@LaunchedEffect
        runCatching { inputFocus.requestFocus() }
        keyboard?.show()
    }

    Surface(
        color = MaterialTheme.colorScheme.surfaceContainer,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .windowInsetsPadding(WindowInsets.ime)
                .windowInsetsPadding(WindowInsets.displayCutout),
        ) {
            if (voicePhase != VoicePhase.IDLE || voiceNotice != null) {
                VoiceStrip(voicePhase, voiceSeconds, voiceNotice)
            }
            if (isRunning) {
                RunningStrip(isPaused, runningHint, onPauseToggle, onStop)
            }
            Row(
                modifier = Modifier.padding(horizontal = Space.md, vertical = Space.md),
                verticalAlignment = Alignment.Bottom,
            ) {
                OutlinedTextField(
                    value = value,
                    onValueChange = onValueChange,
                    modifier = Modifier.weight(1f).focusRequester(inputFocus).testTag("task_input"),
                    placeholder = {
                        Text(
                            stringResource(
                                if (isRunning && isPaused) R.string.input_hint_paused
                                else R.string.input_hint
                            )
                        )
                    },
                    maxLines = 4,
                    shape = MaterialTheme.shapes.medium,
                    textStyle = MaterialTheme.typography.bodyLarge,
                    keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(imeAction = ImeAction.Send),
                    keyboardActions = androidx.compose.foundation.text.KeyboardActions(onSend = { onSubmit() }),
                )
                Spacer(Modifier.width(Space.sm))
                if (voiceEnabled) {
                    VoiceButton(voicePhase, onVoiceClick)
                    Spacer(Modifier.width(Space.sm))
                }
                if (!isRunning || isPaused) {
                    FilledIconButton(
                        onClick = onSubmit,
                        enabled = value.isNotBlank(),
                        modifier = Modifier.size(Size.touchTarget).testTag("send_task"),
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.Send,
                            contentDescription = stringResource(R.string.input_send),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun VoiceButton(phase: VoicePhase, onClick: () -> Unit) {
    val recording = phase == VoicePhase.RECORDING
    FilledTonalIconButton(
        onClick = onClick,
        enabled = phase != VoicePhase.TRANSCRIBING,
        colors = IconButtonDefaults.filledTonalIconButtonColors(
            containerColor = if (recording) MaterialTheme.colorScheme.error
            else MaterialTheme.colorScheme.surfaceContainerHighest,
            contentColor = if (recording) MaterialTheme.colorScheme.onError
            else MaterialTheme.colorScheme.onSurfaceVariant,
        ),
        modifier = Modifier.size(Size.touchTarget),
    ) {
        if (phase == VoicePhase.TRANSCRIBING) {
            CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
        } else {
            Icon(
                imageVector = if (recording) Icons.Filled.Stop else Icons.Filled.Mic,
                contentDescription = stringResource(
                    if (recording) R.string.input_voice_stop else R.string.input_voice_start
                ),
            )
        }
    }
}

@Composable
private fun VoiceStrip(phase: VoicePhase, seconds: Int, notice: String?) {
    val recording = phase == VoicePhase.RECORDING
    val transcribing = phase == VoicePhase.TRANSCRIBING
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(
                if (recording) MaterialTheme.colorScheme.errorContainer
                else MaterialTheme.colorScheme.surfaceContainerHigh
            )
            .padding(horizontal = Space.lg, vertical = Space.sm),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        when {
            recording -> Box(
                Modifier.size(8.dp).background(MaterialTheme.colorScheme.error, CircleShape)
            )
            transcribing -> CircularProgressIndicator(
                modifier = Modifier.size(16.dp),
                strokeWidth = 2.dp,
            )
            else -> Icon(Icons.Filled.Mic, null, tint = MaterialTheme.colorScheme.error)
        }
        Spacer(Modifier.width(Space.sm))
        Text(
            text = when {
                recording -> "正在听… ${voiceTime(seconds)} · 点麦克风结束"
                transcribing -> "正在识别…"
                else -> notice.orEmpty()
            },
            style = MaterialTheme.typography.bodyMedium,
            color = if (!recording && !transcribing) MaterialTheme.colorScheme.error
            else MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 3,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

private fun voiceTime(total: Int): String {
    val safe = total.coerceAtLeast(0)
    return "${safe / 60}:" + (safe % 60).toString().padStart(2, '0')
}

@Composable
private fun RunningStrip(
    isPaused: Boolean,
    hint: String,
    onPauseToggle: () -> Unit,
    onStop: () -> Unit,
) {
    Card(
        modifier = Modifier.fillMaxWidth().padding(horizontal = Space.md, vertical = Space.xs),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
        ),
    ) {
        Column {
            if (!isPaused) {
                LinearProgressIndicator(
                    modifier = Modifier.fillMaxWidth(),
                    color = MaterialTheme.colorScheme.primary,
                    trackColor = Color.Transparent,
                )
            }
            Row(
                modifier = Modifier.padding(start = Space.lg, end = Space.lg, top = Space.md),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(
                    imageVector = if (isPaused) Icons.Filled.Pause else Icons.Filled.Sync,
                    contentDescription = null,
                    tint = if (isPaused) AppTheme.accents.warning else MaterialTheme.colorScheme.primary,
                )
                Spacer(Modifier.width(Space.sm))
                Text(
                    text = if (isPaused) stringResource(R.string.running_paused_hint) else hint,
                    style = MaterialTheme.typography.bodyMedium,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Row(
                modifier = Modifier.fillMaxWidth().padding(Space.md),
                horizontalArrangement = Arrangement.spacedBy(Space.sm),
            ) {
                FilledTonalButton(
                    onClick = onPauseToggle,
                    modifier = Modifier.weight(1f).testTag("pause_task"),
                ) {
                    Icon(
                        imageVector = if (isPaused) Icons.Filled.PlayArrow else Icons.Filled.Pause,
                        contentDescription = null,
                    )
                    Spacer(Modifier.width(Space.xs))
                    Text(stringResource(if (isPaused) R.string.input_resume else R.string.input_pause))
                }
                Button(
                    onClick = onStop,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.error,
                        contentColor = MaterialTheme.colorScheme.onError,
                    ),
                    modifier = Modifier.weight(1f).testTag("stop_task"),
                ) {
                    Icon(Icons.Filled.Stop, contentDescription = null)
                    Spacer(Modifier.width(Space.xs))
                    Text(stringResource(R.string.input_stop))
                }
            }
        }
    }
}
