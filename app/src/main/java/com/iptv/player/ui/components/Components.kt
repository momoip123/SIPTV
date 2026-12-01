package com.iptv.player.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.iptv.player.core.designsystem.theme.AppBackground
import com.iptv.player.core.designsystem.theme.BrandBlue
import com.iptv.player.core.designsystem.theme.BrandBlueSoft
import com.iptv.player.core.designsystem.theme.BrandBlueStart
import com.iptv.player.core.designsystem.theme.IptvRadius
import com.iptv.player.core.designsystem.theme.IptvSpacing
import com.iptv.player.core.designsystem.theme.IptvText
import com.iptv.player.core.designsystem.theme.SurfaceWhite
import com.iptv.player.core.designsystem.theme.TextPrimary
import com.iptv.player.core.designsystem.theme.TextSecondary

/** 页面背景色（浅灰） */
val AppBg = AppBackground

/** 轻阴影：只给白色卡片用，保持干净的极简观感 */
@Composable
fun Modifier.cardShadow(shape: Shape = RoundedCornerShape(IptvRadius.lg)): Modifier =
    this.shadow(
        elevation = 8.dp,
        shape = shape,
        ambientColor = Color(0x14101828),
        spotColor = Color(0x14101828)
    )

/**
 * 毛玻璃底（仅顶部栏 / 底部栏使用）。
 * Compose 没有真正的 backdrop blur，这里用「半透明白 + 高光描边 + 轻投影」模拟磨砂质感，
 * 背景与卡片一律不做模糊。
 */
@Composable
fun Modifier.glass(shape: Shape, alpha: Float = 0.82f): Modifier = this
    .shadow(
        elevation = 10.dp,
        shape = shape,
        ambientColor = Color(0x1A101828),
        spotColor = Color(0x1A101828)
    )
    .clip(shape)
    .background(Color.White.copy(alpha = alpha))
    .border(
        width = 1.dp,
        brush = Brush.verticalGradient(
            listOf(Color.White.copy(alpha = 0.90f), Color.White.copy(alpha = 0.30f))
        ),
        shape = shape
    )

/** 顶部毛玻璃标题栏：标题直接放在玻璃里，不额外压一层白板 */
@Composable
fun IptvGlassTopBar(
    title: String,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    onBack: (() -> Unit)? = null,
    actions: @Composable () -> Unit = {}
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .glass(RoundedCornerShape(bottomStart = IptvRadius.lg, bottomEnd = IptvRadius.lg))
            .windowInsetsPadding(WindowInsets.statusBars)
            .padding(
                horizontal = IptvSpacing.screenHorizontal,
                vertical = IptvSpacing.md
            ),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (onBack != null) {
            IconButton(onClick = onBack, modifier = Modifier.size(36.dp)) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = "返回",
                    tint = TextPrimary
                )
            }
            Spacer(modifier = Modifier.width(IptvSpacing.xs))
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = IptvText.pageTitle,
                color = TextPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (subtitle != null) {
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = subtitle,
                    style = IptvText.subtitle,
                    color = TextSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
        actions()
    }
}

/** 兼容旧调用：默认顶栏即毛玻璃顶栏 */
@Composable
fun IptvTopBar(
    title: String,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    onBack: (() -> Unit)? = null,
    actions: @Composable () -> Unit = {}
) = IptvGlassTopBar(title = title, modifier = modifier, subtitle = subtitle, onBack = onBack, actions = actions)

/** 统一白色卡片：20dp 圆角 + 轻阴影 */
@Composable
fun IptvCard(
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    shape: Shape = RoundedCornerShape(IptvRadius.lg),
    content: @Composable () -> Unit
) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .cardShadow(shape)
            .clip(shape)
            .background(SurfaceWhite)
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
    ) {
        content()
    }
}

/** 主按钮：2B8CFF -> 0A6CFF 渐变，圆角 16dp，文字 16sp 白色 */
@Composable
fun PrimaryButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    icon: ImageVector? = null,
    height: Dp = 52.dp
) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(height)
            .shadow(
                elevation = if (enabled) 14.dp else 0.dp,
                shape = RoundedCornerShape(IptvRadius.md),
                ambientColor = Color(0x332B8CFF),
                spotColor = Color(0x332B8CFF)
            )
            .clip(RoundedCornerShape(IptvRadius.md))
            .background(
                if (enabled) Brush.horizontalGradient(listOf(BrandBlueStart, BrandBlue))
                else Brush.horizontalGradient(listOf(Color(0xFFB9C2CF), Color(0xFFB9C2CF)))
            )
            .clickable(enabled = enabled, onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            if (icon != null) {
                Icon(imageVector = icon, contentDescription = null, tint = Color.White, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(IptvSpacing.sm))
            }
            Text(text = text, style = IptvText.button, color = Color.White)
        }
    }
}

