package com.aiphone.assistant.ui

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTextInput
import com.aiphone.assistant.ui.theme.AiPhoneTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class UiSmokeTest {
    @get:Rule
    val compose = createComposeRule()

    @Test
    fun primaryNavigation_opensAllFourDestinations() {
        var selected by mutableStateOf(Screen.CONTROL)
        compose.setContent {
            AiPhoneTheme {
                AppShell(selected = selected, onNavigate = { selected = it }) {
                    androidx.compose.material3.Text(selected.name)
                }
            }
        }

        listOf(Screen.SCHEDULES, Screen.PERMISSIONS, Screen.SETTINGS, Screen.CONTROL).forEach {
            compose.onNodeWithTag("nav_${it.name}").performClick()
            assertEquals(it, selected)
            compose.onNodeWithTag("nav_${it.name}").assertIsDisplayed()
        }
    }

    @Test
    fun mainComposer_submitsCurrentInput() {
        var submitted = 0
        compose.setContent {
            AiPhoneTheme {
                MainScreen(
                    state = MainUiState(input = "打开设置", authorized = true),
                    onInputChange = {},
                    onSubmit = { submitted++ },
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

        compose.onNodeWithTag("send_task").performClick()
        assertEquals(1, submitted)
    }

    @Test
    fun runningControls_invokePauseAndStop() {
        var paused = 0
        var stopped = 0
        compose.setContent {
            AiPhoneTheme {
                MainScreen(
                    state = MainUiState(
                        isRunning = true,
                        progress = "AI 正在执行 · 第 1 / 99 步",
                        logs = listOf(LogEntry("1", LogKind.RESULT, "已打开设置")),
                    ),
                    onInputChange = {},
                    onSubmit = {},
                    onVoiceClick = {},
                    onStop = { stopped++ },
                    onPauseToggle = { paused++ },
                    isPaused = false,
                    onRecording = {},
                    onNewConversation = {},
                    onPermissionsClick = {},
                    onAboutClick = {},
                )
            }
        }

        compose.onNodeWithTag("pause_task").performClick()
        compose.onNodeWithTag("stop_task").performClick()
        assertEquals(1, paused)
        assertEquals(1, stopped)
    }

    @Test
    fun permissionAction_opensAccessibilitySettings() {
        var opened = 0
        compose.setContent {
            AiPhoneTheme {
                PermissionsScreen(
                    state = MainUiState(),
                    onSettingsChange = {},
                    onGotoAccessibility = { opened++ },
                    onOpenOverlaySettings = {},
                    onRequestNotification = {},
                    onRequestExactAlarm = {},
                    onShizukuClick = {},
                    onRequestMicrophone = {},
                )
            }
        }

        compose.onNodeWithTag("permission_action_无障碍服务")
            .performSemanticsAction(SemanticsActions.OnClick)
        assertEquals(1, opened)
    }

    @Test
    fun scheduleForm_addsEnteredTask() {
        val additions = mutableListOf<String>()
        compose.setContent {
            AiPhoneTheme {
                ScheduleScreen(
                    state = MainUiState(),
                    onAdd = { task, _, _, _, _ -> additions += task },
                    onToggle = { _, _ -> },
                    onDelete = {},
                )
            }
        }

        compose.onNodeWithTag("schedule_task_input").performTextInput("查看天气")
        compose.waitForIdle()
        compose.onNodeWithTag("schedule_add").performScrollTo().assertIsEnabled()
        compose.onNodeWithTag("schedule_add").performSemanticsAction(SemanticsActions.OnClick)
        assertEquals(listOf("查看天气"), additions)
    }
}
