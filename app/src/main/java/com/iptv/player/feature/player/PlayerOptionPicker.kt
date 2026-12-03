package com.iptv.player.feature.player

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.iptv.player.core.designsystem.theme.BrandBlue
import com.iptv.player.core.designsystem.theme.BrandBlueSoft
import com.iptv.player.core.designsystem.theme.IptvRadius
import com.iptv.player.core.designsystem.theme.SurfaceMist
import com.iptv.player.core.designsystem.theme.SurfaceWhite
import com.iptv.player.core.designsystem.theme.TextPrimary
import com.iptv.player.core.designsystem.theme.TextTertiary

/** 播放器选择器里的一条选项 */
data class PickerOption(
    val label: String,
    val detail: String? = null,
    val selected: Boolean = false,
    val enabled: Boolean = true,
    val onClick: () -> Unit
)

/**
 * 播放页「字幕 / 清晰度 / 音轨」统一样式：压暗画面 + 浅色白卡列表，
 * 标题在上、选项列表在下，配色与播放页一致（白卡 / 蓝色主色）。
 */
@Composable
fun PlayerOptionDialog(
    title: String,
    options: List<PickerOption>,
    onDismiss: () -> Unit,
    footer: (@Composable () -> Unit)? = null,
    extra: (@Composable () -> Unit)? = null
) {
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = false
        )
    ) {
        ImmersiveSheetEffect()
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color(0x8C03050A))
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = onDismiss
                ),
            contentAlignment = Alignment.Center
        ) {
            Surface(
                color = MaterialTheme.colorScheme.surface,
                shape = RoundedCornerShape(IptvRadius.lg),
                modifier = Modifier
                    .fillMaxWidth(0.9f)
                    .widthIn(max = 460.dp)
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = {}
                    )
            ) {
                Column(modifier = Modifier.padding(vertical = 6.dp)) {
                    Text(
                        text = title,
                        color = TextPrimary,
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(
                            start = 18.dp,
                            end = 18.dp,
                            top = 14.dp,
                            bottom = 12.dp
                        )
                    )

                    LazyColumn(modifier = Modifier.heightIn(max = 380.dp)) {
                        items(options) { option ->
                            OptionRow(option)
                        }
                    }

                    if (footer != null || extra != null) {
                        Spacer(modifier = Modifier.height(6.dp))
                        Column(
                            modifier = Modifier.padding(horizontal = 16.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            footer?.let {
                                Spacer(modifier = Modifier.height(2.dp))
                                it()
                            }
                            extra?.let { it() }
                        }
                    }

                    Spacer(modifier = Modifier.height(6.dp))
                }
            }
        }
    }
}

@Composable
private fun OptionRow(option: PickerOption) {
    val shape = RoundedCornerShape(percent = 50)
    val active = option.selected && option.enabled
    val alpha = if (option.enabled) 1f else 0.45f

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 3.dp)
            .clip(shape)
            .background(if (active) BrandBlueSoft else SurfaceMist)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                enabled = option.enabled,
                onClick = option.onClick
            )
            .padding(horizontal = 18.dp, vertical = 11.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = option.label,
                color = (if (active) BrandBlue else TextPrimary).copy(alpha = alpha),
                fontSize = 14.sp,
                fontWeight = if (active) FontWeight.SemiBold else FontWeight.Medium,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            option.detail?.let { detail ->
                Spacer(modifier = Modifier.height(3.dp))
                Text(
                    text = detail,
                    color = TextTertiary.copy(alpha = alpha),
                    fontSize = 12.sp,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
        if (active) {
            Icon(
                imageVector = Icons.Filled.Check,
                contentDescription = null,
                tint = BrandBlue,
                modifier = Modifier.size(17.dp)
            )
        }
    }
}

/** 选择器底部的次级操作按钮（浅蓝胶囊） */
@Composable
fun PickerActionButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .height(40.dp)
            .clip(RoundedCornerShape(20.dp))
            .background(BrandBlueSoft)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = text,
            color = BrandBlue,
            fontSize = 13.sp,
            fontWeight = FontWeight.Medium
        )
    }
}

/** 选择器下方的说明文字 */
@Composable
fun PickerHint(text: String, modifier: Modifier = Modifier) {
    Text(
        text = text,
        modifier = modifier,
        color = TextTertiary,
        fontSize = 12.sp,
        textAlign = TextAlign.Center,
        lineHeight = 18.sp
    )
}
