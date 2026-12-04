package com.iptv.player.core.designsystem.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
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

/** 蓝白主题：浅蓝白底 + 深蓝黑文字 + 亮蓝主色，白卡分层。 */
private val AppColors = lightColorScheme(
    primary = BrandBlue,
    onPrimary = SurfaceWhite,
    primaryContainer = BrandBlueSoft,
    onPrimaryContainer = Color(0xFF143A78),
    secondary = BrandBlueStart,
    onSecondary = SurfaceWhite,
    secondaryContainer = Color(0xFFE7F0FF),
    onSecondaryContainer = Color(0xFF143A78),
    tertiary = BrandBlueLight,
    onTertiary = SurfaceWhite,
    background = AppBackground,
    onBackground = TextPrimary,
    surface = SurfaceWhite,
    onSurface = TextPrimary,
    surfaceVariant = Color(0xFFEAF2FE),
    onSurfaceVariant = TextSecondary,
    surfaceContainer = SurfaceWhite,
    surfaceContainerLow = Color(0xFFF8FBFF),
    surfaceContainerHigh = Color(0xFFF7FAFF),
    surfaceContainerHighest = Color(0xFFE9F1FB),
    inverseSurface = Color(0xFF1B2433),
    inverseOnSurface = Color(0xFFF3F6FB),
    outline = Color(0xFFC3D6EF),
    outlineVariant = Color(0xFFE3EDFA),
    error = ErrorRed,
    onError = SurfaceWhite,
    errorContainer = Color(0xFFFDE8E9),
    onErrorContainer = Color(0xFF8C1D22),
    scrim = Color(0xFF0B1220)
)


/** 播放页专用深色配色：沉浸播放时深底浅字，浮层与弹窗也保持深色。 */
private val PlayerColors = darkColorScheme(
    primary = PlayerAccent,
    onPrimary = Color(0xFF06101F),
    primaryContainer = Color(0xFF1B2250),
    onPrimaryContainer = Color(0xFFC8D0FF),
    secondary = BrandBlueStart,
    onSecondary = Color(0xFF06101F),
    secondaryContainer = Color(0xFF20242D),
    onSecondaryContainer = Color(0xFFF3F5F9),
    background = PlayerBg,
    onBackground = Color(0xFFF3F5F9),
    surface = Color(0xFF111318),
    onSurface = Color(0xFFF3F5F9),
    surfaceVariant = Color(0xFF1C1F26),
    onSurfaceVariant = Color(0xFFA5ADBC),
    surfaceContainer = Color(0xFF111318),
    surfaceContainerHigh = Color(0xFF1A1D24),
    outline = Color(0xFF343943),
    outlineVariant = Color(0xFF272B33),
    error = ErrorRed,
    onError = Color.White
)

/** 播放页主题：只给 PlayerActivity 用，不影响主界面的蓝白配色。 */
@Composable
fun IptvPlayerTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = PlayerColors,
        typography = IptvTypography,
        shapes = IptvShapes,
        content = content
    )
}

/** 固定蓝白主题，不再提供浅色/深色切换；播放页保持独立深色。 */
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

