package com.aiphone.assistant.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.graphics.Color
import com.aiphone.assistant.ui.design.AppShapes
import com.aiphone.assistant.ui.design.AppTypography
import com.aiphone.assistant.ui.design.DarkAccents
import com.aiphone.assistant.ui.design.Ink
import com.aiphone.assistant.ui.design.LightAccents
import com.aiphone.assistant.ui.design.LocalAppAccents
import com.aiphone.assistant.ui.design.Paper

private val LightScheme: ColorScheme = lightColorScheme(
    primary = Paper.accent,
    onPrimary = Color.White,
    primaryContainer = Paper.accentSoft,
    onPrimaryContainer = Paper.accentDeep,
    inversePrimary = Ink.accent,
    secondary = Paper.inkSecondary,
    onSecondary = Color.White,
    secondaryContainer = Paper.sunken,
    onSecondaryContainer = Paper.ink,
    tertiary = Paper.info,
    onTertiary = Color.White,
    tertiaryContainer = Paper.infoSoft,
    onTertiaryContainer = Paper.accentDeep,
    background = Paper.canvas,
    onBackground = Paper.ink,
    surface = Paper.surface,
    onSurface = Paper.ink,
    surfaceVariant = Paper.sunken,
    onSurfaceVariant = Paper.inkSecondary,
    surfaceTint = Paper.accent,
    inverseSurface = Ink.sunken,
    inverseOnSurface = Ink.ink,
    error = Paper.danger,
    onError = Color.White,
    errorContainer = Paper.dangerSoft,
    onErrorContainer = Color(0xFF601410),
    outline = Paper.outlineStrong,
    outlineVariant = Paper.outline,
    scrim = Color.Black,
).copy(
    surfaceBright = Paper.surface,
    surfaceDim = Paper.sunken,
    surfaceContainerLowest = Color.White,
    surfaceContainerLow = Paper.canvas,
    surfaceContainer = Paper.sunken,
    surfaceContainerHigh = Color(0xFFE9EAEC),
    surfaceContainerHighest = Paper.outline,
)

private val DarkScheme: ColorScheme = darkColorScheme(
    primary = Ink.accent,
    onPrimary = Color(0xFF062E6F),
    primaryContainer = Ink.accentSoft,
    onPrimaryContainer = Ink.accentDeep,
    inversePrimary = Paper.accent,
    secondary = Ink.inkSecondary,
    onSecondary = Color(0xFF303030),
    secondaryContainer = Ink.sunken,
    onSecondaryContainer = Ink.ink,
    tertiary = Ink.info,
    onTertiary = Color(0xFF062E6F),
    tertiaryContainer = Ink.infoSoft,
    onTertiaryContainer = Ink.accentDeep,
    background = Ink.canvas,
    onBackground = Ink.ink,
    surface = Ink.surface,
    onSurface = Ink.ink,
    surfaceVariant = Ink.sunken,
    onSurfaceVariant = Ink.inkSecondary,
    surfaceTint = Ink.accent,
    inverseSurface = Ink.ink,
    inverseOnSurface = Ink.canvas,
    error = Ink.danger,
    onError = Color(0xFF601410),
    errorContainer = Ink.dangerSoft,
    onErrorContainer = Color(0xFFF9DEDC),
    outline = Ink.outlineStrong,
    outlineVariant = Ink.outline,
    scrim = Color.Black,
).copy(
    surfaceBright = Color(0xFF39393B),
    surfaceDim = Ink.canvas,
    surfaceContainerLowest = Color(0xFF0E0E0F),
    surfaceContainerLow = Color(0xFF1B1B1C),
    surfaceContainer = Ink.surface,
    surfaceContainerHigh = Color(0xFF282A2C),
    surfaceContainerHighest = Ink.sunken,
)

@Composable
fun AiPhoneTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit,
) {
    val scheme = if (darkTheme) DarkScheme else LightScheme
    val accents = if (darkTheme) DarkAccents else LightAccents

    CompositionLocalProvider(LocalAppAccents provides accents) {
        MaterialTheme(
            colorScheme = scheme,
            typography = AppTypography,
            shapes = AppShapes,
            content = content,
        )
    }
}
