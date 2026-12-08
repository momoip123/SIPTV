package com.iptv.player.ui.components

import androidx.compose.foundation.Canvas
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
import androidx.compose.foundation.layout.imePadding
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
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.DialogWindowProvider
import android.content.Context
import android.os.Build
import android.view.View
import android.view.WindowManager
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
 * 页面底色：深色弥散渐变。取参考图的深灰紫、雾粉、铜棕、冷灰四组色，
 * 用大面积 radial 柔光互相叠加，形成没有明显方向、边界模糊的弥散色雾。
 */
fun Modifier.iptvPageGradient(): Modifier = drawBehind {
    drawRect(
        brush = Brush.verticalGradient(
            colors = listOf(
                Color(0xFF2A2930),
                Color(0xFF3B373E),
                Color(0xFF2B282E)
            ),
            startY = 0f,
            endY = size.height
        )
    )
    val maxSide = maxOf(size.width, size.height)
    // 左上：深灰蓝
    drawRect(
        brush = Brush.radialGradient(
            colors = listOf(Color(0xD93E4150), Color(0x66383A47), Color(0x00383A47)),
            center = Offset(size.width * 0.06f, size.height * 0.06f),
            radius = maxSide * 0.72f
        )
    )
    // 上中偏右：雾粉紫
    drawRect(
        brush = Brush.radialGradient(
            colors = listOf(Color(0x8C8A7482), Color(0x3D7C6775), Color(0x007C6775)),
            center = Offset(size.width * 0.62f, size.height * 0.10f),
            radius = maxSide * 0.48f
        )
    )
    // 右侧：铜棕
    drawRect(
        brush = Brush.radialGradient(
            colors = listOf(Color(0xD98F5333), Color(0x667A452B), Color(0x007A452B)),
            center = Offset(size.width * 1.02f, size.height * 0.40f),
            radius = maxSide * 0.55f
        )
    )
    // 左下：冷灰
    drawRect(
        brush = Brush.radialGradient(
            colors = listOf(Color(0x998F8A8E), Color(0x407A7579), Color(0x007A7579)),
            center = Offset(size.width * 0.06f, size.height * 0.94f),
            radius = maxSide * 0.55f
        )
    )
    // 下方中间：暗玫瑰灰
    drawRect(
        brush = Brush.radialGradient(
            colors = listOf(Color(0x99805F5D), Color(0x3D6A5050), Color(0x006A5050)),
            center = Offset(size.width * 0.52f, size.height * 0.98f),
            radius = maxSide * 0.50f
        )
    )
    // 右下：暖铜
    drawRect(
        brush = Brush.radialGradient(
            colors = listOf(Color(0x997E5540), Color(0x3D684535), Color(0x00684535)),
            center = Offset(size.width * 0.96f, size.height * 0.96f),
            radius = maxSide * 0.46f
        )
    )
}

/** 页面背景：统一深色弥散铺底，所有主页面共用。 */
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

/** 卡片 / 输入框的毛玻璃底色：深色模式用不透明度更高的冷灰，避免页面文字透出。 */
@Composable
fun glassSurfaceColor(): Color {
    val dark = MaterialTheme.colorScheme.background.luminance() < 0.5f
    // 与频道卡片同款白膜玻璃，不再用近黑实色
    return if (dark) Color(0x1FFFFFFF)
    else Color(0xFFF7FAFF).copy(alpha = 0.82f)
}

/** 毛玻璃卡片底：浅色底为乳白上下渐变，深色底为低亮白玻璃。 */
@Composable
fun glassCardBrush(): Brush {
    val dark = MaterialTheme.colorScheme.background.luminance() < 0.5f
    return if (dark) {
        Brush.verticalGradient(
            listOf(Color(0x1FFFFFFF), Color(0x0FFFFFFF))
        )
    } else {
        Brush.verticalGradient(
            listOf(Color(0xF2FFFFFF), Color(0xE6EEF7FF))
        )
    }
}

