package com.iptv.player.core.designsystem.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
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

/** 白色毛玻璃主题：页面白色柔光，文字使用深色，卡片保持浅灰半透明玻璃。 */
private val AppColors = lightColorScheme(
    primary = BrandBlue,
    onPrimary = SurfaceWhite,
    primaryContainer = BrandBlueSoft,
    onPrimaryContainer = BrandBlueDeep,
    secondary = BrandBlueStart,
    onSecondary = SurfaceWhite,
    secondaryContainer = Color(0xFFE8ECF8),
    onSecondaryContainer = TextPrimary,
    tertiary = BrandBlueLight,
    background = AppBackground,
    onBackground = TextPrimary,
    surface = Color(0xFFFFFFFF),
    onSurface = TextPrimary,
    surfaceVariant = Color(0xFFF0F2F6),
    onSurfaceVariant = TextSecondary,
    surfaceContainer = Color(0xFFF7F8FA),
    surfaceContainerHigh = Color(0xFFEDEFF3),
    outline = Color(0xFFCDD2DA),
    outlineVariant = Color(0xFFE0E4EA),
    error = ErrorRed,
    onError = SurfaceWhite
)

/** 固定白色毛玻璃主题，不再提供浅色/深色切换。 */
@Composable
fun IptvTheme(content: @Composable () -> Unit) {
    val view = LocalView.current
    val colors = AppColors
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

