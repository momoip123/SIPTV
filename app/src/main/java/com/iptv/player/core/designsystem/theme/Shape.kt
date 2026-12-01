package com.iptv.player.core.designsystem.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Shapes
import androidx.compose.ui.unit.dp

/**
 * 统一的圆角规范，所有页面复用，避免各页面写死样式。
 */
object IptvRadius {
    val xs = 8.dp
    val sm = 12.dp
    val md = 16.dp
    val lg = 20.dp
    val xl = 28.dp
    val pill = 100.dp

    // ===== 截图细分圆角 =====
    /** 标签 / 分段按钮 / 图标按钮：12dp */
    val chip = 12.dp
    /** 列表卡片：16dp */
    val card = 16.dp
    /** 节目源卡 / 输入框：15dp */
    val cardTight = 15.dp
    /** 主按钮 / 渐变按钮：17dp */
    val button = 17.dp
    /** 用户信息卡：22dp */
    val hero = 22.dp
    /** 底部导航：24dp */
    val bar = 24.dp
    /** 徽章 / 小标签：9dp */
    val badge = 9.dp
    /** 收藏按钮 / 小图标底：11dp */
    val tile = 11.dp
    /** 频道 logo：13dp */
    val logo = 13.dp
}

val IptvShapes = Shapes(
    extraSmall = RoundedCornerShape(IptvRadius.xs),
    small = RoundedCornerShape(IptvRadius.sm),
    medium = RoundedCornerShape(IptvRadius.md),
    large = RoundedCornerShape(IptvRadius.lg),
    extraLarge = RoundedCornerShape(IptvRadius.xl)
)
