package com.iptv.player.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.iptv.player.core.designsystem.theme.BrandBlue
import com.iptv.player.core.designsystem.theme.BrandBlueDeep
import com.iptv.player.core.designsystem.theme.BrandBlueSoft
import com.iptv.player.core.designsystem.theme.BrandBlueStart
import com.iptv.player.core.designsystem.theme.FavoriteRed
import com.iptv.player.core.designsystem.theme.SurfaceMist
import com.iptv.player.core.designsystem.theme.TextPrimary
import com.iptv.player.core.designsystem.theme.TextTertiary

/** 弹窗按钮配色：浅灰深字 / 浅红红字 / 品牌实心白字 */
enum class PillTone { NEUTRAL, DANGER, BRAND }

/** 弹窗按钮（取消 / 关闭 / 保存 / 编辑 / 删除 / 确定），14dp 圆角 */

@Composable
fun PillDialogButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    tone: PillTone = PillTone.NEUTRAL,
    enabled: Boolean = true
) {
    val shape = RoundedCornerShape(14.dp)
    // 与频道卡片一致的玻璃白膜；品牌色/危险色仍保留实心强调
    val background = when (tone) {
        PillTone.NEUTRAL -> Color(0x24FFFFFF)
        PillTone.DANGER -> MaterialTheme.colorScheme.error.copy(alpha = 0.14f)
        PillTone.BRAND -> MaterialTheme.colorScheme.primary
    }
    val contentColor = when (tone) {
        PillTone.NEUTRAL -> MaterialTheme.colorScheme.onSurface
        PillTone.DANGER -> MaterialTheme.colorScheme.error
        PillTone.BRAND -> MaterialTheme.colorScheme.onPrimary
    }
    Row(
        modifier = modifier
            .heightIn(min = 46.dp)
            .clip(shape)
            .background(background)
            .border(
                1.dp,
                when (tone) {
                    PillTone.BRAND -> Color.Transparent
                    PillTone.DANGER -> Color(0x40FF8A8A)
                    PillTone.NEUTRAL -> Color(0x33FFFFFF)
                },
                shape
            )
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = 18.dp, vertical = 10.dp),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = text,
            color = if (enabled) contentColor else contentColor.copy(alpha = 0.45f),
            fontSize = 14.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

/** 弹窗里左右并排的两枚胶囊按钮（左：取消/关闭，右：保存/删除） */
@Composable
fun PillDialogButtonRow(
    secondaryText: String,
    onSecondary: () -> Unit,
    primaryText: String,
    onPrimary: () -> Unit,
    primaryTone: PillTone = PillTone.BRAND
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        PillDialogButton(
            text = secondaryText,
            onClick = onSecondary,
            modifier = Modifier.weight(1f)
        )
        PillDialogButton(
            text = primaryText,
            onClick = onPrimary,
            modifier = Modifier.weight(1f),
            tone = primaryTone
        )
    }
}

/** 弹窗里的选项（字幕 / 清晰度 / 音轨 / 语言 / 主题 / 节目单等），选中为主色浅底 */
@Composable
fun PillOptionButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    detail: String? = null,
    selected: Boolean = false,
    enabled: Boolean = true
) {
    val shape = RoundedCornerShape(16.dp)
    val alpha = if (enabled) 1f else 0.45f
    Row(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 44.dp)
            .clip(shape)
            .background(
                if (selected) Color(0x26FFFFFF) else Color(0x12FFFFFF)
            )
            .border(
                1.dp,
                if (selected) Color(0x66FFFFFF) else Color(0x24FFFFFF),
                shape
            )
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = 18.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = text,
                color = MaterialTheme.colorScheme.onSurface.copy(alpha = alpha),
                fontSize = 14.sp,
                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            if (detail != null) {
                Spacer(modifier = Modifier.height(3.dp))
                Text(
                    text = detail,
                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = alpha),
                    fontSize = 12.sp,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
        if (selected) {
            Spacer(modifier = Modifier.width(8.dp))
            Icon(
                imageVector = Icons.Filled.Check,
                contentDescription = null,
                tint = Color.White,
                modifier = Modifier.height(16.dp)
            )
        }
    }
}
