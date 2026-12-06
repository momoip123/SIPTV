package com.iptv.player.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.iptv.player.R
import com.iptv.player.core.designsystem.theme.IptvSpacing
import com.iptv.player.core.designsystem.theme.IptvText

/**
 * 添加类型选择弹窗：整体一块深色玻璃底板（高斯模糊 + 细白边 + 投影），
 * 尺寸只包住两个操作项，避免背后频道卡文字透出。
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
                .padding(horizontal = 26.dp, vertical = 16.dp)
                .shadow(
                    elevation = 26.dp,
                    shape = RoundedCornerShape(22.dp),
                    ambientColor = Color(0x66000000),
                    spotColor = Color(0x66000000)
                )
                .clip(RoundedCornerShape(22.dp))
                // 深色玻璃底板：模糊过的背景透上来一点，文字仍然压得住
                .background(Color(0xD91B1B22))
                .background(
                    Brush.verticalGradient(
                        listOf(Color(0x1FFFFFFF), Color(0x0AFFFFFF))
                    )
                )
                .border(1.dp, Color(0x3DFFFFFF), RoundedCornerShape(22.dp))
                .padding(10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            DialogWindowBlur(radiusDp = 48)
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
        container = Color(0x16FFFFFF),
        borderColor = Color(0x2EFFFFFF)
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
