package com.iptv.player.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Icon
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
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch
import com.iptv.player.core.designsystem.theme.AppBackground
import com.iptv.player.core.designsystem.theme.BgGradientEnd
import com.iptv.player.core.designsystem.theme.BgGradientMid
import com.iptv.player.core.designsystem.theme.BgGradientStart
import com.iptv.player.core.designsystem.theme.BrandBlue
import com.iptv.player.core.designsystem.theme.BrandBlueDeep
import com.iptv.player.core.designsystem.theme.BrandBlueSoft
import com.iptv.player.core.designsystem.theme.BrandBlueStart
import com.iptv.player.core.designsystem.theme.CardShadowColor
import com.iptv.player.core.designsystem.theme.DividerLight
import com.iptv.player.core.designsystem.theme.IptvRadius
import com.iptv.player.core.designsystem.theme.IptvSpacing
import com.iptv.player.core.designsystem.theme.IptvText
import com.iptv.player.core.designsystem.theme.SurfaceBlueWhite
import com.iptv.player.core.designsystem.theme.SurfaceWhite
import com.iptv.player.core.designsystem.theme.TextPrimary
import com.iptv.player.core.designsystem.theme.TextSecondary
import com.iptv.player.core.designsystem.theme.TextTertiary

/** 页面背景基色 */
val AppBg = AppBackground

/** 主色渐变（135°：#3D8DFF -> #1E63E6） */
val BrandGradient: Brush
    get() = Brush.linearGradient(
        colors = listOf(BrandBlueStart, BrandBlueDeep),
        start = androidx.compose.ui.geometry.Offset.Zero,
        end = androidx.compose.ui.geometry.Offset(600f, 600f)
    )

/** 页面背景渐变（可直接贴在根容器上）：135° 浅蓝 -> 近白浅蓝 */
fun Modifier.iptvPageGradient(): Modifier = this.background(
    Brush.linearGradient(
        colors = listOf(BgGradientStart, BgGradientMid, BgGradientEnd),
        start = androidx.compose.ui.geometry.Offset.Zero,
        end = androidx.compose.ui.geometry.Offset(900f, 1600f)
    )
)

/** 页面背景渐变（135° 浅蓝 -> 近白浅蓝） */
@Composable
fun IptvPageBackground(modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(
                Brush.linearGradient(
                    colors = listOf(BgGradientStart, BgGradientMid, BgGradientEnd),
                    start = androidx.compose.ui.geometry.Offset.Zero,
                    end = androidx.compose.ui.geometry.Offset(900f, 1600f)
                )
            )
    ) { content() }
}

/**
 * 浅色毛玻璃胶囊底：半透明白 + 白色高光细边 + 柔和弥散阴影（iOS Liquid Glass 观感）。
 * Compose 没有真 backdrop blur，用半透明白近似。
 */
@Composable
fun Modifier.glassPill(shape: Shape = androidx.compose.foundation.shape.CircleShape): Modifier = this
    .shadow(
        elevation = 8.dp,
        shape = shape,
        ambientColor = Color(0x1F2B7CFF),
        spotColor = Color(0x1F2B7CFF)
    )
    .clip(shape)
    .background(SurfaceWhite.copy(alpha = 0.74f))
    .border(
        width = 1.dp,
        brush = Brush.verticalGradient(
            colors = listOf(Color.White.copy(alpha = 0.95f), Color.White.copy(alpha = 0.34f))
        ),
        shape = shape
    )

/**
 * 台标磨砂玻璃底板（Glassmorphism）：半透明白 + 极淡冷色底 + 白色高光细边 + 圆角。
 * 白/彩色/深色台标叠在其上都有独立边界，不会与卡片底色糊在一起。
 */
@Composable
fun Modifier.glassPlate(
    shape: Shape = RoundedCornerShape(IptvRadius.logo)
): Modifier = this
    .clip(shape)
    // 极淡冷色底：白色台标也能看出边界
    .background(
        Brush.verticalGradient(
            listOf(Color(0x1A16233B), Color(0x0D16233B))
        )
    )
    // 磨砂白层
    .background(
        Brush.verticalGradient(
            listOf(Color(0x8CFFFFFF), Color(0x4DFFFFFF))
        )
    )
    .border(
        width = 1.dp,
        brush = Brush.linearGradient(
            listOf(Color(0xD9FFFFFF), Color(0x40FFFFFF))
        ),
        shape = shape
    )

