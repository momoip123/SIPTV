package com.iptv.player.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.DialogWindowProvider
import android.os.Build
import android.view.View
import com.iptv.player.core.designsystem.theme.TransparentCardBorder
import com.iptv.player.core.designsystem.theme.BrandBlueDeep
import com.iptv.player.core.designsystem.theme.BrandBlueStart
import com.iptv.player.core.designsystem.theme.CardShadowColor
import com.iptv.player.core.designsystem.theme.IptvRadius
import com.iptv.player.core.designsystem.theme.IptvSpacing
import com.iptv.player.core.designsystem.theme.IptvText
import kotlinx.coroutines.launch

/** 品牌渐变只保留给 Logo / 极少数强调位，不再用于整页或主按钮。 */
val BrandGradient: Brush
    get() = Brush.linearGradient(
        colors = listOf(BrandBlueStart, BrandBlueDeep),
        start = androidx.compose.ui.geometry.Offset.Zero,
        end = androidx.compose.ui.geometry.Offset(500f, 500f)
    )

/**
 * 页面底色：蓝白渐变。顶部偏天的浅蓝，向下过渡到近白，
 * 再叠两团极淡的蓝色柔光，干净、亮、没有脏灰。
 */
fun Modifier.iptvPageGradient(): Modifier = drawBehind {
    drawRect(
        brush = Brush.verticalGradient(
            colors = listOf(
                Color(0xFFE7F0FE),
                Color(0xFFF7FAFF),
                Color(0xFFEDF4FF)
            ),
            startY = 0f,
            endY = size.height
        )
    )
    val maxSide = maxOf(size.width, size.height)
    // 左上：淡天蓝
    drawRect(
        brush = Brush.radialGradient(
            colors = listOf(Color(0x6687B8FF), Color(0x2E9CC6FF), Color(0x009CC6FF)),
            center = Offset(size.width * 0.08f, size.height * 0.02f),
            radius = maxSide * 0.62f
        )
    )
    // 右上：浅蓝紫
    drawRect(
        brush = Brush.radialGradient(
            colors = listOf(Color(0x4D9AB8FF), Color(0x1FA9C4FF), Color(0x00A9C4FF)),
            center = Offset(size.width * 0.94f, size.height * 0.12f),
            radius = maxSide * 0.55f
        )
    )
    // 底部：干净的冷白
    drawRect(
        brush = Brush.radialGradient(
            colors = listOf(Color(0x59FFFFFF), Color(0x1AFFFFFF), Color(0x00FFFFFF)),
            center = Offset(size.width * 0.5f, size.height * 0.95f),
            radius = maxSide * 0.70f
        )
    )
}

/** 页面背景：统一蓝白渐变铺底，所有主页面共用。 */
@Composable
fun IptvPageBackground(modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    Box(
        modifier = modifier
            .fillMaxSize()
            .iptvPageGradient()
    ) {
        content()
    }
}

/** 卡片 / 输入框底色：蓝白主题下为纯白，确保背后内容不透出。 */
@Composable
fun glassSurfaceColor(): Color {
    val dark = MaterialTheme.colorScheme.background.luminance() < 0.5f
    return if (dark) Color(0xCC1A1D24) else Color(0xFFFFFFFF)
}

/** 卡片底：白色微渐变，配合淡蓝描边形成层次。 */
@Composable
fun glassCardBrush(): Brush {
    val dark = MaterialTheme.colorScheme.background.luminance() < 0.5f
    return if (dark) {
        Brush.verticalGradient(
            listOf(Color(0xE61A1D24), Color(0xD914171D))
        )
    } else {
        Brush.verticalGradient(
            listOf(Color(0xFFFFFFFF), Color(0xFFFAFCFF))
        )
    }
}

/** 卡片描边：浅色模式为淡蓝线，深色模式为极细白线。 */
@Composable
fun glassBorderColor(): Color {
    val dark = MaterialTheme.colorScheme.background.luminance() < 0.5f
    return if (dark) Color.White.copy(alpha = 0.28f)
    else Color(0xFFC9DAEE)
}

