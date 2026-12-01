package com.iptv.player.feature.player

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties

/** 播放器底部选择器里的一张“档位卡片” */
data class PickerOption(
    val label: String,
    val detail: String? = null,
    val selected: Boolean = false,
    val enabled: Boolean = true,
    val onClick: () -> Unit
)

private val PickerCardBg = Color(0xF214171C)
private val PickerCardBorder = Color(0x26FFFFFF)
private val PickerAccent = Color(0xFFFF3B30)
private val PickerTextDim = Color(0xFFA9B0BC)

/**
 * 播放页「字幕 / 清晰度 / 音轨」统一样式：全屏半透明遮罩 + 居中标题 + 横向档位卡片。
 * 横屏与竖屏共用，卡片尺寸随屏宽自动收放。
 */
@Composable
fun PlayerOptionDialog(
    title: String,
    options: List<PickerOption>,
    onDismiss: () -> Unit,
    footer: (@Composable () -> Unit)? = null,
    extra: (@Composable () -> Unit)? = null
) {
    val wide = LocalConfiguration.current.screenWidthDp >= 600
    val cardWidth = if (wide) 158.dp else 108.dp
    val cardHeight = if (wide) 148.dp else 116.dp
    val gap = if (wide) 16.dp else 11.dp
    val titleSize = if (wide) 20.sp else 16.sp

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
                .background(Color(0x9E03050A))
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = onDismiss
                )
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = {}
                    )
                    .padding(vertical = if (wide) 28.dp else 20.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                Text(
                    text = title,
                    color = Color.White,
                    fontSize = titleSize,
                    fontWeight = FontWeight.Bold
                )

                Spacer(modifier = Modifier.height(if (wide) 22.dp else 14.dp))

                LazyRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(gap, Alignment.CenterHorizontally),
                    contentPadding = PaddingValues(horizontal = 24.dp)
                ) {
                    items(options) { option ->
                        PickerCard(
                            option = option,
                            width = cardWidth,
                            height = cardHeight,
                            wide = wide
                        )
                    }
                }

                if (footer != null) {
                    Spacer(modifier = Modifier.height(if (wide) 24.dp else 16.dp))
                    footer()
                }

                if (extra != null) {
                    Spacer(modifier = Modifier.height(if (wide) 20.dp else 14.dp))
                    extra()
                }
            }
        }
    }
}

@Composable
private fun PickerCard(
    option: PickerOption,
    width: androidx.compose.ui.unit.Dp,
    height: androidx.compose.ui.unit.Dp,
    wide: Boolean
) {
    val shape = RoundedCornerShape(if (wide) 14.dp else 12.dp)
    val activeColor = if (option.selected) PickerAccent else Color.White
    val alpha = if (option.enabled) 1f else 0.45f

    Box(
        modifier = Modifier
            .width(width)
            .height(height)
            .clip(shape)
            .background(PickerCardBg)
            .border(1.dp, PickerCardBorder, shape)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                enabled = option.enabled,
                onClick = option.onClick
            )
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 10.dp, vertical = if (wide) 16.dp else 12.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Text(
                text = option.label,
                color = activeColor.copy(alpha = alpha),
                fontSize = if (wide) 19.sp else 15.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center
            )
            option.detail?.let { detail ->
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = detail,
                    color = (if (option.selected) PickerAccent else PickerTextDim).copy(alpha = alpha),
                    fontSize = if (wide) 12.sp else 10.5.sp,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    textAlign = TextAlign.Center
                )
            }
        }

        if (option.selected) {
            Box(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = if (wide) 12.dp else 9.dp)
                    .width(width - if (wide) 28.dp else 22.dp)
                    .height(3.dp)
                    .clip(RoundedCornerShape(2.dp))
                    .background(PickerAccent)
            )
        }
    }
}

/** 选择器底部的次级操作按钮（深色玻璃胶囊） */
@Composable
fun PickerActionButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .height(42.dp)
            .clip(RoundedCornerShape(21.dp))
            .background(Color(0x1FFFFFFF))
            .border(1.dp, Color(0x33FFFFFF), RoundedCornerShape(21.dp))
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = text,
            color = Color.White,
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
        modifier = modifier.widthIn(max = 460.dp),
        color = PickerTextDim,
        fontSize = 12.sp,
        textAlign = TextAlign.Center,
        lineHeight = 18.sp
    )
}