/** 卡片轻阴影：0 4px 14px rgba(43,124,255,.08) */
@Composable
fun Modifier.cardShadow(shape: Shape = RoundedCornerShape(IptvRadius.card)): Modifier =
    this.shadow(
        elevation = 6.dp,
        shape = shape,
        ambientColor = CardShadowColor,
        spotColor = CardShadowColor
    )

/** 底部导航半透明底（无真模糊，用半透明白 + 描边近似） */
@Composable
fun Modifier.glass(shape: Shape, alpha: Float = 0.78f): Modifier = this
    .shadow(
        elevation = 12.dp,
        shape = shape,
        ambientColor = com.iptv.player.core.designsystem.theme.FloatingShadowColor,
        spotColor = com.iptv.player.core.designsystem.theme.FloatingShadowColor
    )
    .clip(shape)
    .background(SurfaceWhite.copy(alpha = alpha))
    .border(
        1.dp,
        Brush.verticalGradient(
            listOf(SurfaceWhite.copy(alpha = 0.95f), SurfaceWhite.copy(alpha = 0.40f))
        ),
        shape
    )

/** 顶部标题区：透明背景，标题直接落在页面渐变上（截图中无白色标题板） */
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
            .padding(start = 18.dp, end = 16.dp, top = 14.dp, bottom = 6.dp),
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
                color = TextPrimary,
                maxLines = 1
            )
            if (subtitle != null) {
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = subtitle,
                    style = IptvText.subtitle,
                    color = TextTertiary,
                    maxLines = 1
                )
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) { actions() }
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

/** 头部图标按钮：38dp 白底圆角 12dp，淡蓝阴影 */
@Composable
fun IptvIconButton(
    icon: ImageVector,
    contentDescription: String?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    tint: Color = TextSecondary
) {
    Box(
        modifier = modifier
            .size(40.dp)
            .glassPill()
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = TextPrimary,
            modifier = Modifier.size(18.dp)
        )
    }
}

/** 统一白色卡片：16dp 圆角 + 淡蓝轻阴影 */
@Composable
fun IptvCard(
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    shape: Shape = RoundedCornerShape(IptvRadius.card),
    container: Color = SurfaceWhite,
    content: @Composable () -> Unit
) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .cardShadow(shape)
            .clip(shape)
            .background(container)
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
    ) {
        content()
    }
}

/** 主按钮：蓝色渐变，17dp 圆角，16sp 白色加粗 */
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
            .shadow(
                elevation = if (enabled) 14.dp else 0.dp,
                shape = RoundedCornerShape(IptvRadius.button),
                ambientColor = com.iptv.player.core.designsystem.theme.FloatingShadowColor,
                spotColor = com.iptv.player.core.designsystem.theme.FloatingShadowColor
            )
            .clip(RoundedCornerShape(IptvRadius.button))
            .background(
                if (enabled) BrandGradient
                else Brush.linearGradient(listOf(Color(0xFFB9C6DE), Color(0xFFB9C6DE)))
            )
            .clickable(enabled = enabled, onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            if (icon != null) {
                Icon(imageVector = icon, contentDescription = null, tint = Color.White, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(8.dp))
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
            .height(46.dp)
            .clip(RoundedCornerShape(IptvRadius.button))
            .background(BrandBlueSoft)
            .clickable(enabled = enabled, onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Text(text = text, style = IptvText.chip, color = BrandBlue)
    }
}

/** 分组标题：16sp 加粗，右侧 13sp 主色文字操作 */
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
            color = TextPrimary,
            modifier = Modifier.weight(1f)
        )
        if (actionLabel != null && onAction != null) {
            Text(
                text = actionLabel,
                style = IptvText.chip,
                color = BrandBlue,
                modifier = Modifier
                    .clip(RoundedCornerShape(IptvRadius.chip))
                    .clickable(onClick = onAction)
                    .padding(horizontal = 6.dp, vertical = 4.dp)
            )
        }
    }
}