/**
 * 浅蓝弥散底：用于需要一点层次的强调卡片（如正在播放、置顶区块）。
 * 白底上叠极淡的蓝，比纯白更有空气感，但不会发灰。
 */
fun Modifier.diffuseDarkBackground(): Modifier = drawBehind {
    drawRect(
        brush = Brush.verticalGradient(
            colors = listOf(Color(0xFFFFFFFF), Color(0xFFF4F8FF), Color(0xFFE9F1FD)),
            startY = 0f,
            endY = size.height
        )
    )
    val maxSide = maxOf(size.width, size.height)
    drawRect(
        brush = Brush.radialGradient(
            colors = listOf(Color(0x3D9CC2FF), Color(0x1A7FB0FF), Color(0x007FB0FF)),
            center = Offset(size.width * 0.88f, size.height * 0.06f),
            radius = maxSide * 0.70f
        )
    )
}

/** 轻量图标底 / 小控件底：surfaceVariant + 细边，替代毛玻璃。 */
@Composable
fun Modifier.glassPill(shape: Shape = RoundedCornerShape(IptvRadius.tile)): Modifier = this
    .clip(shape)
    .background(glassSurfaceColor())
    .border(1.dp, glassBorderColor(), shape)

/** 台标底板：淡蓝渐变 + 浅蓝细边，和白色卡片区分出层次。 */
@Composable
fun Modifier.glassPlate(shape: Shape = RoundedCornerShape(IptvRadius.logo)): Modifier = this
    .clip(shape)
    .background(
        Brush.verticalGradient(listOf(Color(0xFFF4F8FF), Color(0xFFE4EEFC)))
    )
    .border(1.dp, Color(0xFFD6E4F7), shape)

/** 极轻阴影：不靠大投影营造层次，边框 + 留白为主。 */
@Composable
fun Modifier.cardShadow(shape: Shape = RoundedCornerShape(IptvRadius.card)): Modifier =
    this.shadow(
        elevation = 14.dp,
        shape = shape,
        ambientColor = CardShadowColor,
        spotColor = CardShadowColor
    )

/** 兼容旧调用：改为实体 surface，无模糊。 */
@Composable
fun Modifier.glass(shape: Shape, alpha: Float = 0.96f): Modifier = this
    .clip(shape)
    .background(MaterialTheme.colorScheme.surface.copy(alpha = alpha))
    .border(1.dp, MaterialTheme.colorScheme.outlineVariant, shape)

/** 页面标题区：大标题 + 一行说明，左侧返回；不再有白色标题板。 */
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
            .windowInsetsPadding(WindowInsets.statusBars)
            .padding(
                start = if (onBack != null) 10.dp else 20.dp,
                end = 16.dp,
                top = 12.dp,
                bottom = 10.dp
            ),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (onBack != null) {
            IptvIconButton(
                icon = Icons.AutoMirrored.Filled.ArrowBack,
                contentDescription = "返回",
                onClick = onBack
            )
            Spacer(modifier = Modifier.width(10.dp))
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = IptvText.pageTitle,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1
            )
            if (subtitle != null) {
                Spacer(modifier = Modifier.height(3.dp))
                Text(
                    text = subtitle,
                    style = IptvText.subtitle,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1
                )
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) { actions() }
    }
}

/** Android 12+ 给弹窗窗口加背景模糊；低版本由半透明深色底兜底。 */
@Composable
internal fun DialogWindowBlur(radiusDp: Int = 28) {
    val view = LocalView.current
    LaunchedEffect(view) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) return@LaunchedEffect
        var current: View? = view
        while (current != null) {
            if (current is DialogWindowProvider) {
                runCatching {
                    val radiusPx = (radiusDp * view.resources.displayMetrics.density).toInt()
                    current.window?.setBackgroundBlurRadius(radiusPx)
                }
                break
            }
            current = current.parent as? View
        }
    }
}

