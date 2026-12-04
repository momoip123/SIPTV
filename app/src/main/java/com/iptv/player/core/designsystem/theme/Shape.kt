package com.iptv.player.core.designsystem.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Shapes
import androidx.compose.ui.unit.dp

/**
 * 圆角规范：卡片 16dp、按钮 16dp、输入框 14dp、分类 Chip 999dp。
 * 卡片更矮后同步收紧圆角，避免显得笨重。
 */
object IptvRadius {
    val xs = 8.dp
    val sm = 12.dp
    val md = 16.dp
    val lg = 20.dp
    val xl = 28.dp
    val pill = 100.dp

    /** 标签 / 分类项 */
    val chip = 100.dp
    /** 列表卡片：统一 16dp，配合 76dp 紧凑卡高 */
    val card = 16.dp
    /** 源卡 / 输入框：与统一卡片一致 16dp */
    val cardTight = 16.dp
    /** 主按钮 */
    val button = 16.dp
    /** 个人中心头部 */
    val hero = 28.dp
    /** 底部导航 */
    val bar = 26.dp
    /** 徽章 / 小标签 */
    val badge = 9.dp
    /** 收藏按钮 / 小图标底 */
    val tile = 14.dp
    /** 频道 logo */
    val logo = 16.dp
}

val IptvShapes = Shapes(
    extraSmall = RoundedCornerShape(IptvRadius.xs),
    small = RoundedCornerShape(IptvRadius.sm),
    medium = RoundedCornerShape(IptvRadius.md),
    large = RoundedCornerShape(IptvRadius.lg),
    extraLarge = RoundedCornerShape(IptvRadius.xl)
)