/** 搜索框：白色圆角 15dp，细边框 */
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
        placeholder = { Text(text = placeholder, style = IptvText.body15, color = TextTertiary) },
        leadingIcon = {
            Icon(imageVector = Icons.Filled.Search, contentDescription = null, tint = TextTertiary)
        },
        singleLine = true,
        shape = RoundedCornerShape(IptvRadius.cardTight),
        keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(
            imeAction = androidx.compose.ui.text.input.ImeAction.Search
        ),
        colors = OutlinedTextFieldDefaults.colors(
            focusedContainerColor = SurfaceWhite,
            unfocusedContainerColor = SurfaceWhite,
            focusedBorderColor = BrandBlue,
            unfocusedBorderColor = DividerLight
        )
    )
}

/** 空状态：84dp 浅蓝圆角图标 + 20sp 标题 + 14sp 灰说明 */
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
                .size(84.dp)
                .clip(RoundedCornerShape(26.dp))
                .background(BrandBlueSoft),
            contentAlignment = Alignment.Center
        ) {
            Icon(imageVector = icon, contentDescription = null, tint = BrandBlue, modifier = Modifier.size(44.dp))
        }
        Spacer(modifier = Modifier.height(20.dp))
        Text(text = title, style = IptvText.emptyTitle, color = TextPrimary, textAlign = TextAlign.Center)
        Spacer(modifier = Modifier.height(12.dp))
        Text(
            text = description,
            style = IptvText.emptyDesc,
            color = TextTertiary,
            textAlign = TextAlign.Center,
            modifier = Modifier.widthIn(max = 280.dp)
        )
        if (actionLabel != null && onAction != null) {
            Spacer(modifier = Modifier.height(24.dp))
            PrimaryButton(
                text = actionLabel,
                onClick = onAction,
                modifier = Modifier.width(200.dp),
                icon = Icons.Filled.Add,
                height = 46.dp
            )
        }
    }
}

/** 设置项：开关（紧凑行高 52dp） */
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
            .heightIn(min = 52.dp)
            .padding(horizontal = 14.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(text = title, style = IptvText.body16, color = TextPrimary)
            if (description != null) {
                Text(text = description, style = IptvText.caption, color = TextTertiary)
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

/** 设置项：可点击选择 */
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
            .heightIn(min = 52.dp)
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(text = title, style = IptvText.body16, color = TextPrimary)
            if (description != null) {
                Text(text = description, style = IptvText.caption, color = TextTertiary)
            }
        }
        if (trailing != null) {
            trailing()
        } else {
            Text(text = value, style = IptvText.caption, color = TextTertiary)
            Icon(
                imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                contentDescription = null,
                tint = TextTertiary,
                modifier = Modifier.size(18.dp)
            )
        }
    }
}

/** 分割线：极浅，靠留白区分层级 */
@Composable
fun IptvDivider(modifier: Modifier = Modifier) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(1.dp)
            .background(DividerLight)
    )
}

/** 小标签：11sp，圆角 9dp */
@Composable
fun InfoPill(
    text: String,
    modifier: Modifier = Modifier,
    highlighted: Boolean = false,
    tint: Color = if (highlighted) BrandBlue else TextSecondary,
    container: Color = if (highlighted) BrandBlueSoft else SurfaceBlueWhite
) {
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(IptvRadius.badge))
            .background(container)
            .padding(horizontal = 9.dp, vertical = 3.dp)
    ) {
        Text(text = text, style = IptvText.badge, color = tint, maxLines = 1)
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
                .clip(RoundedCornerShape(IptvRadius.chip))
                .background(BrandBlueSoft)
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
                color = if (enabled && url.isNotBlank()) BrandBlue else BrandBlue.copy(alpha = 0.4f)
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
                color = if (r.ok) BrandBlue else com.iptv.player.core.designsystem.theme.ErrorRed,
                maxLines = 2
            )
        }
    }
}