/** 弹窗面板：高不透明深色底 + Android 12+ 背景模糊，避免页面文字透出。 */
@Composable
fun GlassAlertDialog(
    onDismissRequest: () -> Unit,
    confirmButton: @Composable () -> Unit,
    modifier: Modifier = Modifier,
    dismissButton: (@Composable () -> Unit)? = null,
    icon: (@Composable () -> Unit)? = null,
    title: (@Composable () -> Unit)? = null,
    text: (@Composable () -> Unit)? = null,
    properties: DialogProperties = DialogProperties()
) {
    val shape = RoundedCornerShape(24.dp)
    AlertDialog(
        onDismissRequest = onDismissRequest,
        confirmButton = {
            DialogWindowBlur()
            confirmButton()
        },
        modifier = modifier.border(1.dp, TransparentCardBorder, shape),
        dismissButton = dismissButton,
        icon = icon,
        title = title,
        text = text,
        shape = shape,
        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.92f),
        tonalElevation = 0.dp,
        properties = properties
    )
}

@Composable
fun IptvFixedTopBarPage(
    title: String,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    onBack: (() -> Unit)? = null,
    actions: @Composable () -> Unit = {},
    pinnedContent: @Composable ColumnScope.() -> Unit = {},
    content: @Composable ColumnScope.() -> Unit
) {
    val scrollState = rememberScrollState()
    Column(modifier = modifier) {
        // 标题区固定，不参与下方内容滚动
        IptvTopBar(
            title = title,
            subtitle = subtitle,
            onBack = onBack,
            actions = actions
        )
        // 标题下方需要常驻的板块（如配置分段、我的资料卡）
        pinnedContent()
        Box(modifier = Modifier.fillMaxWidth().weight(1f)) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(scrollState),
                content = content
            )
            // 只在内容真正滚动后出现顶部遮罩，静止时不压暗第一行内容
            if (scrollState.value > 0) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(18.dp)
                        .background(
                            Brush.verticalGradient(
                                listOf(Color(0x14000000), Color.Transparent)
                            )
                        )
                )
            }
        }
    }
}

@Composable
fun IptvTopBar(
    title: String,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    onBack: (() -> Unit)? = null,
    actions: @Composable () -> Unit = {}
) = IptvGlassTopBar(title = title, modifier = modifier, subtitle = subtitle, onBack = onBack, actions = actions)

/** 顶部图标按钮：surfaceVariant 底 + 细边框，40dp。 */
@Composable
fun IptvIconButton(
    icon: ImageVector,
    contentDescription: String?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .size(40.dp)
            .clip(RoundedCornerShape(16.dp))
            .background(glassSurfaceColor())
            .border(1.dp, glassBorderColor(), RoundedCornerShape(16.dp))
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.size(19.dp)
        )
    }
}

/** 浮起白卡的底色：浅色模式纯白，深色模式保持深色 surface。 */
@Composable
fun elevatedCardColor(): Color = glassSurfaceColor()

/** 统一卡片：浅色底用乳白渐变毛玻璃，深色底用低亮玻璃，圆角 + 高光描边。 */
@Composable
fun IptvCard(
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    shape: Shape = RoundedCornerShape(IptvRadius.card),
    container: Color? = null,
    darkMask: Boolean = false,
    borderColor: Color? = null,
    content: @Composable () -> Unit
) {
    val dark = MaterialTheme.colorScheme.background.luminance() < 0.5f
    val fillModifier = when {
        container != null -> Modifier.background(container)
        darkMask -> Modifier.diffuseDarkBackground()
        else -> Modifier.background(glassCardBrush())
    }
    Box(
        modifier = modifier
            .fillMaxWidth()
            .then(
                if (!dark && container == null) {
                    Modifier.shadow(
                        elevation = 8.dp,
                        shape = shape,
                        ambientColor = Color(0x14000000),
                        spotColor = Color(0x14000000)
                    )
                } else Modifier
            )
            .clip(shape)
            .then(fillModifier)
            .border(
                1.dp,
                borderColor ?: if (darkMask) Color.White.copy(alpha = 0.14f) else glassBorderColor(),
                shape
            )
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
    ) {
        content()
    }
}

