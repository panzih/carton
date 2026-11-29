package com.aiphone.assistant.ui.design

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

/** Material 3 品牌色板。浅色与深色共用同一色相，不跟随壁纸变化。 */
internal object Paper {
    val canvas = Color(0xFFF8F9FA)
    val surface = Color(0xFFFFFFFF)
    val sunken = Color(0xFFF0F1F2)
    val outline = Color(0xFFE1E3E6)
    val outlineStrong = Color(0xFFC4C7C5)
    val ink = Color(0xFF1F1F1F)
    val inkSecondary = Color(0xFF5F6368)
    val inkTertiary = Color(0xFF747775)
    val accent = Color(0xFF0B57D0)
    val accentSoft = Color(0xFFD3E3FD)
    val accentDeep = Color(0xFF041E49)
    val danger = Color(0xFFB3261E)
    val dangerSoft = Color(0xFFF9DEDC)
    val warning = Color(0xFF795900)
    val warningSoft = Color(0xFFFFDEA5)
    val success = Color(0xFF146C2E)
    val successSoft = Color(0xFFC4EED0)
    val info = Color(0xFF0B57D0)
    val infoSoft = Color(0xFFD3E3FD)
}

internal object Ink {
    val canvas = Color(0xFF131314)
    val surface = Color(0xFF1E1F20)
    val sunken = Color(0xFF2D2F31)
    val outline = Color(0xFF444746)
    val outlineStrong = Color(0xFF8E918F)
    val ink = Color(0xFFE3E3E3)
    val inkSecondary = Color(0xFFC4C7C5)
    val inkTertiary = Color(0xFF9AA0A6)
    val accent = Color(0xFFA8C7FA)
    val accentSoft = Color(0xFF0842A0)
    val accentDeep = Color(0xFFD3E3FD)
    val danger = Color(0xFFF2B8B5)
    val dangerSoft = Color(0xFF8C1D18)
    val warning = Color(0xFFF5BF48)
    val warningSoft = Color(0xFF5C4300)
    val success = Color(0xFF87D994)
    val successSoft = Color(0xFF0F5223)
    val info = Color(0xFFA8C7FA)
    val infoSoft = Color(0xFF0842A0)
}

/** 成功、警告和信息色：补充 Material 3 ColorScheme 未定义的语义角色。 */
@Immutable
data class AppAccents(
    val success: Color,
    val successContainer: Color,
    val onSuccessContainer: Color,
    val warning: Color,
    val warningContainer: Color,
    val onWarningContainer: Color,
    val info: Color,
    val infoContainer: Color,
    val onInfoContainer: Color,
    val canvas: Color,
    val sunken: Color,
    val hairline: Color,
)

internal val LightAccents = AppAccents(
    success = Paper.success,
    successContainer = Paper.successSoft,
    onSuccessContainer = Color(0xFF072711),
    warning = Paper.warning,
    warningContainer = Paper.warningSoft,
    onWarningContainer = Color(0xFF261A00),
    info = Paper.info,
    infoContainer = Paper.infoSoft,
    onInfoContainer = Paper.accentDeep,
    canvas = Paper.canvas,
    sunken = Paper.sunken,
    hairline = Paper.outline,
)

internal val DarkAccents = AppAccents(
    success = Ink.success,
    successContainer = Ink.successSoft,
    onSuccessContainer = Color(0xFFC4EED0),
    warning = Ink.warning,
    warningContainer = Ink.warningSoft,
    onWarningContainer = Color(0xFFFFDEA5),
    info = Ink.info,
    infoContainer = Ink.infoSoft,
    onInfoContainer = Ink.accentDeep,
    canvas = Ink.canvas,
    sunken = Ink.sunken,
    hairline = Ink.outline,
)

internal val LocalAppAccents = staticCompositionLocalOf { LightAccents }

object AppTheme {
    val accents: AppAccents
        @Composable
        @ReadOnlyComposable
        get() = LocalAppAccents.current
}
