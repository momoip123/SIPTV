package com.iptv.player.core.designsystem.theme

import androidx.compose.ui.graphics.Color

// ===== 品牌色：蓝紫系，克制使用，不做大面积渐变 =====
/** 主色 #4F63F5 */
val BrandBlue = Color(0xFF4F63F5)

/** 辅助亮色 #7183FF */
val BrandBlueStart = Color(0xFF7183FF)

/** 深色按压 / 强调 #3B4EDB */
val BrandBlueDeep = Color(0xFF3B4EDB)

/** 主色浅底 #EEF1FF */
val BrandBlueSoft = Color(0xFFEEF1FF)

val BrandBlue90 = BrandBlue
val BrandBlueLight = BrandBlueStart

// ===== 背景与表面：偏中性的冷灰，避免整页蓝色 =====
/** 页面背景：深色弥散基底（完整柔光在 IptvPageBackground 中绘制） */
val AppBackground = Color(0xFF2B2A31)

/** 兼容旧调用的背景色，统一改为同色 */
val BgGradientStart = AppBackground
val BgGradientMid = AppBackground
val BgGradientEnd = AppBackground

/** 纯白仅用于品牌按钮文字与需要高对比的图标；卡片不再使用实心白 */
val SurfaceWhite = Color(0xFFFFFFFF)

/** 玻璃卡片底色（深色底上的半透明覆盖） */
val GlassSurface = Color(0x1FFFFFFF)
val GlassBorder = Color(0x42FFFFFF)
val GlassSurfaceSolid = Color(0xFF1A1D24)
val LightSurfaceSolid = Color(0xFF0E0F12)

/** 卡片 / 输入框的次级玻璃底 */
val SurfaceMist = Color(0xFF17191E)

/** 次级填充 */
val SurfaceBlueWhite = Color(0xFFF3F5FA)
val SurfaceBlueWhiteAlt = Color(0xFFF7F8FB)

// ===== 文字 =====
/** 主文字：浅灰底上的高对比文字 */
val TextPrimary = Color(0xFF1A1E26)
/** 辅助文字 */
val TextSecondary = Color(0xFF5B6475)
/** 三级文字 */
val TextTertiary = Color(0xFF7C8494)
/** 分割线：浅灰底上的细线 */
val DividerLight = Color(0xFFD2D6DD)

// ===== 语义色 =====
val SuccessGreen = Color(0xFF16A36A)
val WarningAmber = Color(0xFFD97706)
val ErrorRed = Color(0xFFE5484D)
val FavoriteRed = Color(0xFFE5484D)

// ===== 阴影：轻、自然 =====
val CardShadowColor = Color(0x1F1A1F28)

/** 统一玻璃卡：半透明深灰 + 15% 白细边，背景只微微透出 */
val GlassCardFill = Color(0x993C3C41)
val GlassCardFillPressed = Color(0xB82E2E33)
val GlassCardBorder = Color(0x26FFFFFF)
val GlassCardBorderPressed = Color(0x4DFFFFFF)
val GlassCardPressOverlay = Color(0x1F000000)

val TransparentCardFill = GlassCardFill
val TransparentCardBorder = GlassCardBorder

/** 直播状态：克制的绿色，只用于小圆点与状态文字。 */
val LiveGreen = Color(0xFF21B573)
val FloatingShadowColor = Color(0x24151A24)

// ===== 深色模式 =====
val DarkSurface = Color(0xFF000000)
val DarkSurfaceElevated = Color(0xFF0E0F12)
val DarkSurfaceAlt = Color(0xFF1A1C22)
val DarkTextPrimary = Color(0xFFF3F5F9)
val DarkTextSecondary = Color(0xFFA5ADBC)
val DarkDivider = Color(0xFF2B303A)

// ===== 播放页：真正的中性深色，不用深蓝渐变 =====
val PlayerBg = Color(0xFF07090E)
val PlayerCard = Color(0xFF11151E)
val PlayerStageStart = Color(0xFF10141C)
val PlayerStageEnd = Color(0xFF05070B)
val PlayerTextSecondary = Color(0xFFA5ADBC)
val PlayerTextPrimary = Color(0xFFF3F5F9)
val PlayerAccent = Color(0xFF7B8CFF)
