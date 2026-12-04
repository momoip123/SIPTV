package com.iptv.player.core.designsystem.theme

import androidx.compose.ui.graphics.Color

// ===== 品牌色：清爽蓝，大众最熟悉的“科技蓝”，克制使用 =====
/** 主色 #2563EB */
val BrandBlue = Color(0xFF2563EB)

/** 辅助亮色 #5B8CFF */
val BrandBlueStart = Color(0xFF5B8CFF)

/** 深色按压 / 强调 #1D4ED8 */
val BrandBlueDeep = Color(0xFF1D4ED8)

/** 主色浅底 #E8F0FF */
val BrandBlueSoft = Color(0xFFE8F0FF)

val BrandBlue90 = BrandBlue
val BrandBlueLight = BrandBlueStart

// ===== 背景与表面：蓝白基底，白卡 + 淡蓝描边 =====
/** 页面背景：极浅的蓝白（完整柔光在 IptvPageBackground 中绘制） */
val AppBackground = Color(0xFFF3F7FD)

/** 兼容旧调用的背景色，统一改为同色 */
val BgGradientStart = AppBackground
val BgGradientMid = AppBackground
val BgGradientEnd = AppBackground

/** 纯白：卡片、底栏、按钮文字 */
val SurfaceWhite = Color(0xFFFFFFFF)

/** 玻璃卡片底色（浅色底上的白色覆盖） */
val GlassSurface = Color(0xFFFFFFFF)
val GlassBorder = Color(0xFFD9E7F8)
val GlassSurfaceSolid = Color(0xFFFFFFFF)
val LightSurfaceSolid = Color(0xFFEAF2FF)

/** 卡片 / 输入框的次级浅蓝底 */
val SurfaceMist = Color(0xFFF1F6FD)

/** 次级填充 */
val SurfaceBlueWhite = Color(0xFFF3F7FF)
val SurfaceBlueWhiteAlt = Color(0xFFF8FBFF)

// ===== 文字 =====
/** 主文字：深蓝黑 */
val TextPrimary = Color(0xFF16202E)
/** 辅助文字 */
val TextSecondary = Color(0xFF5B6B82)
/** 三级文字 */
val TextTertiary = Color(0xFF8A99AD)
/** 分割线：淡蓝细线 */
val DividerLight = Color(0xFFDCE8F6)

// ===== 语义色 =====
val SuccessGreen = Color(0xFF10A56A)
val WarningAmber = Color(0xFFE08600)
val ErrorRed = Color(0xFFE5484D)
val FavoriteRed = Color(0xFFF0546A)

// ===== 阴影：淡蓝，轻而干净 =====
val CardShadowColor = Color(0x1F2C5A96)

/** 卡片模板：白卡 + 淡蓝细边 */
val TransparentCardFill = Color(0xFFFFFFFF)
val TransparentCardBorder = Color(0xFFE2EDFA)

/** 直播状态：克制的绿色，只用于小圆点与状态文字。 */
val LiveGreen = Color(0xFF12B76A)
val FloatingShadowColor = Color(0x1F2C5A96)

// ===== 深色模式（仅播放页等沉浸场景使用） =====
val DarkSurface = Color(0xFF000000)
val DarkSurfaceElevated = Color(0xFF0E0F12)
val DarkSurfaceAlt = Color(0xFF1A1C22)
val DarkTextPrimary = Color(0xFFF3F5F9)
val DarkTextSecondary = Color(0xFFA5ADBC)
val DarkDivider = Color(0xFF2B303A)

// ===== 播放页：沉浸深色，不跟随主界面蓝白 =====
val PlayerBg = Color(0xFF07090E)
val PlayerCard = Color(0xFF11151E)
val PlayerStageStart = Color(0xFF10141C)
val PlayerStageEnd = Color(0xFF05070B)
val PlayerTextSecondary = Color(0xFFA5ADBC)
val PlayerTextPrimary = Color(0xFFF3F5F9)
val PlayerAccent = Color(0xFF7B8CFF)
