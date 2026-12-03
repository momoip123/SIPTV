package com.iptv.player.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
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

/** 页面底色：极浅的蓝紫洗色，给毛玻璃卡片提供可透出的层次。 */
@Composable
fun Modifier.iptvPageGradient(): Modifier {
    val scheme = MaterialTheme.colorScheme
    val dark = scheme.background.luminance() < 0.5f
    val top = if (dark) lerp(scheme.background, scheme.primary, 0.10f) else Color(0xFFECEEF1)
    val middle = if (dark) scheme.background else scheme.background
    val bottom = if (dark) lerp(scheme.background, scheme.secondary, 0.07f) else Color(0xFFDADDE2)
    val primaryGlow = if (dark) 0.11f else 0.035f
    val tertiaryGlow = if (dark) 0.07f else 0.025f
    return this.drawBehind {
        drawRect(Brush.verticalGradient(listOf(top, middle, bottom)))
        drawCircle(
            brush = Brush.radialGradient(
                listOf(scheme.primary.copy(alpha = primaryGlow), Color.Transparent),
                center = Offset(size.width * 0.92f, size.height * 0.02f),
                radius = size.width * 0.62f
            ),
            radius = size.width * 0.62f,
            center = Offset(size.width * 0.92f, size.height * 0.02f)
        )
        drawCircle(
            brush = Brush.radialGradient(
                listOf(scheme.tertiary.copy(alpha = tertiaryGlow), Color.Transparent),
                center = Offset(size.width * 0.02f, size.height * 0.92f),
                radius = size.width * 0.55f
            ),
            radius = size.width * 0.55f,
            center = Offset(size.width * 0.02f, size.height * 0.92f)
        )
    }
}

/** 页面背景：洗色渐变 + 两团柔和光斑，毛玻璃卡片压在上面时会有真实透光感。 */
@Composable
fun IptvPageBackground(modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    val scheme = MaterialTheme.colorScheme
    val dark = scheme.background.luminance() < 0.5f
    val top = if (dark) lerp(scheme.background, scheme.primary, 0.12f) else Color(0xFFECEEF1)
    val bottom = if (dark) lerp(scheme.background, scheme.secondary, 0.08f) else Color(0xFFDADDE2)
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(listOf(top, scheme.background, bottom)))
    ) {
        Box(
            modifier = Modifier
                .align(Alignment.TopEnd)
                .offset(x = 120.dp, y = (-90).dp)
                .size(340.dp)
                .background(
                    Brush.radialGradient(
                        listOf(
                            scheme.primary.copy(alpha = if (dark) 0.13f else 0.04f),
                            Color.Transparent
                        )
                    ),
                    CircleShape
                )
        )
        Box(
            modifier = Modifier
                .align(Alignment.BottomStart)
                .offset(x = (-100).dp, y = 110.dp)
                .size(300.dp)
                .background(
                    Brush.radialGradient(
                        listOf(
                            scheme.tertiary.copy(alpha = if (dark) 0.09f else 0.03f),
                            Color.Transparent
                        )
                    ),
                    CircleShape
                )
        )
        content()
    }
}

/** 卡片 / 输入框的玻璃底色：浅色模式偏白半透明，深色模式偏深半透明。 */
@Composable
fun glassSurfaceColor(): Color {
    val dark = MaterialTheme.colorScheme.background.luminance() < 0.5f
    return if (dark) Color.White.copy(alpha = 0.075f)
    else Color.White.copy(alpha = 0.52f)
}

/** 毛玻璃卡片底：浅色底为乳白上下渐变，深色底为低亮白玻璃。 */
@Composable
fun glassCardBrush(): Brush {
    val dark = MaterialTheme.colorScheme.background.luminance() < 0.5f
    return if (dark) {
        Brush.verticalGradient(
            listOf(Color.White.copy(alpha = 0.09f), Color.White.copy(alpha = 0.045f))
        )
    } else {
        Brush.verticalGradient(
            listOf(Color.White.copy(alpha = 0.68f), Color.White.copy(alpha = 0.40f))
        )
    }
}

/** 玻璃高光边：浅色模式接近白边，深色模式只用极细白线勾边。 */
@Composable
fun glassBorderColor(): Color {
    val dark = MaterialTheme.colorScheme.background.luminance() < 0.5f
    return if (dark) Color.White.copy(alpha = 0.22f)
    else Color.White.copy(alpha = 0.94f)
}

/** 轻量图标底 / 小控件底：surfaceVariant + 细边，替代毛玻璃。 */
@Composable
fun Modifier.glassPill(shape: Shape = RoundedCornerShape(IptvRadius.tile)): Modifier = this
    .clip(shape)
    .background(glassSurfaceColor())
    .border(1.dp, glassBorderColor(), shape)

/** 台标底板：深色中性底 + 细亮边，保证白色/浅色台标在浅灰玻璃卡上依然清楚。 */
@Composable
fun Modifier.glassPlate(shape: Shape = RoundedCornerShape(IptvRadius.logo)): Modifier = this
    .clip(shape)
    .background(
        Brush.verticalGradient(listOf(Color(0xFF262E3B), Color(0xFF3C4658)))
    )
    .border(1.dp, Color.White.copy(alpha = 0.16f), shape)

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
    content: @Composable () -> Unit
) {
    val dark = MaterialTheme.colorScheme.background.luminance() < 0.5f
    val fillModifier = when {
        container != null -> Modifier.background(container)
        dark -> Modifier.background(glassSurfaceColor())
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
            .border(1.dp, glassBorderColor(), shape)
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
        Text(text = text, style = IptvText.chip, color = MaterialTheme.colorScheme.primary)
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
                color = MaterialTheme.colorScheme.primary,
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
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            enabled = enabled,
            colors = SwitchDefaults.colors(
                checkedThumbColor = MaterialTheme.colorScheme.onPrimary,
                checkedTrackColor = MaterialTheme.colorScheme.primary
            )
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
            color = tint ?: if (highlighted) MaterialTheme.colorScheme.primary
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
                color = if (enabled && url.isNotBlank()) MaterialTheme.colorScheme.primary
                else MaterialTheme.colorScheme.primary.copy(alpha = 0.4f)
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
                color = if (r.ok) MaterialTheme.colorScheme.primary
                else MaterialTheme.colorScheme.error,
                maxLines = 2
            )
        }
    }
}
