package com.iptv.player.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.iptv.player.R
import com.iptv.player.core.designsystem.theme.IptvSpacing
import com.iptv.player.core.designsystem.theme.IptvText
import com.iptv.player.core.designsystem.theme.TransparentCardBorder
import com.iptv.player.core.designsystem.theme.TransparentCardFill

/**
 * 添加类型选择弹窗：每个操作项自己是高不透明毛玻璃，弹窗窗口做背景模糊，
 * 不加额外的大底板，避免背后的「我的」页面文字透出。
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
                .padding(horizontal = 14.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(IptvSpacing.md)
        ) {
            DialogWindowBlur()
            PillAction(
                label = stringResource(R.string.config_add_source),
                onClick = onAddSource
            )
            PillAction(
                label = stringResource(R.string.config_epg_add),
                onClick = onAddEpg
            )
        }
    }
}

@Composable
private fun PillAction(
    label: String,
    onClick: () -> Unit
) {
    IptvCard(
        modifier = Modifier.height(68.dp),
        onClick = onClick,
        shape = RoundedCornerShape(16.dp),
        container = TransparentCardFill,
        borderColor = TransparentCardBorder
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .fillMaxHeight()
                .padding(horizontal = 18.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            AutoFitText(
                text = label,
                style = IptvText.body15.copy(fontWeight = FontWeight.SemiBold),
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                modifier = Modifier.weight(1f)
            )
        }
    }
}
