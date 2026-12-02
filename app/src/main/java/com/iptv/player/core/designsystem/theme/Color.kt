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
/** 页面背景 #F5F6FA */
val AppBackground = Color(0xFFF5F6FA)

/** 兼容旧调用的背景色，统一改为同色，杜绝残留渐变 */
val BgGradientStart = AppBackground
val BgGradientMid = AppBackground
val BgGradientEnd = AppBackground

/** 卡片纯白 */
val SurfaceWhite = Color(0xFFFFFFFF)

/** 卡片 / 输入框浅灰 */
val SurfaceMist = Color(0xFFF7F8FC)

/** 次级填充 */
val SurfaceBlueWhite = Color(0xFFF3F5FA)
val SurfaceBlueWhiteAlt = Color(0xFFF7F8FB)

// ===== 文字 =====
/** 主文字 #151A24 */
val TextPrimary = Color(0xFF151A24)
/** 辅助文字 #5B6475 */
val TextSecondary = Color(0xFF5B6475)
/** 三级文字 #8E97A8 */
val TextTertiary = Color(0xFF8E97A8)
/** 分割线 #E7EAF1 */
val DividerLight = Color(0xFFE7EAF1)

// ===== 语义色 =====
val SuccessGreen = Color(0xFF16A36A)
val WarningAmber = Color(0xFFD97706)
val ErrorRed = Color(0xFFE5484D)
val FavoriteRed = Color(0xFFE5484D)

// ===== 阴影：轻、自然 =====
val CardShadowColor = Color(0x247B6CFF)

/** 直播状态：克制的绿色，只用于小圆点与状态文字。 */
val LiveGreen = Color(0xFF21B573)
val FloatingShadowColor = Color(0x24151A24)

// ===== 深色模式 =====
val DarkSurface = Color(0xFF0B0E14)
val DarkSurfaceElevated = Color(0xFF121722)
val DarkSurfaceAlt = Color(0xFF1A2130)
val DarkTextPrimary = Color(0xFFF3F5F9)
val DarkTextSecondary = Color(0xFFA5ADBC)
val DarkDivider = Color(0xFF252D3C)

// ===== 播放页：真正的中性深色，不用深蓝渐变 =====
val PlayerBg = Color(0xFF07090E)
val PlayerCard = Color(0xFF11151E)
val PlayerStageStart = Color(0xFF10141C)
val PlayerStageEnd = Color(0xFF05070B)
val PlayerTextSecondary = Color(0xFFA5ADBC)
val PlayerTextPrimary = Color(0xFFF3F5F9)
val PlayerAccent = Color(0xFF7B8CFF)
