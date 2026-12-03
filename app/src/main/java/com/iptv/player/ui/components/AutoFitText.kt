package com.iptv.player.ui.components

import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.sp
import androidx.compose.ui.unit.takeOrElse

/**
 * 固定卡片里的单/双行文字：卡片尺寸由父布局固定，文字放不下时先缩小字号，
 * 缩到 [minFontSize] 仍放不下才省略。语言切换、系统字体放大都不会撑高卡片。
 *
 * 说明：缩小是在首次实际布局后逐级完成的，避免用字符数猜宽度导致不同语言下字号忽大忽小。
 */
@Composable
fun AutoFitText(
    text: String,
    style: TextStyle,
    modifier: Modifier = Modifier,
    color: Color = Color.Unspecified,
    maxLines: Int = 1,
    minFontSize: TextUnit = 9.sp,
    textAlign: TextAlign? = null
) {
    val baseSize = style.fontSize.takeOrElse { 14.sp }
    val fontScale = LocalDensity.current.fontScale
    var fontSize by remember(text, style, maxLines, fontScale) { mutableStateOf(baseSize) }
    val minSize = if (minFontSize < baseSize) minFontSize else baseSize * 0.7f
    val lineHeight = scaledLineHeight(style, fontSize, baseSize)

    Text(
        text = text,
        modifier = modifier,
        style = style.copy(fontSize = fontSize, lineHeight = lineHeight),
        color = color,
        maxLines = maxLines,
        overflow = TextOverflow.Ellipsis,
        textAlign = textAlign,
        onTextLayout = { layout ->
            if (layout.hasVisualOverflow && fontSize > minSize) {
                fontSize = (fontSize.value - 0.5f).sp
            }
        }
    )
}

private fun scaledLineHeight(style: TextStyle, fontSize: TextUnit, baseSize: TextUnit): TextUnit {
    val source = style.lineHeight
    if (source == TextUnit.Unspecified || baseSize.value <= 0f) return source
    return (source.value * fontSize.value / baseSize.value).sp
}
