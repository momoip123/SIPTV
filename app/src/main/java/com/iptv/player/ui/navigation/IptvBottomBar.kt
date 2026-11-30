package com.iptv.player.ui.navigation

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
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
import androidx.compose.material.icons.outlined.LiveTv
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.iptv.player.R
import com.iptv.player.core.designsystem.theme.IptvSpacing

/**
 * 悬浮式底部导航（液态玻璃 / 毛玻璃质感）。
 *
 * 结构：
 * - 左侧一枚胶囊（药丸）导航，内含 频道 / 配置 / 我的 三个 tab，选中项在胶囊内部再浮起一层浅色小胶囊
 * - 右侧与胶囊分离的圆形加号，作为「添加频道 / EPG 源」的唯一入口
 *
 * 玻璃质感由四层叠出来：半透明渐变底 + 顶部高光边 + 内描边 + 主色弥散投影，
 * 因此在浅色列表、深色壁纸下都不会像实心色块那样突兀；同时不影响触摸与性能。
 */
@Composable
fun IptvBottomBar(
    currentRoute: String?,
    onSelect: (String) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        GlassNavCapsule(
            currentRoute = currentRoute,
            onSelect = onSelect,
            modifier = Modifier.weight(1f)
        )
        Spacer(modifier = Modifier.width(12.dp))
        GlassAddButton(
            selected = currentRoute == Routes.ADD,
            onClick = { onSelect(Routes.ADD) }
        )
    }
}

@Composable
private fun GlassNavCapsule(
    currentRoute: String?,
    onSelect: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val shape = RoundedCornerShape(percent = 50)
    val scheme = MaterialTheme.colorScheme
    val glassTop = scheme.surface.copy(alpha = 0.90f)
    val glassBottom = scheme.surface.copy(alpha = 0.62f)

    Box(
        modifier = modifier
            .height(58.dp)
            .shadow(
                elevation = 18.dp,
                shape = shape,
                ambientColor = scheme.primary.copy(alpha = 0.20f),
                spotColor = scheme.primary.copy(alpha = 0.14f)
            )
            .clip(shape)
            .background(Brush.verticalGradient(listOf(glassTop, glassBottom)))
            .border(
                width = 1.dp,
                brush = Brush.verticalGradient(
                    listOf(Color.White.copy(alpha = 0.85f), Color.White.copy(alpha = 0.20f))
                ),
                shape = shape
            )
            .padding(horizontal = IptvSpacing.xs, vertical = IptvSpacing.xs)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().fillMaxHeight(),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically
        ) {
            GlassNavItem(
                label = stringResource(R.string.nav_channel),
                icon = Icons.Outlined.LiveTv,
                selected = currentRoute == Routes.CHANNEL,
                onClick = { onSelect(Routes.CHANNEL) }
            )
            GlassNavItem(
                label = stringResource(R.string.nav_config),
                icon = Icons.Outlined.Tune,
                selected = currentRoute == Routes.CONFIG,
                onClick = { onSelect(Routes.CONFIG) }
            )
            GlassNavItem(
                label = stringResource(R.string.nav_profile),
                icon = Icons.Outlined.Person,
                selected = currentRoute == Routes.PROFILE,
                onClick = { onSelect(Routes.PROFILE) }
            )
        }
    }
}

@Composable
private fun GlassNavItem(
    label: String,
    icon: ImageVector,
    selected: Boolean,
    onClick: () -> Unit
) {
    val scheme = MaterialTheme.colorScheme
    val tint = if (selected) scheme.primary else scheme.onSurfaceVariant.copy(alpha = 0.78f)
    val interaction = remember { MutableInteractionSource() }
    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(percent = 50))
            .background(
                if (selected) scheme.primary.copy(alpha = 0.14f) else Color.Transparent
            )
            .clickable(interactionSource = interaction, indication = null, onClick = onClick)
            .padding(horizontal = 9.dp, vertical = 7.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = label,
            tint = tint,
            modifier = Modifier.size(20.dp)
        )
        Spacer(modifier = Modifier.width(5.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = tint
        )
    }
}

@Composable
private fun GlassAddButton(
    selected: Boolean,
    onClick: () -> Unit
) {
    val scheme = MaterialTheme.colorScheme
    val interaction = remember { MutableInteractionSource() }
    Box(
        modifier = Modifier
            .size(58.dp)
            .shadow(
                elevation = if (selected) 22.dp else 16.dp,
                shape = CircleShape,
                ambientColor = scheme.primary.copy(alpha = 0.40f),
                spotColor = scheme.primary.copy(alpha = 0.32f)
            )
            .clip(CircleShape)
            .background(Brush.linearGradient(listOf(scheme.primary, scheme.tertiary)))
            .border(1.dp, Color.White.copy(alpha = 0.55f), CircleShape)
            .clickable(interactionSource = interaction, indication = null, onClick = onClick),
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
