package com.iptv.player.core.designsystem.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Shapes
import androidx.compose.ui.unit.dp

/**
 * 圆角规范：卡片 18dp、按钮 14dp、输入框 14dp、分类 Chip 999dp。
 * 不再把所有元素都做成胶囊。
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
    /** 列表卡片：毛玻璃卡片用更大的圆角 */
    val card = 24.dp
    /** 源卡 / 输入框 */
    val cardTight = 18.dp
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