/** 玻璃高光边：浅色模式接近白边，深色模式只用极细白线勾边。 */
@Composable
fun glassBorderColor(): Color {
    val dark = MaterialTheme.colorScheme.background.luminance() < 0.5f
    return if (dark) Color(0x33FFFFFF)
    else Color(0xFFC9DAEE)
}

/**
 * 深色弥散渐变：用于频道卡、节目单卡、功能选项卡。
 * 先铺近黑底，再叠多团大半径低透明深蓝/靛蓝/炭紫柔光，形成没有明显方向的弥散色雾。
 */
fun Modifier.diffuseDarkBackground(): Modifier = drawBehind {
    drawRect(
        brush = Brush.verticalGradient(
            colors = listOf(Color(0xFF141B26), Color(0xFF0B1017), Color(0xFF070A0F)),
            startY = 0f,
            endY = size.height
        )
    )
    val maxSide = maxOf(size.width, size.height)
    drawRect(
        brush = Brush.radialGradient(
            colors = listOf(Color(0xB33E5678), Color(0x55394C6A), Color(0x00303545)),
            center = Offset(size.width * 0.10f, size.height * 0.02f),
            radius = maxSide * 0.85f
        )
    )
    drawRect(
        brush = Brush.radialGradient(
            colors = listOf(Color(0x992E3A64), Color(0x442B3358), Color(0x00202540)),
            center = Offset(size.width * 0.88f, size.height * 0.18f),
            radius = maxSide * 0.75f
        )
    )
    drawRect(
        brush = Brush.radialGradient(
            colors = listOf(Color(0x77362F47), Color(0x332D273B), Color(0x001F1B28)),
            center = Offset(size.width * 0.45f, size.height * 1.02f),
            radius = maxSide * 0.80f
        )
    )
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

/**
 * 系统级窗口背景模糊是否真的可用。
 *
 * 除了 Android 12 的版本门槛，低内存机型/部分电视盒子会被系统关掉窗口模糊
 *（WindowManager.isCrossWindowBlurEnabled()=false），只判断版本号会出现
 *「面板按模糊设计成半透明，结果模糊没生效，字全透上来」的问题。
 */
@Composable
internal fun rememberWindowBlurAvailable(): Boolean {
    val context = LocalContext.current
    return remember(context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) {
            false
        } else {
            runCatching {
                val manager = context.getSystemService(Context.WINDOW_SERVICE) as WindowManager
                // 系统设置里关掉模糊、或低端机型禁用时这里会是 false
                manager.isCrossWindowBlurEnabled
            }.getOrDefault(false)
        }
    }
}

/** Android 12+ 且设备支持窗口模糊时给弹窗加背景模糊；其余情况靠厚磨砂面板压住背景。 */
@Composable
internal fun DialogWindowBlur(radiusDp: Int = 36) {
    val view = LocalView.current
    val blurAvailable = rememberWindowBlurAvailable()
    LaunchedEffect(view, blurAvailable) {
        var current: View? = view
        while (current != null) {
            if (current is DialogWindowProvider) {
                runCatching {
                    current.window?.let { window ->
                        if (blurAvailable) {
                            val radiusPx = (radiusDp * view.resources.displayMetrics.density).toInt()
                            window.setBackgroundBlurRadius(radiusPx)
                            // 玻璃面板需要透出底层，压暗比默认 0.5 稍轻
                            window.setDimAmount(0.22f)
                        } else {
                            // 没有模糊就必须压暗背景，否则面板后面的正文会透上来
                            window.setBackgroundBlurRadius(0)
                            window.setDimAmount(0.52f)
                        }
                    }
                }
                break
            }
            current = current.parent as? View
        }
    }
}

/**
 * 弹窗面板：半透明深色玻璃 + Android 12+ 背景模糊。
 * 面板用渐变和液面高光制造厚度，低版本没有系统模糊时也不会变成纯实心色块。
 */
