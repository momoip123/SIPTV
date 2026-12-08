package com.iptv.player.feature.player

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.graphics.Brush
import com.iptv.player.ui.components.DialogWindowBlur
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalConfiguration
import com.iptv.player.ui.components.rememberWindowBlurAvailable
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
import com.iptv.player.core.designsystem.theme.AppBackground
import com.iptv.player.core.designsystem.theme.BrandBlue
import com.iptv.player.core.designsystem.theme.BrandBlueSoft
import com.iptv.player.core.designsystem.theme.IptvRadius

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
    extra: (@Composable () -> Unit)? = null,
    fullscreen: Boolean = false,
    glass: Boolean = true,
    cardOptions: Boolean = false
) {
    val screenHeight = LocalConfiguration.current.screenHeightDp.dp
    var shown by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { shown = true }
    // 系统窗口模糊不可用（老系统 / 低内存机型被系统禁用）时，玻璃面板必须换成厚磨砂
    val blurAvailable = rememberWindowBlurAvailable()
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = false
        )
    ) {
        ImmersiveSheetEffect()
        if (glass) DialogWindowBlur(radiusDp = 44)
        Box(
            modifier = Modifier
                .fillMaxSize()
                // 不再铺满整屏：非全屏是居中的小悬浮窗，全屏是从右侧滑入的窄抽屉
                .background(
                    when {
                        // 有真模糊时轻轻压暗即可；没有模糊必须压到能挡住正文的程度
                        glass && blurAvailable -> Color(0x1A03050A)
                        glass -> Color(0x8A03050A)
                        fullscreen -> Color(0x4D03050A)
                        else -> Color(0x3303050A)
                    }
                )
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = onDismiss
                ),
            contentAlignment = if (fullscreen) Alignment.CenterEnd else Alignment.Center
        ) {
            AnimatedVisibility(
                visible = shown,
                enter = if (fullscreen) {
                    slideInHorizontally(animationSpec = tween(220)) { it } + fadeIn(tween(160))
                } else {
                    fadeIn(tween(140)) + scaleIn(tween(160), initialScale = 0.94f)
                },
                exit = if (fullscreen) {
                    slideOutHorizontally(animationSpec = tween(160)) { it } + fadeOut(tween(120))
                } else {
                    fadeOut(tween(120))
                }
            ) {
            val panelShape = if (fullscreen) {
                RoundedCornerShape(topStart = IptvRadius.lg, bottomStart = IptvRadius.lg)
            } else {
                RoundedCornerShape(IptvRadius.lg)
            }
            // 字幕面板要玻璃质感：半透白膜 + 系统背景模糊；比例等面板仍用 App 背景色
            val glassColors = if (blurAvailable) {
                listOf(Color(0x1FFFFFFF), Color(0x12FFFFFF), Color(0x0CFFFFFF))
            } else {
                // 没有真模糊时用同样的白玻璃色系，但透明度拉到接近实底，避免字重在一起
                listOf(Color(0xF21A1D24), Color(0xEE181B22), Color(0xE8151820))
            }
            Box(
                modifier = Modifier
                    .then(
                        if (fullscreen) {
                            Modifier
                                .width(276.dp)
                                .heightIn(max = screenHeight * 0.68f)
                        } else {
                            Modifier
                                .fillMaxWidth(0.86f)
                                .widthIn(max = 340.dp)
                                .heightIn(max = screenHeight * 0.66f)
                        }
                    )
                    .clip(panelShape)
                    .then(
                        if (glass) {
                            Modifier
                                .background(Brush.verticalGradient(glassColors))
                                .border(1.dp, Color(0x33FFFFFF), panelShape)
                        } else {
                            Modifier.background(AppBackground)
                        }
                    )
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = {}
                    )
            ) {
                Column(modifier = Modifier.padding(vertical = 6.dp)) {
                    Text(
                        text = title,
                        color = Color.White,
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(
                            start = 18.dp,
                            end = 18.dp,
                            top = 14.dp,
                            bottom = 12.dp
                        )
                    )

                    LazyColumn(modifier = Modifier.heightIn(max = if (fullscreen) 320.dp else 360.dp)) {
                        items(options) { option ->
                            OptionRow(option, card = cardOptions)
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
}

@Composable
private fun OptionRow(option: PickerOption, card: Boolean = false) {
    val active = option.selected && option.enabled
    val alpha = if (option.enabled) 1f else 0.45f
    // 卡片形态完全对齐频道卡片：52dp 高、白膜 0.045、10% 白边、14dp 内边距
    val shape = if (card) RoundedCornerShape(IptvRadius.card) else RoundedCornerShape(percent = 50)
    val labelColor = if (card) Color.White.copy(alpha = alpha)
    else MaterialTheme.colorScheme.onSurface.copy(alpha = alpha)
    val detailColor = if (card) Color(0xFFB6C2D2).copy(alpha = alpha)
    else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = alpha)

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(
                horizontal = if (card) 8.dp else 12.dp,
                vertical = if (card) 3.dp else 2.dp
            )
            .height(if (card) 52.dp else 44.dp)
            .clip(shape)
            .then(
                if (card) {
                    Modifier
                        .background(Color.White.copy(alpha = if (active) 0.10f else 0.045f))
                        .border(
                            1.dp,
                            Color.White.copy(alpha = if (active) 0.22f else 0.10f),
                            shape
                        )
                } else Modifier
            )
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                enabled = option.enabled,
                onClick = option.onClick
            )
            .padding(horizontal = if (card) 14.dp else 18.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = option.label,
                color = labelColor,
                fontSize = if (card) 15.sp else 14.sp,
                fontWeight = if (active || card) FontWeight.SemiBold else FontWeight.Medium,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            option.detail?.let { detail ->
                Spacer(modifier = Modifier.height(3.dp))
                Text(
                    text = detail,
                    color = detailColor,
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
                tint = if (card) Color(0xFF34C759) else MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.size(if (card) 18.dp else 17.dp)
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
            .background(Color(0x1FFFFFFF))
            .border(1.dp, Color(0x33FFFFFF), RoundedCornerShape(20.dp))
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
        modifier = modifier,
        color = Color.White.copy(alpha = 0.72f),
        fontSize = 12.sp,
        textAlign = TextAlign.Center,
        lineHeight = 18.sp
    )
}
