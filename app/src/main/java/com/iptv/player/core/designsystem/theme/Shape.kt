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
}

val IptvShapes = Shapes(
    extraSmall = RoundedCornerShape(IptvRadius.xs),
    small = RoundedCornerShape(IptvRadius.sm),
    medium = RoundedCornerShape(IptvRadius.md),
    large = RoundedCornerShape(IptvRadius.lg),
    extraLarge = RoundedCornerShape(IptvRadius.xl)
)