/** 主按钮：实心品牌色，14dp 圆角，不再使用胶囊 + 渐变。 */
@Composable
fun PrimaryButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    icon: ImageVector? = null,
    height: Dp = 50.dp
) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(height)
            .clip(RoundedCornerShape(IptvRadius.button))
            .background(
                if (enabled) MaterialTheme.colorScheme.primary
                else MaterialTheme.colorScheme.surfaceVariant
            )
            .clickable(enabled = enabled, onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            if (icon != null) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = if (enabled) MaterialTheme.colorScheme.onPrimary
                    else MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
            }
            Text(
                text = text,
                style = IptvText.button,
                color = if (enabled) MaterialTheme.colorScheme.onPrimary
                else MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

/** 次按钮：描边 / 浅底，和主按钮同一圆角。 */
@Composable
fun SecondaryButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true
) {
    Box(
        modifier = modifier
            .height(46.dp)
            .clip(RoundedCornerShape(IptvRadius.button))
            .background(MaterialTheme.colorScheme.surfaceVariant)
            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(IptvRadius.button))
            .clickable(enabled = enabled, onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Text(text = text, style = IptvText.chip, color = MaterialTheme.colorScheme.onSurface)
    }
}

/** 分组标题：18sp，右侧文字操作。 */
@Composable
fun SectionHeader(
    title: String,
    modifier: Modifier = Modifier,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 2.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = title,
            style = IptvText.sectionTitle,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.weight(1f)
        )
        if (actionLabel != null && onAction != null) {
            Text(
                text = actionLabel,
                style = IptvText.chip,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier
                    .clip(RoundedCornerShape(10.dp))
                    .clickable(onClick = onAction)
                    .padding(horizontal = 8.dp, vertical = 5.dp)
            )
        }
    }
}

/** 搜索框：填充式，14dp 圆角，无外描边，带清除按钮。 */
@Composable
fun SearchInput(
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    modifier: Modifier = Modifier,
    onClear: (() -> Unit)? = null
) {
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        modifier = modifier
            .fillMaxWidth()
            .height(48.dp),
        placeholder = {
            Text(
                text = placeholder,
                style = IptvText.body15,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        },
        leadingIcon = {
            Icon(
                imageVector = Icons.Filled.Search,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(19.dp)
            )
        },
        trailingIcon = if (value.isNotBlank() && onClear != null) {
            {
                Icon(
                    imageVector = Icons.Filled.Close,
                    contentDescription = "清除",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier
                        .size(18.dp)
                        .clickable(onClick = onClear)
                )
            }
        } else null,
        singleLine = true,
        shape = RoundedCornerShape(IptvRadius.cardTight),
        keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(
            imeAction = androidx.compose.ui.text.input.ImeAction.Search
        ),
        colors = OutlinedTextFieldDefaults.colors(
            focusedContainerColor = glassSurfaceColor(),
            unfocusedContainerColor = glassSurfaceColor(),
            focusedBorderColor = glassBorderColor(),
            unfocusedBorderColor = glassBorderColor(),
            cursorColor = MaterialTheme.colorScheme.primary
        )
    )
}

/** 空状态：76dp 图标块 + 20sp 标题 + 14sp 说明 + 实体按钮。 */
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
            .padding(horizontal = 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Box(
            modifier = Modifier
                .size(76.dp)
                .clip(RoundedCornerShape(24.dp))
                .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.14f))
                .border(1.dp, glassBorderColor(), RoundedCornerShape(24.dp)),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(38.dp)
            )
        }
        Spacer(modifier = Modifier.height(18.dp))
        Text(
            text = title,
            style = IptvText.emptyTitle,
            color = MaterialTheme.colorScheme.onSurface,
            textAlign = TextAlign.Center
        )
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = description,
            style = IptvText.emptyDesc,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
            modifier = Modifier.widthIn(max = 300.dp)
        )
        if (actionLabel != null && onAction != null) {
            Spacer(modifier = Modifier.height(22.dp))
            PrimaryButton(
                text = actionLabel,
                onClick = onAction,
                modifier = Modifier.width(190.dp),
                icon = Icons.Filled.Add,
                height = 46.dp
            )
        }
    }
}