@Composable
fun GlassAlertDialog(
    onDismissRequest: () -> Unit,
    confirmButton: @Composable () -> Unit,
    modifier: Modifier = Modifier,
    dismissButton: (@Composable () -> Unit)? = null,
    icon: (@Composable () -> Unit)? = null,
    title: (@Composable () -> Unit)? = null,
    text: (@Composable () -> Unit)? = null,
    darkPanel: Boolean = false,
    properties: DialogProperties = DialogProperties()
) {
    val shape = RoundedCornerShape(24.dp)
    val dialogProperties = properties
    // 有系统级背景模糊时用薄玻璃；没有模糊（老系统或低内存机型禁用了窗口模糊）
    // 必须换成不透明度高的厚磨砂，否则面板后面的正文会直接透上来和弹窗文字重叠
    @Suppress("UNUSED_VARIABLE")
    val canBlur = rememberWindowBlurAvailable()
    val glassColors = when {
        // 表单弹窗：深色玻璃（半透 + 系统模糊），既有玻璃质感又压住背景保证输入可读
        darkPanel && canBlur -> listOf(Color(0xC81B1B22), Color(0xC0191920), Color(0xB816161C))
        darkPanel -> listOf(Color(0xF2141419), Color(0xEE121216), Color(0xEA101014))
        canBlur -> listOf(Color(0x1FFFFFFF), Color(0x12FFFFFF), Color(0x0CFFFFFF))
        else -> listOf(Color(0xF01B1D24), Color(0xEC191B21), Color(0xE8171920))
    }
    AlertDialog(
        onDismissRequest = onDismissRequest,
        // decorFitsSystemWindows=false 才能拿到输入法 inset；否则键盘会直接盖住表单
        properties = DialogProperties(
            dismissOnBackPress = dialogProperties.dismissOnBackPress,
            dismissOnClickOutside = dialogProperties.dismissOnClickOutside,
            securePolicy = dialogProperties.securePolicy,
            usePlatformDefaultWidth = dialogProperties.usePlatformDefaultWidth,
            decorFitsSystemWindows = false
        ),
        confirmButton = {
            // 必须在 Dialog 内容槽里执行，才能拿到弹窗自己的 Window
            DialogWindowBlur(radiusDp = 64)
            confirmButton()
        },
        modifier = modifier
            .imePadding()
            .shadow(
                elevation = 28.dp,
                shape = shape,
                clip = false,
                ambientColor = Color.Black.copy(alpha = 0.55f),
                spotColor = Color.Black.copy(alpha = 0.55f)
            )
            // 与频道卡片完全一致的玻璃：极低白膜 + 细白边，靠背景模糊保证可读
            .background(
                brush = Brush.verticalGradient(glassColors),
                shape = shape
            )
            .border(
                width = 1.dp,
                color = if (darkPanel) Color(0x40FFFFFF) else Color(0x33FFFFFF),
                shape = shape
            ),
        dismissButton = dismissButton,
        icon = icon,
        title = title,
        text = text,
        shape = shape,
        containerColor = Color.Transparent,
        tonalElevation = 0.dp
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
        // imePadding：键盘弹出时把滚动区整体上推，否则底部输入框会被输入法挡住
        Box(modifier = Modifier.fillMaxWidth().weight(1f).imePadding()) {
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
                                listOf(Color.White.copy(alpha = 0.10f), Color.Transparent)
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
            .background(Color(0x24FFFFFF))
            .border(1.dp, Color(0x33FFFFFF), RoundedCornerShape(16.dp))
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

/** 圆圈对勾开关：颜色跟随主题，深色面板上是白圆深勾，白玻璃面板上是深圆白勾。 */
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
                if (checked) MaterialTheme.colorScheme.onSurface.copy(alpha = 0.92f)
                else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.05f)
            )
            .border(
                width = 1.dp,
                color = if (checked) MaterialTheme.colorScheme.onSurface.copy(alpha = 0.92f)
                else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.22f),
                shape = CircleShape
            )
            .clickable(enabled = enabled) { onCheckedChange(!checked) },
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = Icons.Filled.Check,
            contentDescription = contentDescription,
            tint = if (checked) MaterialTheme.colorScheme.surface
            else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.50f),
            modifier = Modifier.size(size * 0.48f)
        )
    }
}

