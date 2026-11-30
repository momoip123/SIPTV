package com.iptv.player.ui.navigation

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.material.icons.outlined.LiveTv
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.iptv.player.R
import com.iptv.player.core.designsystem.theme.IptvRadius
import com.iptv.player.core.designsystem.theme.IptvSpacing

/**
 * 底部导航：频道 / 添加 / 配置 / 我的。
 * 中间的“添加”使用蓝色圆形加号，视觉上更突出。
 */
@Composable
fun IptvBottomBar(
    currentRoute: String?,
    onSelect: (String) -> Unit
) {
    Surface(
        color = MaterialTheme.colorScheme.surface,
        shadowElevation = 8.dp,
        shape = RoundedCornerShape(topStart = IptvRadius.lg, topEnd = IptvRadius.lg)
    ) {
        Column {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(1.dp)
                    .background(MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))
            )
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(horizontal = IptvSpacing.sm, vertical = IptvSpacing.sm),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically
            ) {
                BottomNavItem(
                    label = stringResource(R.string.nav_channel),
                    icon = Icons.Outlined.LiveTv,
                    selected = currentRoute == Routes.CHANNEL,
                    onClick = { onSelect(Routes.CHANNEL) },
                    modifier = Modifier.weight(1f)
                )
                AddNavItem(
                    label = stringResource(R.string.nav_add),
                    selected = currentRoute == Routes.ADD,
                    onClick = { onSelect(Routes.ADD) },
                    modifier = Modifier.weight(1f)
                )
                BottomNavItem(
                    label = stringResource(R.string.nav_config),
                    icon = Icons.Outlined.Tune,
                    selected = currentRoute == Routes.CONFIG,
                    onClick = { onSelect(Routes.CONFIG) },
                    modifier = Modifier.weight(1f)
                )
                BottomNavItem(
                    label = stringResource(R.string.nav_profile),
                    icon = Icons.Outlined.Person,
                    selected = currentRoute == Routes.PROFILE,
                    onClick = { onSelect(Routes.PROFILE) },
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}

@Composable
private fun BottomNavItem(
    label: String,
    icon: ImageVector,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val tint = if (selected) MaterialTheme.colorScheme.primary
    else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f)
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(IptvRadius.sm))
            .clickable(onClick = onClick)
            .padding(vertical = IptvSpacing.xs),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Icon(imageVector = icon, contentDescription = label, tint = tint, modifier = Modifier.size(24.dp))
        Spacer(modifier = Modifier.height(IptvSpacing.xxs))
        Text(text = label, style = MaterialTheme.typography.labelSmall, color = tint)
    }
}

@Composable
private fun AddNavItem(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(IptvRadius.sm))
            .clickable(onClick = onClick)
            .padding(vertical = IptvSpacing.xs),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(
            modifier = Modifier
                .size(44.dp)
                .shadow(if (selected) 8.dp else 4.dp, CircleShape, ambientColor = Color(0x332F7DF6))
                .clip(CircleShape)
                .background(
                    if (selected) MaterialTheme.colorScheme.tertiary
                    else MaterialTheme.colorScheme.primary
                ),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Filled.Add,
                contentDescription = label,
                tint = Color.White,
                modifier = Modifier.size(26.dp)
            )
        }
        Spacer(modifier = Modifier.height(IptvSpacing.xxs))
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}
