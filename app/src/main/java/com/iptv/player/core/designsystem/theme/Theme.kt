package com.iptv.player.core.designsystem.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.iptv.player.core.util.findActivity
import androidx.core.view.WindowCompat

/**
 * 间距规范：所有页面统一使用，保证视觉节奏一致。
 */
@Stable
object IptvSpacing {
    val xxs: Dp = 2.dp
    val xs: Dp = 4.dp
    val sm: Dp = 8.dp
    val md: Dp = 12.dp
    val lg: Dp = 16.dp
    val xl: Dp = 20.dp
    val xxl: Dp = 24.dp
    val xxxl: Dp = 32.dp
    val screenHorizontal: Dp = 16.dp

    /** 内容区底部安全留白：保证最后一张卡片能完整滑出，不被悬浮底栏遮挡 */
    val contentBottomInset: Dp = 104.dp

    /** 标题与下方内容的间距（规范 20–24dp） */
    val titleGap: Dp = 14.dp
}

/** 浅黑玻璃主题：整体背景近黑，卡片以半透明玻璃叠在渐变上。 */
private val LightColors = lightColorScheme(
    primary = BrandBlue,
    onPrimary = SurfaceWhite,
    primaryContainer = Color(0xFF232A44),
    onPrimaryContainer = Color(0xFFC9D1FF),
    secondary = BrandBlueStart,
    onSecondary = SurfaceWhite,
    secondaryContainer = Color(0xFF20263A),
    onSecondaryContainer = DarkTextPrimary,
    tertiary = BrandBlueDeep,
    background = AppBackground,
    onBackground = TextPrimary,
    surface = GlassSurfaceSolid,
    onSurface = TextPrimary,
    surfaceVariant = SurfaceMist,
    onSurfaceVariant = TextSecondary,
    surfaceContainer = GlassSurfaceSolid,
    surfaceContainerHigh = SurfaceMist,
    outline = DividerLight,
    outlineVariant = DividerLight,
    error = ErrorRed,
    onError = SurfaceWhite
)

private val DarkColors = darkColorScheme(
    primary = Color(0xFF9AA9FF),
    onPrimary = Color(0xFF10162A),
    primaryContainer = Color(0xFF1D2740),
    onPrimaryContainer = Color(0xFFC3CCFF),
    secondary = BrandBlueStart,
    onSecondary = SurfaceWhite,
    secondaryContainer = DarkSurfaceAlt,
    onSecondaryContainer = DarkTextPrimary,
    tertiary = BrandBlueLight,
    background = DarkSurface,
    onBackground = DarkTextPrimary,
    surface = DarkSurfaceElevated,
    onSurface = DarkTextPrimary,
    surfaceVariant = DarkSurfaceAlt,
    onSurfaceVariant = DarkTextSecondary,
    surfaceContainer = DarkSurfaceElevated,
    surfaceContainerHigh = DarkSurfaceAlt,
    outline = DarkDivider,
    outlineVariant = DarkDivider,
    error = ErrorRed,
    onError = SurfaceWhite
)

/** 应用外观设置，首版默认浅色模式。 */
enum class ThemeMode { LIGHT, DARK, SYSTEM }

@Composable
fun IptvTheme(
    themeMode: ThemeMode = ThemeMode.LIGHT,
    content: @Composable () -> Unit
) {
    val darkTheme = when (themeMode) {
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
    }
    val view = LocalView.current
    val colors = if (darkTheme) DarkColors else LightColors
    val lightSystemBars = colors.background.luminance() >= 0.5f
    SideEffect {
        val activity = view.context.findActivity() ?: return@SideEffect
        val controller = WindowCompat.getInsetsController(activity.window, view)
        controller.isAppearanceLightStatusBars = lightSystemBars
        controller.isAppearanceLightNavigationBars = lightSystemBars
    }
    MaterialTheme(
        colorScheme = colors,
        typography = IptvTypography,
        shapes = IptvShapes,
        content = content
    )
}

/** 供预览使用的外部可变状态，方便后续扩展深色模式。 */
object ThemeState {
    var mode: ThemeMode by mutableStateOf(ThemeMode.LIGHT)
}