/** 频道源 / 节目单里的绿色确认圆：启用为绿色实心 + 白勾，未启用为灰圈斜杠。 */
val IptvActiveGreen = Color(0xFF34C759)

@Composable
fun GreenCheckToggle(
    active: Boolean,
    modifier: Modifier = Modifier,
    size: Dp = 22.dp,
    contentDescription: String? = null,
    onClick: (() -> Unit)? = null
) {
    Box(
        modifier = modifier
            .size(size)
            .clip(CircleShape)
            .background(if (active) IptvActiveGreen else Color.White.copy(alpha = 0.04f))
            .border(
                width = 1.dp,
                color = if (active) IptvActiveGreen else Color.White.copy(alpha = 0.30f),
                shape = CircleShape
            )
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
            .then(
                if (contentDescription != null) {
                    Modifier.semantics { this.contentDescription = contentDescription }
                } else Modifier
            ),
        contentAlignment = Alignment.Center
    ) {
        if (active) {
            Icon(
                imageVector = Icons.Filled.Check,
                contentDescription = null,
                tint = Color.White,
                modifier = Modifier.size(size * 0.55f)
            )
        } else {
            Canvas(modifier = Modifier.size(size)) {
                drawLine(
                    color = Color.White.copy(alpha = 0.42f),
                    start = Offset(this.size.width * 0.30f, this.size.height * 0.70f),
                    end = Offset(this.size.width * 0.70f, this.size.height * 0.30f),
                    strokeWidth = 1.6.dp.toPx(),
                    cap = StrokeCap.Round
                )
            }
        }
    }
}

/**
 * 与频道卡片完全同规格的设置项卡：52dp 高、白膜 0.045、白边 0.10、14dp 内边距。
 * 我的页菜单与各设置子页面统一用它，视觉尺度才和频道列表一致。
 */
@Composable
fun IptvSelectCard(
    title: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    detail: String? = null,
    selected: Boolean = false,
    arrow: Boolean = false
) {
    val shape = RoundedCornerShape(IptvRadius.card)
    Row(
        modifier = modifier
            .fillMaxWidth()
            .height(52.dp)
            .clip(shape)
            .background(Color.White.copy(alpha = if (selected) 0.10f else 0.045f))
            .border(1.dp, Color.White.copy(alpha = if (selected) 0.22f else 0.10f), shape)
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            AutoFitText(
                text = title,
                style = IptvText.cardTitle.copy(fontSize = 15.sp, fontWeight = FontWeight.SemiBold),
                color = Color.White,
                maxLines = 1
            )
            if (detail != null) {
                Spacer(modifier = Modifier.height(2.dp))
                AutoFitText(
                    text = detail,
                    style = IptvText.caption.copy(fontSize = 12.sp),
                    color = Color(0xFFB6C2D2),
                    maxLines = 1,
                    minFontSize = 10.sp
                )
            }
        }
        when {
            selected -> {
                Spacer(modifier = Modifier.width(8.dp))
                GreenCheckToggle(active = true)
            }
            arrow -> {
                Spacer(modifier = Modifier.width(8.dp))
                Box(
                    modifier = Modifier
                        .size(30.dp)
                        .clip(CircleShape)
                        .background(Color.White.copy(alpha = 0.10f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }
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
        GreenCheckToggle(
            active = checked,
            size = 26.dp,
            contentDescription = title,
            onClick = if (enabled) ({ onCheckedChange(!checked) }) else null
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
