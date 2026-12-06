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
 * 添加类型选择弹窗：iOS 液态白玻璃底板——半透冷白 + 高光渐变 + 细白边 + 柔和投影，
 * 背后窗口做系统级高斯模糊，尺寸只包住两个操作项。
 */
@Composable
fun AddSourceTypeDialog(
    onDismiss: () -> Unit,
    onAddSource: () -> Unit,
    onAddEpg: () -> Unit,
    onAddWeb: () -> Unit,
    /** 「自动更新 M3U」：只有这一类源会开启失效自愈 */
    onAddAuto: () -> Unit = {},
    /** 「收音机源」：导入的频道只出现在收音机页 */
    onAddRadio: () -> Unit = {}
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
                    elevation = 30.dp,
                    shape = RoundedCornerShape(24.dp),
                    ambientColor = Color(0x40000000),
                    spotColor = Color(0x40000000)
                )
                .clip(RoundedCornerShape(24.dp))
                // 液态白玻璃：冷白半透底 + 顶部高光，模糊后的背景透上来呈磨砂质感
                .background(Color(0xCCF4F5F9))
                .background(
                    Brush.verticalGradient(
                        listOf(Color(0xD9FFFFFF), Color(0x4DFFFFFF))
                    )
                )
                .border(1.dp, Color(0xA6FFFFFF), RoundedCornerShape(24.dp))
                .padding(10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            DialogWindowBlur(radiusDp = 48)
            PillAction(
                label = stringResource(R.string.config_add_source),
                onClick = onAddSource
            )
            PillAction(
                label = stringResource(R.string.config_add_auto),
                onClick = onAddAuto
            )
            PillAction(
                label = stringResource(R.string.config_add_radio),
                onClick = onAddRadio
            )
            PillAction(
                label = stringResource(R.string.config_add_web),
                onClick = onAddWeb
            )
            PillAction(
                label = stringResource(R.string.config_epg_add),
                onClick = onAddEpg
            )
        }
    }
}

/** 液态白底上的深色文字，保证对比度 */
private val DialoTextColor = Color(0xFF1B1C20)

@Composable
private fun PillAction(
    label: String,
    onClick: () -> Unit
) {
    IptvCard(
        modifier = Modifier.height(68.dp),
        onClick = onClick,
        shape = RoundedCornerShape(16.dp),
        container = Color(0x0F1B1C20),
        borderColor = Color(0x141B1C20)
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
                color = DialoTextColor,
                maxLines = 1,
                modifier = Modifier.weight(1f)
            )
        }
    }
}
