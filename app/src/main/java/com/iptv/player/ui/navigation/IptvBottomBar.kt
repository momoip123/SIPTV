package com.iptv.player.ui.navigation

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.LiveTv
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.iptv.player.R
import com.iptv.player.core.designsystem.theme.BrandBlue
import com.iptv.player.core.designsystem.theme.BrandBlueDeep
import com.iptv.player.core.designsystem.theme.BrandBlueStart
import com.iptv.player.core.designsystem.theme.IptvRadius
import com.iptv.player.core.designsystem.theme.IptvText
import com.iptv.player.core.designsystem.theme.TextSecondary

/**
 * 悬浮胶囊底部导航：4 个 tab（频道 / 配置 / 我的 / 收藏）+ 中间蓝色渐变圆形加号。
 * 仅在顶栏与底栏使用「半透明白 + 高光描边 + 弥散阴影」的磨砂近似效果。
 */
@Composable
fun IptvBottomBar(
    currentRoute: String?,
    onSelect: (String) -> Unit,
    modifier: Modifier = Modifier,
    /** 双击某个 tab 时触发（频道页用来回到列表顶部） */
    onDoubleTap: (String) -> Unit = {},
    /** 右下角加号点击：由外层弹出「添加频道源 / 添加 EPG 源」菜单 */
    onAddClick: () -> Unit = { onSelect(Routes.ADD) }
) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(start = 14.dp, end = 14.dp, bottom = 14.dp, top = 6.dp)
            .height(72.dp)
    ) {
        // 胶囊本体
        Box(
            modifier = Modifier
                .align(Alignment.BottomStart)
                .fillMaxWidth()
                .padding(end = 62.dp)
                .height(66.dp)
                .shadow(
                    elevation = 12.dp,
                    shape = RoundedCornerShape(33.dp),
                    ambientColor = com.iptv.player.core.designsystem.theme.FloatingShadowColor,
                    spotColor = com.iptv.player.core.designsystem.theme.FloatingShadowColor
                )
                .clip(RoundedCornerShape(33.dp))
                .background(
                    Brush.verticalGradient(
                        listOf(
                            Color.White.copy(alpha = 0.78f),
                            Color.White.copy(alpha = 0.66f)
                        )
                    )
                )
                .border(
                    width = 1.dp,
                    brush = Brush.verticalGradient(
                        listOf(Color.White.copy(alpha = 0.96f), Color.White.copy(alpha = 0.42f))
                    ),
                    shape = RoundedCornerShape(33.dp)
                )
                .padding(horizontal = 6.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                NavItem(
                    label = stringResource(R.string.nav_channel),
                    icon = Icons.Filled.LiveTv,
                    selected = currentRoute == Routes.CHANNEL,
                    modifier = Modifier.weight(1f),
                    onClick = { onSelect(Routes.CHANNEL) },
                    onDoubleClick = { onDoubleTap(Routes.CHANNEL) }
                )
                NavItem(
                    label = stringResource(R.string.nav_config),
                    icon = Icons.Filled.Tune,
                    selected = currentRoute == Routes.CONFIG,
                    modifier = Modifier.weight(1f),
                    onClick = { onSelect(Routes.CONFIG) }
                )
                NavItem(
                    label = stringResource(R.string.nav_profile),
                    icon = Icons.Filled.Person,
                    selected = currentRoute == Routes.PROFILE,
                    modifier = Modifier.weight(1f),
                    onClick = { onSelect(Routes.PROFILE) }
                )
                NavItem(
                    label = stringResource(R.string.nav_favorites),
                    icon = Icons.Filled.Favorite,
                    selected = currentRoute == Routes.FAVORITES,
                    modifier = Modifier.weight(1f),
                    onClick = { onSelect(Routes.FAVORITES) }
                )
            }
        }

        // 中间加号：按压 scale 缩小 + 涟漪光斑
        val interaction = remember { MutableInteractionSource() }
        val pressed by interaction.collectIsPressedAsState()
        val scale by animateFloatAsState(
            targetValue = if (pressed) 0.90f else 1f,
            animationSpec = tween(durationMillis = 180),
            label = "addScale"
        )
        Box(
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .scale(scale)
                .size(52.dp)
                .shadow(
                    elevation = 10.dp,
                    shape = CircleShape,
                    ambientColor = com.iptv.player.core.designsystem.theme.FloatingShadowColor,
                    spotColor = com.iptv.player.core.designsystem.theme.FloatingShadowColor
                )
                .clip(CircleShape)
                .background(Brush.linearGradient(listOf(BrandBlueStart, com.iptv.player.core.designsystem.theme.BrandBlueDeep)))
                
                .clickable(interactionSource = interaction, indication = null) {
                    onAddClick()
                },
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Filled.Add,
                contentDescription = stringResource(R.string.nav_add),
                tint = Color.White,
                modifier = Modifier.size(26.dp)
            )
        }
    }
}

@OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)
@Composable
private fun NavItem(
    label: String,
    icon: ImageVector,
    selected: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
    onDoubleClick: (() -> Unit)? = null
) {
    // 参考图口径：选中项是「胶囊里再套一层浅色胶囊」，图标坐在蓝色渐变圆角方块里；
    // 未选中是深灰实心图标 + 深灰文字，整体不要额外底色。
    val unselectedColor = Color(0xFF3C4148)
    val labelColor = if (selected) BrandBlue else unselectedColor
    val labelWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium

    Column(
        modifier = modifier
            .padding(horizontal = 2.dp)
            .clip(RoundedCornerShape(19.dp))
            .then(
                if (selected) {
                    Modifier
                        .background(Color.White.copy(alpha = 0.82f))
                        .border(
                            width = 1.dp,
                            color = Color.White.copy(alpha = 0.60f),
                            shape = RoundedCornerShape(19.dp)
                        )
                } else {
                    Modifier
                }
            )
            .combinedClickable(
                onClick = onClick,
                onDoubleClick = onDoubleClick
            )
            .padding(vertical = 5.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        if (selected) {
            // 蓝色渐变圆角方块：玻璃态选中态的核心视觉
            Box(
                modifier = Modifier
                    .size(32.dp)
                    .clip(RoundedCornerShape(11.dp))
                    .background(Brush.linearGradient(listOf(BrandBlueStart, BrandBlueDeep))),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = label,
                    tint = Color.White,
                    modifier = Modifier.size(19.dp)
                )
            }
        } else {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = unselectedColor,
                modifier = Modifier.size(22.dp)
            )
        }
        Spacer(modifier = Modifier.height(3.dp))
        Text(
            text = label,
            style = IptvText.navLabel,
            color = labelColor,
            fontWeight = labelWeight
        )
    }
}
