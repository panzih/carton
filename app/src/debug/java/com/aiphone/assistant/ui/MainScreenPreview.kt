package com.aiphone.assistant.ui

import android.content.res.Configuration
import androidx.compose.runtime.Composable
import androidx.compose.ui.tooling.preview.Preview
import com.aiphone.assistant.ui.theme.AiPhoneTheme

@Preview(name = "任务页 · 浅色", showBackground = true, widthDp = 393, heightDp = 852)
@Composable
private fun MainScreenLightPreview() = MainScreenPreviewContent(dark = false)

@Preview(
    name = "任务页 · 深色",
    showBackground = true,
    widthDp = 393,
    heightDp = 852,
    uiMode = Configuration.UI_MODE_NIGHT_YES,
)
@Composable
private fun MainScreenDarkPreview() = MainScreenPreviewContent(dark = true)

@Composable
private fun MainScreenPreviewContent(dark: Boolean) {
    AiPhoneTheme(darkTheme = dark) {
        MainScreen(
            state = MainUiState(
                authorized = true,
                input = "",
                logs = listOf(
                    LogEntry("1", LogKind.ACTION, "打开设置，看看还剩多少存储空间", LABEL_COMMAND),
                    LogEntry("2", LogKind.THOUGHT, "我会先打开系统设置，再找到存储空间。"),
                    LogEntry("3", LogKind.RESULT, "已打开设置", "第 1 步 · 动作"),
                ),
                suggestions = listOf("查看应用占用空间", "清理下载目录"),
            ),
            onInputChange = {},
            onSubmit = {},
            onVoiceClick = {},
            onStop = {},
            onPauseToggle = {},
            isPaused = false,
            onRecording = {},
            onNewConversation = {},
            onPermissionsClick = {},
            onAboutClick = {},
        )
    }
}
