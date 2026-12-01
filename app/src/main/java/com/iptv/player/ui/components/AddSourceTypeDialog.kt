package com.iptv.player.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.iptv.player.R
import com.iptv.player.core.designsystem.theme.FavoriteRed
import com.iptv.player.core.designsystem.theme.IptvRadius
import com.iptv.player.core.designsystem.theme.IptvSpacing
import com.iptv.player.core.designsystem.theme.IptvText
import com.iptv.player.core.designsystem.theme.SurfaceWhite
import com.iptv.player.core.designsystem.theme.TextPrimary

/**
 * 添加类型选择弹窗：两个大胶囊按钮。
 * 样式参考：左「关闭」浅灰底深字、右「编辑」浅红底红字 —— 这里左侧是添加节目源，
 * 右侧是添加 EPG 源，无声明的「添加」标题，点按钮即执行，点外部/返回关闭。
 */
@Composable
fun AddSourceTypeDialog(
    onDismiss: () -> Unit,
    onAddSource: () -> Unit,
    onAddEpg: () -> Unit
) {
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = true)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(IptvRadius.card))
                .background(SurfaceWhite)
                .padding(horizontal = 18.dp, vertical = 20.dp),
            verticalArrangement = Arrangement.spacedBy(IptvSpacing.md)
        ) {
            PillAction(
                label = stringResource(R.string.config_add_source),
                background = Color(0xFFEEF1F5),
                contentColor = TextPrimary,
                onClick = onAddSource
            )
            PillAction(
                label = stringResource(R.string.config_epg_add),
                background = Color(0xFFFFECEC),
                contentColor = FavoriteRed,
                onClick = onAddEpg
            )
        }
    }
}

@Composable
private fun PillAction(
    label: String,
    background: Color,
    contentColor: Color,
    onClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(54.dp)
            .clip(RoundedCornerShape(IptvRadius.pill))
            .background(background)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            style = IptvText.body15.copy(fontWeight = FontWeight.SemiBold),
            color = contentColor,
            maxLines = 1
        )
    }
}