/** 圆圈对勾开关：启用为蓝底白勾，未启用为浅蓝空心圆 + 淡蓝勾。 */
@Composable
fun CircleCheckToggle(
    checked: Boolean,
    contentDescription: String,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    size: Dp = 26.dp
) {
    Box(
        modifier = modifier
            .size(size)
            .clip(CircleShape)
            .background(
                if (checked) MaterialTheme.colorScheme.primary
                else Color(0xFFFFFFFF)
            )
            .border(
                width = 1.dp,
                color = if (checked) MaterialTheme.colorScheme.primary
                else Color(0xFFC6D8EE),
                shape = CircleShape
            )
            .clickable(enabled = enabled) { onCheckedChange(!checked) },
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = Icons.Filled.Check,
            contentDescription = contentDescription,
            tint = if (checked) Color.White else Color(0xFFB4C4D8),
            modifier = Modifier.size(size * 0.48f)
        )
    }
}

/** 设置项：开关。 */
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
            .heightIn(min = 54.dp)
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = IptvText.body16,
                color = MaterialTheme.colorScheme.onSurface
            )
            if (description != null) {
                Text(
                    text = description,
                    style = IptvText.caption,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        CircleCheckToggle(
            checked = checked,
            contentDescription = title,
            onCheckedChange = onCheckedChange,
            enabled = enabled
        )
    }
}

/** 设置项：可点击选择。 */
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
            .heightIn(min = 54.dp)
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = IptvText.body16,
                color = MaterialTheme.colorScheme.onSurface
            )
            if (description != null) {
                Text(
                    text = description,
                    style = IptvText.caption,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        if (trailing != null) {
            trailing()
        } else {
            Text(
                text = value,
                style = IptvText.caption,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Icon(
                imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(18.dp)
            )
        }
    }
}

@Composable
fun IptvDivider(modifier: Modifier = Modifier) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(1.dp)
            .background(MaterialTheme.colorScheme.outlineVariant)
    )
}

/** 小标签：8dp 圆角，低对比度底。 */
@Composable
fun InfoPill(
    text: String,
    modifier: Modifier = Modifier,
    highlighted: Boolean = false,
    tint: Color? = null,
    container: Color? = null
) {
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(IptvRadius.badge))
            .background(
                container ?: if (highlighted) MaterialTheme.colorScheme.primaryContainer
                else MaterialTheme.colorScheme.surfaceVariant
            )
            .padding(horizontal = 8.dp, vertical = 4.dp)
    ) {
        Text(
            text = text,
            style = IptvText.badge,
            color = tint ?: if (highlighted) MaterialTheme.colorScheme.onSurface
            else MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1
        )
    }
}

/** 网络源测试：点「测试」发一次请求，正常时显示延迟毫秒数，失败给出原因 */
@Composable
fun NetworkTestRow(
    url: String,
    modifier: Modifier = Modifier,
    enabled: Boolean = true
) {
    val context = androidx.compose.ui.platform.LocalContext.current
    val scope = rememberCoroutineScope()
    var testing by remember { mutableStateOf(false) }
    var result by remember { mutableStateOf<ProbeResult?>(null) }
    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .height(34.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(MaterialTheme.colorScheme.primaryContainer)
                .clickable(enabled = enabled && !testing && url.isNotBlank()) {
                    testing = true
                    result = null
                    scope.launch {
                        result = probeUrlLatency(url)
                        testing = false
                    }
                }
                .padding(horizontal = 14.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = if (testing) context.getString(com.iptv.player.R.string.test_testing)
                else context.getString(com.iptv.player.R.string.test_action),
                style = IptvText.chip,
                color = if (enabled && url.isNotBlank()) MaterialTheme.colorScheme.onSurface
                else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.4f)
            )
        }
        Spacer(modifier = Modifier.width(10.dp))
        result?.let { r ->
            Text(
                text = if (r.ok) context.getString(com.iptv.player.R.string.test_ok, r.millis.toInt())
                else context.getString(
                    com.iptv.player.R.string.test_failed,
                    r.message ?: context.getString(com.iptv.player.R.string.test_action)
                ),
                style = IptvText.caption,
                color = if (r.ok) MaterialTheme.colorScheme.onSurface
                else MaterialTheme.colorScheme.error,
                maxLines = 2
            )
        }
    }
}
