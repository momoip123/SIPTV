package com.iptv.player.core.designsystem.theme

import androidx.compose.ui.graphics.Color

// ===== 设计令牌（严格对齐参考截图）=====
/** 主色蓝 #2B7CFF */
val BrandBlue = Color(0xFF2B7CFF)

/** 渐变起点 #3D8DFF */
val BrandBlueStart = Color(0xFF3D8DFF)

/** 渐变终点 / 深蓝 #1E63E6 */
val BrandBlueDeep = Color(0xFF1E63E6)

/** 主色浅底 #E8F1FF */
val BrandBlueSoft = Color(0xFFE8F1FF)

/** 兼容旧命名的别名 */
val BrandBlue90 = BrandBlue
val BrandBlueLight = BrandBlueStart

// ===== 背景与表面 =====
/** 页面背景基色 #EDF3FD（页面实际使用 135° 浅蓝渐变） */
val AppBackground = Color(0xFFEDF3FD)

/** 背景渐变三色 */
val BgGradientStart = Color(0xFFDCE8FB)
val BgGradientMid = Color(0xFFEEF4FF)
val BgGradientEnd = Color(0xFFE4EEFC)

/** 卡片纯白底 */
val SurfaceWhite = Color(0xFFFFFFFF)

/** 频道卡片浅灰底：比纯白略深一档，让磨砂台标板更通透有层次 #F3F5F9 */
val SurfaceMist = Color(0xFFF3F5F9)

/** 次级填充（tag 底、图标底）#F2F6FF */
val SurfaceBlueWhite = Color(0xFFF2F6FF)
val SurfaceBlueWhiteAlt = Color(0xFFF2F4F8)

// ===== 文字 =====
/** 主文字 #16233B */
val TextPrimary = Color(0xFF16233B)
/** 辅助文字 #5F6E8C */
val TextSecondary = Color(0xFF5F6E8C)
/** 三级文字 #9AA8C4 */
val TextTertiary = Color(0xFF9AA8C4)
/** 分割线 #EDF1F8 */
val DividerLight = Color(0xFFEDF1F8)

// ===== 语义色 =====
val SuccessGreen = Color(0xFF12B76A)
val WarningAmber = Color(0xFFF79009)
val ErrorRed = Color(0xFFF4525A)
val FavoriteRed = Color(0xFFF4525A)

// ===== 卡片阴影（柔和淡蓝）=====
val CardShadowColor = Color(0x142B7CFF)
val FloatingShadowColor = Color(0x332B7CFF)

// ===== 深色模式（可选主题，浅色仍为默认）=====
val DarkSurface = Color(0xFF0E1424)
val DarkSurfaceElevated = Color(0xFF16203A)
val DarkSurfaceAlt = Color(0xFF1E2A45)
val DarkTextPrimary = Color(0xFFF2F6FF)
val DarkTextSecondary = Color(0xFFA9B8D4)
val DarkDivider = Color(0xFF26334F)

// ===== 播放页深色（截图播放器弹层）=====
val PlayerBg = Color(0xFF0B1526)
val PlayerCard = Color(0xFF13223C)
val PlayerStageStart = Color(0xFF1E3A6E)
val PlayerStageEnd = Color(0xFF0E203F)
val PlayerTextSecondary = Color(0xFF9DB4D8)
val PlayerTextPrimary = Color(0xFFD6E2F5)
val PlayerAccent = Color(0xFF5FA0FF)