/** 次按钮：浅蓝底主色字 */
@Composable
fun SecondaryButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true
) {
    Box(
        modifier = modifier
            .height(48.dp)
            .clip(RoundedCornerShape(IptvRadius.md))
            .background(BrandBlueSoft)
            .clickable(enabled = enabled, onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Text(text = text, style = IptvText.chip, color = BrandBlue)
    }
}

/** 分组标题（17sp 加粗），右侧可带 14sp 蓝色文字操作 */
@Composable
fun SectionHeader(
    title: String,
    modifier: Modifier = Modifier,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = title,
            style = IptvText.sectionTitle,
            color = TextPrimary,
            modifier = Modifier.weight(1f)
        )
        if (actionLabel != null && onAction != null) {
            TextButton(onClick = onAction, contentPadding = PaddingValues(horizontal = 4.dp)) {
                Text(text = actionLabel, style = IptvText.chip, color = BrandBlue)
            }
        }
    }
}

/** 搜索框：白底圆角 16dp */
@Composable
fun SearchInput(
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    modifier: Modifier = Modifier
) {
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        modifier = modifier.fillMaxWidth(),
        placeholder = { Text(text = placeholder, style = IptvText.caption, color = TextSecondary) },
        leadingIcon = {
            Icon(imageVector = Icons.Filled.Search, contentDescription = null, tint = TextSecondary)
        },
        singleLine = true,
        shape = RoundedCornerShape(IptvRadius.md),
        keyboardOptions = KeyboardOptions(imeAction = androidx.compose.ui.text.input.ImeAction.Search),
        colors = OutlinedTextFieldDefaults.colors(
            focusedContainerColor = SurfaceWhite,
            unfocusedContainerColor = SurfaceWhite,
            focusedBorderColor = BrandBlue.copy(alpha = 0.4f),
            unfocusedBorderColor = Color.Transparent
        )
    )
}

/** 空状态 */
@Composable
fun EmptyState(
    icon: ImageVector,
    title: String,
    description: String,
    modifier: Modifier = Modifier,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = IptvSpacing.xxl, vertical = IptvSpacing.xxl),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Box(
            modifier = Modifier
                .size(64.dp)
                .clip(RoundedCornerShape(IptvRadius.lg))
                .background(BrandBlueSoft),
            contentAlignment = Alignment.Center
        ) {
            Icon(imageVector = icon, contentDescription = null, tint = BrandBlue, modifier = Modifier.size(30.dp))
        }
        Spacer(modifier = Modifier.height(IptvSpacing.lg))
        Text(text = title, style = IptvText.sectionTitle, color = TextPrimary)
        Spacer(modifier = Modifier.height(IptvSpacing.xs))
        Text(
            text = description,
            style = IptvText.caption,
            color = TextSecondary,
            textAlign = androidx.compose.ui.text.style.TextAlign.Center
        )
        if (actionLabel != null && onAction != null) {
            Spacer(modifier = Modifier.height(IptvSpacing.xl))
            PrimaryButton(
                text = actionLabel,
                onClick = onAction,
                modifier = Modifier.width(200.dp),
                icon = Icons.Filled.Add,
                height = 48.dp
            )
        }
    }
}

/** 设置项：开关（行高 56dp） */
@Composable
fun SettingSwitchRow(
    title: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    description: String? = null,
    enabled: Boolean = true
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 56.dp)
            .padding(horizontal = IptvSpacing.lg, vertical = IptvSpacing.md),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(text = title, style = IptvText.body16, color = TextPrimary)
            if (description != null) {
                Text(text = description, style = IptvText.caption, color = TextSecondary)
            }
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            enabled = enabled,
            colors = SwitchDefaults.colors(
                checkedThumbColor = Color.White,
                checkedTrackColor = BrandBlue
            )
        )
    }
}

/** 设置项：可点击选择（行高 56dp） */
@Composable
fun SettingValueRow(
    title: String,
    value: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    description: String? = null,
    trailing: @Composable (() -> Unit)? = null
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 56.dp)
            .clickable(onClick = onClick)
            .padding(horizontal = IptvSpacing.lg, vertical = IptvSpacing.md),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(text = title, style = IptvText.body16, color = TextPrimary)
            if (description != null) {
                Text(text = description, style = IptvText.caption, color = TextSecondary)
            }
        }
        if (trailing != null) {
            trailing()
        } else {
            Text(text = value, style = IptvText.caption, color = BrandBlue)
            Icon(
                imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                contentDescription = null,
                tint = TextSecondary
            )
        }
    }
}

/** 分割线 */
@Composable
fun IptvDivider(modifier: Modifier = Modifier) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = IptvSpacing.lg)
            .height(1.dp)
            .background(Color(0xFFEFF1F4))
    )
}

/** 小标签 */
@Composable
fun InfoPill(
    text: String,
    modifier: Modifier = Modifier,
    highlighted: Boolean = false
) {
    Surface(
        shape = RoundedCornerShape(IptvRadius.pill),
        color = if (highlighted) BrandBlueSoft else SurfaceWhite,
        border = if (highlighted) null else BorderStroke(1.dp, Color(0xFFE8EAED)),
        modifier = modifier
    ) {
        Text(
            text = text,
            style = IptvText.caption,
            color = if (highlighted) BrandBlue else TextSecondary,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 3.dp)
        )
    }
}
