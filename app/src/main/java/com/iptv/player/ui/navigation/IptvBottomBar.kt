package com.iptv.player.ui.navigation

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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.LiveTv
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.SwipeVertical
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.iptv.player.R
import com.iptv.player.core.designsystem.theme.IptvRadius
import com.iptv.player.core.designsystem.theme.IptvSpacing
import com.iptv.player.core.designsystem.theme.IptvText
import com.iptv.player.ui.components.glassBorderColor
import com.iptv.player.ui.components.glassSurfaceColor

/**
 * 底部导航：白底 + 淡蓝描边 + 轻阴影，5 个 tab 与「+」在同一容器内。
 * 选中态为浅蓝图标底 + 蓝色图标文字。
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
            .padding(horizontal = 16.dp, vertical = 10.dp)
            .height(66.dp)
            .shadow(14.dp, RoundedCornerShape(IptvRadius.bar), ambientColor = Color(0x22000000), spotColor = Color(0x22000000))
            .clip(RoundedCornerShape(IptvRadius.bar))
            .background(glassSurfaceColor())
            .border(1.dp, glassBorderColor(), RoundedCornerShape(IptvRadius.bar))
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

        Spacer(modifier = Modifier.size(4.dp))

        val interaction = remember { MutableInteractionSource() }
        val pressed by interaction.collectIsPressedAsState()
        val scale by androidx.compose.animation.core.animateFloatAsState(
            targetValue = if (pressed) 0.92f else 1f,
            animationSpec = androidx.compose.animation.core.tween(160),
            label = "addScale"
        )
        Box(
            modifier = Modifier
                .size(44.dp)
                .scale(scale)
                .clip(RoundedCornerShape(13.dp))
                .background(MaterialTheme.colorScheme.primary)
                .clickable(interactionSource = interaction, indication = null, onClick = onAddClick),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Filled.Add,
                contentDescription = stringResource(R.string.nav_add),
                tint = MaterialTheme.colorScheme.onPrimary,
                modifier = Modifier.size(22.dp)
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
            .clip(RoundedCornerShape(14.dp))
            .combinedClickable(onClick = onClick, onDoubleClick = onDoubleClick)
            .padding(vertical = 5.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Box(
            modifier = Modifier
                .size(32.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(
                    if (selected) MaterialTheme.colorScheme.primary.copy(alpha = 0.10f)
                    else Color.Transparent
                ),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = if (selected) MaterialTheme.colorScheme.primary
                else MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(20.dp)
            )
        }
        Spacer(modifier = Modifier.height(2.dp))
        Text(
            text = label,
            style = IptvText.navLabel,
            color = if (selected) MaterialTheme.colorScheme.primary
            else MaterialTheme.colorScheme.onSurfaceVariant,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal
        )
    }
}
