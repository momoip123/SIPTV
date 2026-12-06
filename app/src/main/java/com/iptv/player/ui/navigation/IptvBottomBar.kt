package com.iptv.player.ui.navigation

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.ExperimentalFoundationApi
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.LiveTv
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Radio
import androidx.compose.material.icons.filled.SwipeVertical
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
import com.iptv.player.core.designsystem.theme.IptvText
import com.iptv.player.ui.components.AutoFitText

/**
 * 底部导航：浅色悬浮胶囊（iOS 18 风格玻璃条）+ 右侧独立的「＋」圆钮。
 *
 * 选中项是内嵌胶囊 + 蓝色圆形图标 + 蓝色文字，未选中是深灰图标与深灰文字。
 * 「＋」不再挤在导航条内，单独一枚圆形悬浮按钮放在胶囊右侧。
 */
@Composable
fun IptvBottomBar(
    currentRoute: String?,
    onSelect: (String) -> Unit,
    modifier: Modifier = Modifier,
    onDoubleTap: (String) -> Unit = {},
    onAddClick: () -> Unit = { onSelect(Routes.ADD) }
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        // ---- 导航胶囊 ----
        Row(
            modifier = Modifier
                .weight(1f)
                .height(66.dp)
                .shadow(
                    elevation = 16.dp,
                    shape = CircleShape,
                    ambientColor = Color(0x33000000),
                    spotColor = Color(0x33000000)
                )
                .clip(CircleShape)
                // 浅色玻璃：高透白底 + 顶部一层更亮的白光，模拟背景模糊后的奶白质感
                .background(Color(0xE8FFFFFF))
                .background(
                    Brush.verticalGradient(listOf(Color(0x33FFFFFF), Color(0x00FFFFFF)))
                )
                .border(1.dp, Color(0x8CFFFFFF), CircleShape)
                .padding(horizontal = 6.dp),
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
                label = stringResource(R.string.nav_radio),
                icon = Icons.Filled.Radio,
                selected = currentRoute == Routes.RADIO,
                modifier = Modifier.weight(1f),
                onClick = { onSelect(Routes.RADIO) }
            )
            NavItem(
                label = stringResource(R.string.nav_config),
                icon = Icons.Filled.Tune,
                selected = currentRoute == Routes.CONFIG,
                modifier = Modifier.weight(1f),
                onClick = { onSelect(Routes.CONFIG) }
            )
            NavItem(
                label = stringResource(R.string.nav_favorites),
                icon = Icons.Filled.Favorite,
                selected = currentRoute == Routes.FAVORITES,
                modifier = Modifier.weight(1f),
                onClick = { onSelect(Routes.FAVORITES) }
            )
            NavItem(
                label = stringResource(R.string.nav_shua),
                icon = Icons.Filled.SwipeVertical,
                selected = currentRoute == Routes.SHUA,
                modifier = Modifier.weight(1f),
                onClick = { onSelect(Routes.SHUA) }
            )
            NavItem(
                label = stringResource(R.string.nav_profile),
                icon = Icons.Filled.Person,
                selected = currentRoute == Routes.PROFILE,
                modifier = Modifier.weight(1f),
                onClick = { onSelect(Routes.PROFILE) }
            )
        }

        Spacer(modifier = Modifier.width(10.dp))

        // ---- 独立「＋」圆钮 ----
        val interaction = remember { MutableInteractionSource() }
        val pressed by interaction.collectIsPressedAsState()
        val addScale by animateFloatAsState(
            targetValue = if (pressed) 0.92f else 1f,
            animationSpec = tween(160),
            label = "addScale"
        )
        Box(
            modifier = Modifier
                .size(56.dp)
                .scale(addScale)
                .shadow(
                    elevation = 14.dp,
                    shape = CircleShape,
                    ambientColor = Color(0x594F63F5),
                    spotColor = Color(0x594F63F5)
                )
                .clip(CircleShape)
                .background(BrandBlue)
                .border(1.dp, Color(0x66FFFFFF), CircleShape)
                .clickable(interactionSource = interaction, indication = null, onClick = onAddClick),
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

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun NavItem(
    label: String,
    icon: ImageVector,
    selected: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
    onDoubleClick: (() -> Unit)? = null
) {
    Column(
        modifier = modifier
            .padding(vertical = 4.dp)
            .clip(RoundedCornerShape(percent = 50))
            // 选中项：内嵌浅蓝胶囊，与未选中拉开层次
            .background(if (selected) Color(0x1F4F63F5) else Color.Transparent)
            .combinedClickable(onClick = onClick, onDoubleClick = onDoubleClick)
            .padding(vertical = 5.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Box(
            modifier = Modifier
                .size(30.dp)
                .clip(CircleShape)
                .background(if (selected) BrandBlue else Color.Transparent),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = if (selected) Color.White else Color(0xC73C3C43),
                modifier = Modifier.size(if (selected) 18.dp else 19.dp)
            )
        }
        Spacer(modifier = Modifier.height(3.dp))
        AutoFitText(
            text = label,
            style = IptvText.navLabel.copy(
                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium
            ),
            color = if (selected) BrandBlue else Color(0xB33C3C43),
            maxLines = 1,
            minFontSize = 8.sp,
            textAlign = androidx.compose.ui.text.style.TextAlign.Center,
            modifier = Modifier.fillMaxWidth()
        )
    }
}
