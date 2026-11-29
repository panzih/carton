package com.aiphone.assistant.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Forum
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag

private data class PrimaryDestination(
    val screen: Screen,
    val label: String,
    val icon: ImageVector,
)

private val primaryDestinations = listOf(
    PrimaryDestination(Screen.CONTROL, "任务", Icons.Filled.Forum),
    PrimaryDestination(Screen.SCHEDULES, "定时", Icons.Filled.Schedule),
    PrimaryDestination(Screen.PERMISSIONS, "权限", Icons.Filled.VerifiedUser),
    PrimaryDestination(Screen.SETTINGS, "设置", Icons.Filled.Settings),
)

@Composable
fun AppShell(
    selected: Screen,
    onNavigate: (Screen) -> Unit,
    content: @Composable () -> Unit,
) {
    val showPrimaryNavigation = primaryDestinations.any { it.screen == selected }
    Scaffold(
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        containerColor = MaterialTheme.colorScheme.background,
        bottomBar = {
            if (showPrimaryNavigation) {
                NavigationBar {
                    primaryDestinations.forEach { destination ->
                        NavigationBarItem(
                            selected = selected == destination.screen,
                            onClick = { onNavigate(destination.screen) },
                            icon = {
                                Icon(
                                    imageVector = destination.icon,
                                    contentDescription = destination.label,
                                )
                            },
                            label = { Text(destination.label) },
                            modifier = Modifier.testTag("nav_${destination.screen.name}"),
                        )
                    }
                }
            }
        },
    ) { innerPadding ->
        Box(modifier = Modifier.fillMaxSize().padding(innerPadding)) {
            content()
        }
    }
}
