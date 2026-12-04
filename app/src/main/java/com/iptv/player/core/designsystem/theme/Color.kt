package com.iptv.player.core.designsystem.theme

import androidx.compose.ui.graphics.Color

// ===== 品牌色：清爽蓝，大众最熟悉的“科技蓝”，克制使用 =====
/** 主色 #0065F5：与参考图「全屏播放」按钮一致的高饱和蓝 */
val BrandBlue = Color(0xFF0065F5)

/** 辅助亮色 #3D8BFF */
val BrandBlueStart = Color(0xFF3D8BFF)

/** 深色按压 / 强调 #0050D6 */
val BrandBlueDeep = Color(0xFF0050D6)

/** 主色浅底 #E8F1FF */
val BrandBlueSoft = Color(0xFFE8F1FF)

val BrandBlue90 = BrandBlue
val BrandBlueLight = BrandBlueStart

// ===== 背景与表面：蓝白基底，白卡 + 淡蓝描边 =====
/** 页面背景：纯白 */
val AppBackground = Color(0xFFFFFFFF)

/** 兼容旧调用的背景色，统一改为同色 */
val BgGradientStart = AppBackground
val BgGradientMid = AppBackground
val BgGradientEnd = AppBackground

/** 纯白：卡片、底栏、按钮文字 */
val SurfaceWhite = Color(0xFFFFFFFF)

/** 玻璃卡片底色（白底上的浅灰覆盖） */
val GlassSurface = Color(0xFFFFFFFF)
val GlassBorder = Color(0xFFE3E8F0)
val GlassSurfaceSolid = Color(0xFFFFFFFF)
val LightSurfaceSolid = Color(0xFFF1F3F6)

/** 页面卡片专用浅灰 */
val CardGray = Color(0xFFF1F3F6)
val CardGrayBorder = Color(0xFFE4E8EE)

/** 卡片 / 输入框的次级浅灰底 */
val SurfaceMist = Color(0xFFF1F3F6)

/** 次级填充 */
val SurfaceBlueWhite = Color(0xFFF1F3F6)
val SurfaceBlueWhiteAlt = Color(0xFFF6F8FA)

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
val CardShadowColor = Color(0x14202A37)

/** 卡片模板：浅灰卡 + 灰色细边 */
val TransparentCardFill = CardGray
val TransparentCardBorder = CardGrayBorder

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
