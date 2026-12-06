package com.iptv.player.feature.config

import android.content.Context
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.zIndex
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Divider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import kotlin.math.roundToInt
import kotlinx.coroutines.launch
import com.iptv.player.R
import com.iptv.player.ui.components.PillDialogButton
import com.iptv.player.ui.components.GlassAlertDialog
import com.iptv.player.ui.components.PillDialogButtonRow
import com.iptv.player.ui.components.PillOptionButton
import com.iptv.player.ui.components.PillTone
import com.iptv.player.core.designsystem.theme.IptvRadius
import com.iptv.player.core.designsystem.theme.BrandBlue
import com.iptv.player.core.designsystem.theme.BrandBlueDeep
import com.iptv.player.core.designsystem.theme.BrandBlueSoft
import com.iptv.player.core.designsystem.theme.BrandBlueStart
import com.iptv.player.core.designsystem.theme.ErrorRed
import com.iptv.player.core.designsystem.theme.IptvSpacing
import com.iptv.player.core.designsystem.theme.TransparentCardFill
import com.iptv.player.core.designsystem.theme.TransparentCardBorder
import com.iptv.player.core.designsystem.theme.IptvText
import com.iptv.player.core.media.DecoderCapabilities
import com.iptv.player.di.AppViewModels
import com.iptv.player.domain.model.AspectRatioMode
import com.iptv.player.domain.model.DecoderMode
import com.iptv.player.domain.model.EpgSource
import com.iptv.player.domain.model.LiveSource
import com.iptv.player.domain.model.SourceType
import com.iptv.player.ui.components.AddSourceTypeDialog
import com.iptv.player.ui.components.AutoFitText
import com.iptv.player.ui.components.IptvCard
import com.iptv.player.ui.components.cardShadow
import com.iptv.player.ui.components.IptvDivider
import com.iptv.player.ui.components.IptvFixedTopBarPage
import com.iptv.player.ui.components.glassBorderColor
import com.iptv.player.ui.components.glassCardBrush
import com.iptv.player.ui.components.glassSurfaceColor
import com.iptv.player.ui.components.PrimaryButton
import com.iptv.player.ui.components.NetworkTestRow
import com.iptv.player.ui.components.iptvPageGradient
import com.iptv.player.ui.components.SettingSwitchRow
import com.iptv.player.ui.components.SettingValueRow
import com.iptv.player.ui.components.TimeFormat

/** 配置页的两个板块：频道源 / 节目单 */
private enum class ConfigSection { SOURCES, EPG }

private data class PickerOption(val value: String, val label: String)

private data class PickerRequest(
    val title: String,
    val options: List<PickerOption>,
    val current: String,
    val onPick: (String) -> Unit
)

private data class SliderRequest(
    val title: String,
    val value: Int,
    val min: Int,
    val max: Int,
    val step: Int,
    val unit: String,
    val onConfirm: (Int) -> Unit
)

@Composable
fun ConfigScreen(
    onNavigateAddSource: () -> Unit,
    /** 添加类型弹窗里选「网页频道」后跳到填写页 */
    onNavigateAddWeb: () -> Unit = {},
    /** 添加类型弹窗里选「自动更新 M3U」后跳到填写页 */
    onNavigateAddAuto: () -> Unit = {},
    onNavigateAddRadio: () -> Unit = {},
    /** 频道页加号选「添加 EPG 源」时递增，用于直接切到节目单板块并打开添加框 */
    epgAddSignal: Int = 0,

    viewModel: ConfigViewModel = viewModel(factory = AppViewModels.config)
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()

    // 只要配置页在前台，就每 30 秒自动刷新一次延迟；离开页面协程随之取消
    LaunchedEffect(Unit) {
        while (true) {
            runCatching { viewModel.measureAll() }
            kotlinx.coroutines.delay(30_000L)
        }
    }

    var editTarget by remember { mutableStateOf<LiveSource?>(null) }
    var deleteSourceTarget by remember { mutableStateOf<LiveSource?>(null) }
    var showAddEpg by remember { mutableStateOf(false) }
    var editEpgTarget by remember { mutableStateOf<EpgSource?>(null) }
    var deleteEpgTarget by remember { mutableStateOf<EpgSource?>(null) }
    var picker by remember { mutableStateOf<PickerRequest?>(null) }
    var slider by remember { mutableStateOf<SliderRequest?>(null) }
    var section by remember { mutableStateOf(ConfigSection.SOURCES) }
    var showAddMenu by remember { mutableStateOf(false) }

    LaunchedEffect(epgAddSignal) {
        if (epgAddSignal > 0) {
            section = ConfigSection.EPG
            showAddEpg = true
        }
    }

    LaunchedEffect(viewModel) {
        viewModel.events.collect { event ->
            val message = when (event) {
                ConfigEvent.SourceRefreshNeedUrl -> context.getString(R.string.config_source_refresh_need_url)
                is ConfigEvent.SourceRefreshed -> context.getString(
                    R.string.config_source_refreshed, event.channels
                )
                is ConfigEvent.SourceRefreshFailed -> context.getString(
                    R.string.config_source_refresh_failed, event.reason
                )
                is ConfigEvent.EpgUpdated -> context.getString(
                    R.string.config_epg_updated_toast, event.channels, event.programs
                )
                is ConfigEvent.EpgFailed -> context.getString(
                    R.string.config_source_refresh_failed, event.reason
                )
                ConfigEvent.Duplicate -> context.getString(R.string.add_error_duplicate)
                is ConfigEvent.Failure -> context.getString(
                    R.string.config_source_refresh_failed, event.reason
                )
                is ConfigEvent.SourceDeleted -> context.getString(R.string.config_delete_source_title)
                is ConfigEvent.SourceUpdated -> context.getString(
                    R.string.config_source_saved, event.name, event.channels
                )
            }
            scope.launch { snackbarHostState.showSnackbar(message) }
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .iptvPageGradient()
    ) {
        IptvFixedTopBarPage(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .fillMaxHeight()
                .widthIn(max = 800.dp),
            title = stringResource(R.string.config_title),
            subtitle = stringResource(R.string.config_subtitle),
            pinnedContent = {
                ConfigSectionRow(
                    selected = section,
                    onSelect = { section = it },
                    modifier = Modifier.padding(horizontal = IptvSpacing.screenHorizontal)
                )
                Spacer(modifier = Modifier.height(IptvSpacing.lg))
            }
        ) {
            when (section) {
                ConfigSection.SOURCES -> SourceSection(
                    sources = state.sources,
                    busySourceId = state.busySourceId,
                    latency = state.channelLatency,
                    onAdd = { showAddMenu = true },
                    onRefresh = viewModel::refreshSource,
                    onSetDefault = viewModel::setDefaultSource,
                    onEdit = { editTarget = it },
                    onDelete = { deleteSourceTarget = it },
                    onMove = viewModel::moveSource
                )

                ConfigSection.EPG -> EpgSection(
                    sources = state.epgSources,
                    busyEpgId = state.busyEpgId,
                    progress = state.epgProgress,
                    latency = state.epgLatency,
                    onAdd = { showAddMenu = true },
                    onRefresh = viewModel::refreshEpg,
                    onSetDefault = viewModel::setDefaultEpg,
                    onDelete = { deleteEpgTarget = it },
                    onEdit = { editEpgTarget = it },
                    onMove = viewModel::moveEpg
                )
            }

            Spacer(modifier = Modifier.height(IptvSpacing.contentBottomInset))
        }

        // 底部悬浮导航栏高 66dp + 上下 10dp 内边距，通知必须抬到它上面，不能被挡住
        SnackbarHost(
            hostState = snackbarHostState,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(start = IptvSpacing.lg, end = IptvSpacing.lg, bottom = 102.dp)
        )
    }

    // ===== 源编辑 / 删除对话框 =====
    editTarget?.let { source ->
        var name by remember(source.id) { mutableStateOf(source.name) }
        var url by remember(source.id) { mutableStateOf(source.url.orEmpty()) }
        var content by remember(source.id) { mutableStateOf("") }
        var fileContent by remember(source.id) { mutableStateOf<String?>(null) }
        var fileName by remember(source.id) { mutableStateOf(source.fileName) }
        val isUrl = source.type == SourceType.URL
        val isText = source.type == SourceType.TEXT
        val isFile = source.type == SourceType.LOCAL_FILE

        // 文本源：打开时回显已保存的原始内容
        if (isText) {
            LaunchedEffect(source.id) {
                viewModel.loadSourceContent(source) { raw ->
                    if (content.isBlank()) content = raw.orEmpty()
                }
            }
        }

        AlertDialog(
            onDismissRequest = { editTarget = null },
            title = { Text(stringResource(R.string.config_edit_title)) },
            text = {
                Column {
                    SourceField(
                        title = stringResource(R.string.config_edit_name),
                        value = name,
                        onValueChange = { name = it },
                        placeholder = stringResource(R.string.add_source_name_hint)
                    )
                    if (isUrl) {
                        Spacer(modifier = Modifier.height(IptvSpacing.md))
                        SourceField(
                            title = stringResource(R.string.config_edit_url),
                            value = url,
                            onValueChange = { url = it },
                            placeholder = stringResource(R.string.add_url_input_hint)
                        )
                    }
                    if (isText) {
                        Spacer(modifier = Modifier.height(IptvSpacing.md))
                        SourceField(
                            title = stringResource(R.string.config_edit_content),
                            value = content,
                            onValueChange = { content = it },
                            placeholder = stringResource(R.string.config_edit_content_hint),
                            singleLine = false,
                            height = 150.dp
                        )
                    }
                    if (isFile) {
                        Spacer(modifier = Modifier.height(IptvSpacing.md))
                        ReplaceFilePicker(
                            fileName = fileName,
                            onPicked = { name, raw ->
                                fileName = name
                                fileContent = raw
                            }
                        )
                        Spacer(modifier = Modifier.height(IptvSpacing.sm))
                        Text(
                            text = stringResource(R.string.config_edit_file_tip),
                            style = IptvText.caption,
                            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.72f)
                        )
                    }
                }
            },
            confirmButton = {
                PillDialogButtonRow(
                    secondaryText = stringResource(R.string.action_cancel),
                    onSecondary = { editTarget = null },
                    primaryText = stringResource(R.string.action_save),
                    onPrimary = {
                        viewModel.updateSource(
                            source = source,
                            name = name,
                            url = if (isUrl) url else null,
                            content = when {
                                isText -> content.ifBlank { null }
                                isFile -> fileContent
                                else -> null
                            },
                            fileName = if (isFile) fileName else null
                        )
                        editTarget = null
                    }
                )
            }
        )
    }

    deleteSourceTarget?.let { source ->
        GlassAlertDialog(
            onDismissRequest = { deleteSourceTarget = null },
            title = { Text(stringResource(R.string.config_delete_source_title)) },
            text = { Text(stringResource(R.string.config_delete_source_desc, source.name)) },
            confirmButton = {
                PillDialogButtonRow(
                    secondaryText = stringResource(R.string.action_cancel),
                    onSecondary = { deleteSourceTarget = null },
                    primaryText = stringResource(R.string.action_delete),
                    onPrimary = {
                        viewModel.deleteSource(source)
                        deleteSourceTarget = null
                    },
                    primaryTone = PillTone.DANGER
                )
            }
        )
    }

    // ===== 添加类型选择（节目源 / EPG 源）=====
    if (showAddMenu) {
        AddSourceTypeDialog(
            onDismiss = { showAddMenu = false },
            onAddSource = {
                showAddMenu = false
                onNavigateAddSource()
            },
            onAddEpg = {
                showAddMenu = false
                showAddEpg = true
            },
            onAddWeb = {
                showAddMenu = false
                onNavigateAddWeb()
            },
            onAddAuto = {
                showAddMenu = false
                onNavigateAddAuto()
            },
            onAddRadio = {
                showAddMenu = false
                onNavigateAddRadio()
            }
        )
    }

    // ===== EPG 对话框 =====
    if (showAddEpg) {
        EpgEditDialog(
            title = stringResource(R.string.config_epg_add),
            initialName = "",
            initialUrl = "",
            onDismiss = { showAddEpg = false },
            onConfirm = { name, url ->
                viewModel.addEpgSource(name, url)
                showAddEpg = false
            }
        )
    }

    editEpgTarget?.let { source ->
        EpgEditDialog(
            title = stringResource(R.string.config_epg_edit),
            initialName = source.name,
            initialUrl = source.url,
            onDismiss = { editEpgTarget = null },
            onConfirm = { name, url ->
                viewModel.updateEpgSource(source, name, url)
                editEpgTarget = null
            }
        )
    }

    deleteEpgTarget?.let { source ->
        GlassAlertDialog(
            onDismissRequest = { deleteEpgTarget = null },
            title = { Text(stringResource(R.string.action_delete)) },
            text = { Text(stringResource(R.string.config_epg_delete_desc, source.name)) },
            confirmButton = {
                PillDialogButtonRow(
                    secondaryText = stringResource(R.string.action_cancel),
                    onSecondary = { deleteEpgTarget = null },
                    primaryText = stringResource(R.string.action_delete),
                    onPrimary = {
                        viewModel.deleteEpg(source)
                        deleteEpgTarget = null
                    },
                    primaryTone = PillTone.DANGER
                )
            }
        )
    }

    // ===== 通用选择器 / 滑杆 =====
    picker?.let { request ->
        AlertDialog(
            onDismissRequest = { picker = null },
            title = { Text(request.title) },
            text = {
                Column {
                    request.options.forEach { option ->
                        PillOptionButton(
                            text = option.label,
                            selected = request.current == option.value,
                            onClick = {
                                request.onPick(option.value)
                                picker = null
                            }
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                    }
                }
            },
            confirmButton = {
                PillDialogButton(
                    text = stringResource(R.string.action_close),
                    onClick = { picker = null }
                )
            }
        )
    }

    slider?.let { request ->
        var value by remember(request) { mutableStateOf(request.value.toFloat()) }
        AlertDialog(
            onDismissRequest = { slider = null },
            title = { Text(request.title) },
            text = {
                Column {
                    Text(
                        text = "${value.toInt()} ${request.unit}",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Slider(
                        value = value,
                        onValueChange = { value = it },
                        valueRange = request.min.toFloat()..request.max.toFloat(),
                        steps = ((request.max - request.min) / request.step) - 1
                    )
                }
            },
            confirmButton = {
                PillDialogButtonRow(
                    secondaryText = stringResource(R.string.action_cancel),
                    onSecondary = { slider = null },
                    primaryText = stringResource(R.string.action_ok),
                    onPrimary = {
                        request.onConfirm(value.toInt())
                        slider = null
                    }
                )
            }
        )
    }
}

/** 配置页顶部分板块切换：频道源 / 节目单，与频道页使用同一套分段样式 */
@Composable
private fun ConfigSectionRow(
    selected: ConfigSection,
    onSelect: (ConfigSection) -> Unit,
    modifier: Modifier = Modifier
) {
    val shape = RoundedCornerShape(16.dp)
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(shape)
            .background(glassCardBrush())
            .border(1.dp, glassBorderColor(), shape)
            .padding(4.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        ConfigSectionItem(
            label = stringResource(R.string.config_tab_sources),
            selected = selected == ConfigSection.SOURCES,
            onClick = { onSelect(ConfigSection.SOURCES) },
            modifier = Modifier.weight(1f)
        )
        ConfigSectionItem(
            label = stringResource(R.string.config_tab_epg),
            selected = selected == ConfigSection.EPG,
            onClick = { onSelect(ConfigSection.EPG) },
            modifier = Modifier.weight(1f)
        )
    }
}

@Composable
private fun ConfigSectionItem(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .height(38.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(if (selected) Color(0x26FFFFFF) else Color.Transparent)
            .border(
                width = 1.dp,
                color = if (selected) Color(0x40FFFFFF) else Color.Transparent,
                shape = RoundedCornerShape(12.dp)
            )
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            style = IptvText.body15.copy(fontWeight = FontWeight.SemiBold),
            color = if (selected) Color.White
            else MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1
        )
    }
}

/** 配置页编辑字段：小标题在上、输入框在下 */
@Composable
private fun SourceField(
    title: String,
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    singleLine: Boolean = true,
    height: Dp = 46.dp
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Text(
            text = title,
            style = IptvText.caption.copy(fontWeight = FontWeight.SemiBold),
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(modifier = Modifier.height(6.dp))
        OutlinedTextField(
            value = value,
            onValueChange = onValueChange,
            modifier = Modifier
                .fillMaxWidth()
                .height(height),
            placeholder = {
                Text(
                    placeholder,
                    style = IptvText.body15,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            },
            singleLine = singleLine,
            shape = RoundedCornerShape(IptvRadius.cardTight),
            colors = OutlinedTextFieldDefaults.colors(
                focusedContainerColor = glassSurfaceColor(),
                unfocusedContainerColor = glassSurfaceColor(),
                focusedBorderColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.55f),
                unfocusedBorderColor = glassBorderColor()
            )
        )
    }
}


@Composable
private fun ConfigEmptyCard(text: String, actionLabel: String, onAction: () -> Unit) {
    IptvCard(
        modifier = Modifier.height(214.dp),
        shape = RoundedCornerShape(IptvRadius.card)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .fillMaxHeight()
                .padding(horizontal = 18.dp, vertical = 26.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Box(
                modifier = Modifier
                    .size(54.dp)
                    .clip(RoundedCornerShape(20.dp))
                    .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.14f))
                    .border(1.dp, glassBorderColor(), RoundedCornerShape(20.dp)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Filled.Add,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(26.dp)
                )
            }
            Spacer(modifier = Modifier.height(12.dp))
            AutoFitText(
                text = text,
                style = IptvText.caption,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 2,
                textAlign = androidx.compose.ui.text.style.TextAlign.Center
            )
            Spacer(modifier = Modifier.height(16.dp))
            PrimaryButton(
                text = actionLabel,
                onClick = onAction,
                modifier = Modifier.width(180.dp),
                icon = Icons.Filled.Add,
                height = 44.dp
            )
        }
    }
}

@OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)
@Composable
private fun SourceSection(
    sources: List<LiveSource>,
    busySourceId: Long?,
    latency: Map<Long, LatencyState>,
    onAdd: () -> Unit,
    onRefresh: (LiveSource) -> Unit,
    onSetDefault: (LiveSource) -> Unit,
    onEdit: (LiveSource) -> Unit,
    onDelete: (LiveSource) -> Unit,
    onMove: (Int, Int) -> Unit
) {
    var draggingId by remember { mutableStateOf<Long?>(null) }
    var dragOffset by remember { mutableFloatStateOf(0f) }
    /** 拖动开始时卡片所在的 index，用来抵消松手后列表重排产生的位移 */
    var originIndex by remember { mutableIntStateOf(-1) }
    /** 已松手、正在等列表按落点重排 */
    var settling by remember { mutableStateOf(false) }
    val latestSources = rememberUpdatedState(sources)
    val itemHeightPx = with(LocalDensity.current) { 60.dp.toPx() }
    val fromIndex = sources.indexOfFirst { it.id == draggingId }
    val targetIndex = if (fromIndex >= 0) {
        dragTargetIndex(fromIndex, dragOffset, itemHeightPx, sources.lastIndex)
    } else {
        -1
    }
    val resetDrag: () -> Unit = {
        draggingId = null
        dragOffset = 0f
        originIndex = -1
        settling = false
    }
    val onDragDelta: (Float) -> Unit = { dy ->
        val list = latestSources.value
        val from = list.indexOfFirst { it.id == draggingId }
        if (from >= 0) {
            val minOffset = -from * itemHeightPx
            val maxOffset = (list.lastIndex - from) * itemHeightPx
            dragOffset = (dragOffset + dy).coerceIn(minOffset, maxOffset)
        }
    }
    val finishDrag = {
        val list = latestSources.value
        val from = list.indexOfFirst { it.id == draggingId }
        if (from >= 0) {
            val to = dragTargetIndex(from, dragOffset, itemHeightPx, list.lastIndex)
            if (to != from) {
                // 先提交新顺序，等列表真的刷新到落点后再清位移，
                // 否则会出现「松手弹回原位、再跳到新位置」的闪动
                settling = true
                onMove(from, to)
            } else {
                resetDrag()
            }
        } else {
            resetDrag()
        }
    }
    val cancelDrag = { resetDrag() }

    // 列表已按落点重排：新 index 与拖动起点不同，这时清位移正好无缝衔接
    LaunchedEffect(draggingId, sources) {
        val id = draggingId ?: return@LaunchedEffect
        if (!settling) return@LaunchedEffect
        val index = sources.indexOfFirst { it.id == id }
        if (index >= 0 && index != originIndex) resetDrag()
    }
    // 兜底：顺序没有变化或提交失败时，松手 600ms 后也复位，避免卡片卡在拖动态
    LaunchedEffect(settling) {
        if (!settling) return@LaunchedEffect
        kotlinx.coroutines.delay(600)
        if (settling) resetDrag()
    }
    var openSourceId by remember { mutableStateOf<Long?>(null) }
    Column(
        modifier = Modifier
            .padding(horizontal = IptvSpacing.screenHorizontal)
            .pointerInput(Unit) { detectTapGestures(onTap = { openSourceId = null }) }
    ) {
        if (sources.isEmpty()) {
            ConfigEmptyCard(
                text = stringResource(R.string.config_sources_empty),
                actionLabel = stringResource(R.string.config_add_source_action),
                onAction = onAdd
            )
        } else {
            sources.forEachIndexed { index, source ->
                key(source.id) {
                val shape = RoundedCornerShape(IptvRadius.card)
                val deleteWidthPx = with(LocalDensity.current) { 76.dp.toPx() }
                val offsetX = remember(source.id) { Animatable(0f) }
                val isOpen = openSourceId == source.id
                val scope = rememberCoroutineScope()
                LaunchedEffect(isOpen) {
                    if (!isOpen && offsetX.value < 0f) {
                        offsetX.animateTo(0f, tween(durationMillis = 160))
                    }
                }
                // 其他卡片根据实时落点自动上移/下移，给被拖动卡片让位
                val shiftTarget = reorderOffsetForIndex(index, fromIndex, targetIndex, itemHeightPx)
                val shiftY by animateFloatAsState(
                    targetValue = shiftTarget,
                    animationSpec = spring(
                        dampingRatio = 0.82f,
                        stiffness = 720f
                    ),
                    label = "reorderShift"
                )

                // 左滑露出右侧删除按钮；点击卡片进入编辑
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 8.dp)
                        .longPressReorder(
                            id = source.id,
                            index = index,
                            originIndex = { originIndex },
                            itemHeightPx = itemHeightPx,
                            draggingId = { draggingId },
                            offset = { dragOffset },
                            displacement = { shiftY },
                            onStart = {
                                draggingId = source.id
                                originIndex = index
                                dragOffset = 0f
                                settling = false
                            },
                            onDelta = onDragDelta,
                            onFinish = finishDrag,
                            onCancel = cancelDrag
                        )
                        .clip(shape)
                ) {
                    // 只渲染右侧删除层，不再铺满整卡深色底，透明玻璃才能透出页面背景
                    if (offsetX.value < -1f) {
                        // 圆形红色删除键，固定 1:1 尺寸，避免被行高拉伸成扁条
                        Box(
                            modifier = Modifier
                                .align(Alignment.CenterEnd)
                                .padding(end = 14.dp)
                                .size(40.dp)
                                .clip(CircleShape)
                                .background(Color(0xE0FF5B6A))
                                .border(1.dp, Color(0x59FFFFFF), CircleShape)
                                .clickable { onDelete(source) },
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Delete,
                                contentDescription = stringResource(R.string.action_delete),
                                tint = Color.White,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }

                    IptvCard(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(52.dp)
                            .offset { IntOffset(offsetX.value.roundToInt(), 0) }
                            .pointerInput(source.id) {
                                detectHorizontalDragGestures(
                                    onDragEnd = {
                                        val target = if (offsetX.value < -deleteWidthPx / 2f) {
                                            -deleteWidthPx
                                        } else {
                                            0f
                                        }
                                        openSourceId = if (target != 0f) source.id else null
                                        scope.launch {
                                            offsetX.animateTo(target, tween(durationMillis = 160))
                                        }
                                    },
                                    onDragCancel = {
                                        openSourceId = null
                                        scope.launch {
                                            offsetX.animateTo(0f, tween(durationMillis = 160))
                                        }
                                    },
                                    onHorizontalDrag = { change, drag ->
                                        change.consume()
                                        if (drag < 0f && openSourceId != source.id) {
                                            openSourceId = source.id
                                        }
                                        scope.launch {
                                            offsetX.snapTo(
                                                (offsetX.value + drag).coerceIn(-deleteWidthPx, 0f)
                                            )
                                        }
                                    }
                                )
                            }
                            .combinedClickable(
                                onClick = {
                                    if (openSourceId != null) {
                                        openSourceId = null
                                    } else {
                                        onEdit(source)
                                    }
                                },
                                onLongClick = null
                            ),
                        onClick = null,
                        shape = shape,
                        container = TransparentCardFill,
                        borderColor = TransparentCardBorder
                    ) {
                        Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(52.dp)
                            .padding(horizontal = 14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    text = source.name,
                                    style = IptvText.cardTitle.copy(
                                    fontSize = 15.sp,
                                    fontWeight = FontWeight.Bold
                                ),
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                if (busySourceId == source.id) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(12.dp),
                                        strokeWidth = 1.5.dp,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                } else if (source.type == com.iptv.player.domain.model.SourceType.URL) {
                                    LatencyTag(latency = latency[source.id], onDark = true)
                                    Spacer(modifier = Modifier.width(5.dp))
                                }
                                Text(
                                    text = sourceTypeLabel(source.type),
                                    style = IptvText.badge.copy(fontWeight = FontWeight.SemiBold),
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                            Spacer(modifier = Modifier.height(3.dp))
                            AutoFitText(
                                text = stringResource(R.string.config_source_channels, source.channelCount) +
                                    " · " + stringResource(
                                        R.string.config_source_updated,
                                        TimeFormat.shortDateTime(source.updatedAt)
                                    ),
                                style = IptvText.caption.copy(fontSize = 12.sp),
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1
                            )
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        if (source.type == com.iptv.player.domain.model.SourceType.URL) {
                            CompactIconAction(
                                icon = Icons.Filled.Refresh,
                                contentDescription = stringResource(R.string.config_source_refresh),
                                tint = MaterialTheme.colorScheme.primary,
                                onClick = { onRefresh(source) }
                            )
                        }
                        Spacer(modifier = Modifier.width(6.dp))
                        ActiveCheckButton(
                            active = source.isDefault,
                            contentDescription = stringResource(R.string.config_source_set_default),
                            onClick = { onSetDefault(source) }
                        )
                    }
                }
                }
                }
            }
        }
    }
}

/** 长按后上下拖动排序：拖动卡片跟随手指，其他卡片自动让位，松手后落库。 */
private fun Modifier.longPressReorder(
    id: Long,
    index: Int,
    originIndex: () -> Int,
    itemHeightPx: Float,
    draggingId: () -> Long?,
    offset: () -> Float,
    displacement: () -> Float,
    onStart: () -> Unit,
    onDelta: (Float) -> Unit,
    onFinish: () -> Unit,
    onCancel: () -> Unit
): Modifier = this
    .zIndex(if (draggingId() == id) 1f else 0f)
    .graphicsLayer {
        val dragging = draggingId() == id
        val origin = originIndex()
        // 松手后列表顺序会立刻变化（index 变成落点），这里减掉“已经排好的格数”，
        // 卡片视觉位置保持不变，不会出现先弹回原位再跳到新位置。
        translationY = if (dragging && origin >= 0) {
            offset() - (index - origin) * itemHeightPx
        } else {
            displacement()
        }
        val scale = if (dragging) 1.02f else 1f
        scaleX = scale
        scaleY = scale
    }
    .pointerInput(id) {
        detectDragGesturesAfterLongPress(
            onDragStart = { onStart() },
            onDragEnd = { onFinish() },
            onDragCancel = { onCancel() },
            onDrag = { change, dragAmount ->
                change.consume()
                onDelta(dragAmount.y)
            }
        )
    }

/** 延迟实时显示：自动测速结果，只读不点击；测中显示进度，失败显示「超时」 */
@Composable
private fun LatencyTag(latency: LatencyState?, onDark: Boolean = false) {
    when (latency) {
        null -> Unit
        LatencyState.Testing -> CircularProgressIndicator(
            modifier = Modifier.size(11.dp),
            strokeWidth = 1.5.dp,
            color = if (onDark) Color.White.copy(alpha = 0.75f)
            else MaterialTheme.colorScheme.onSurfaceVariant
        )
        is LatencyState.Success -> Text(
            text = "${latency.millis}ms",
            style = IptvText.badge.copy(fontSize = 11.sp),
            color = if (onDark) Color.White.copy(alpha = 0.75f)
            else MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1
        )
        LatencyState.Timeout -> Text(
            text = stringResource(R.string.config_latency_timeout),
            style = IptvText.badge.copy(fontSize = 11.sp),
            color = if (onDark) Color(0xFFFF9A9A) else ErrorRed,
            maxLines = 1
        )
    }
}

/** 带圈对勾：选中（启用）为蓝底白勾，未选中为灰圈灰勾 */
@Composable
private fun ActiveCheckButton(
    active: Boolean,
    contentDescription: String,
    onClick: () -> Unit
) {
    // 未启用：灰色描边圆圈 + 圈内斜杠；已启用：绿色实心圆 + 白色对勾
    Box(
        modifier = Modifier
            .size(22.dp)
            .clip(CircleShape)
            .background(
                if (active) ActiveGreen else Color.White.copy(alpha = 0.04f)
            )
            .border(
                width = 1.dp,
                color = if (active) ActiveGreen else Color.White.copy(alpha = 0.30f),
                shape = CircleShape
            )
            .clickable(onClick = onClick)
            .semantics { this.contentDescription = contentDescription },
        contentAlignment = Alignment.Center
    ) {
        if (active) {
            Icon(
                imageVector = Icons.Filled.Check,
                contentDescription = null,
                tint = Color.White,
                modifier = Modifier.size(12.dp)
            )
        } else {
            Canvas(modifier = Modifier.size(22.dp)) {
                drawLine(
                    color = Color.White.copy(alpha = 0.42f),
                    start = Offset(size.width * 0.30f, size.height * 0.70f),
                    end = Offset(size.width * 0.70f, size.height * 0.30f),
                    strokeWidth = 1.6.dp.toPx(),
                    cap = StrokeCap.Round
                )
            }
        }
    }
}

private val ActiveGreen = Color(0xFF34C759)

private fun sourceTypeLabel(type: com.iptv.player.domain.model.SourceType): String = when (type) {
    com.iptv.player.domain.model.SourceType.LOCAL_FILE -> "本地文件"
    com.iptv.player.domain.model.SourceType.TEXT -> "文本"
    com.iptv.player.domain.model.SourceType.URL -> "网络源"
    com.iptv.player.domain.model.SourceType.WEB -> "网页频道"
    com.iptv.player.domain.model.SourceType.AUTO_M3U -> "自动更新 M3U"
    com.iptv.player.domain.model.SourceType.RADIO -> "收音机"
}

/** 19dp 纯图标操作按钮，无额外内边距，贴合截图密度 */
@Composable
private fun CompactIconAction(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    contentDescription: String,
    tint: Color,
    onClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(8.dp))
            .clickable(onClick = onClick)
            .padding(2.dp),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = tint,
            modifier = Modifier.size(19.dp)
        )
    }
}

@OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)
@Composable
private fun EpgSection(
    sources: List<EpgSource>,
    busyEpgId: Long?,
    progress: Map<Long, Int> = emptyMap(),
    latency: Map<Long, LatencyState>,
    onAdd: () -> Unit,
    onRefresh: (EpgSource) -> Unit,
    onSetDefault: (EpgSource) -> Unit,
    onDelete: (EpgSource) -> Unit,
    onEdit: (EpgSource) -> Unit,
    onMove: (Int, Int) -> Unit
) {
    var draggingId by remember { mutableStateOf<Long?>(null) }
    var dragOffset by remember { mutableFloatStateOf(0f) }
    /** 拖动开始时卡片所在的 index，用来抵消松手后列表重排产生的位移 */
    var originIndex by remember { mutableIntStateOf(-1) }
    /** 已松手、正在等列表按落点重排 */
    var settling by remember { mutableStateOf(false) }
    val latestEpg = rememberUpdatedState(sources)
    val itemHeightPx = with(LocalDensity.current) { 60.dp.toPx() }
    val fromIndex = sources.indexOfFirst { it.id == draggingId }
    val targetIndex = if (fromIndex >= 0) {
        dragTargetIndex(fromIndex, dragOffset, itemHeightPx, sources.lastIndex)
    } else {
        -1
    }
    val resetDrag: () -> Unit = {
        draggingId = null
        dragOffset = 0f
        originIndex = -1
        settling = false
    }
    val onDragDelta: (Float) -> Unit = { dy ->
        val list = latestEpg.value
        val from = list.indexOfFirst { it.id == draggingId }
        if (from >= 0) {
            val minOffset = -from * itemHeightPx
            val maxOffset = (list.lastIndex - from) * itemHeightPx
            dragOffset = (dragOffset + dy).coerceIn(minOffset, maxOffset)
        }
    }
    val finishDrag = {
        val list = latestEpg.value
        val from = list.indexOfFirst { it.id == draggingId }
        if (from >= 0) {
            val to = dragTargetIndex(from, dragOffset, itemHeightPx, list.lastIndex)
            if (to != from) {
                // 先提交新顺序，等列表真的刷新到落点后再清位移，
                // 否则会出现「松手弹回原位、再跳到新位置」的闪动
                settling = true
                onMove(from, to)
            } else {
                resetDrag()
            }
        } else {
            resetDrag()
        }
    }
    val cancelDrag = { resetDrag() }

    // 列表已按落点重排：新 index 与拖动起点不同，这时清位移正好无缝衔接
    LaunchedEffect(draggingId, sources) {
        val id = draggingId ?: return@LaunchedEffect
        if (!settling) return@LaunchedEffect
        val index = sources.indexOfFirst { it.id == id }
        if (index >= 0 && index != originIndex) resetDrag()
    }
    // 兜底：顺序没有变化或提交失败时，松手 600ms 后也复位，避免卡片卡在拖动态
    LaunchedEffect(settling) {
        if (!settling) return@LaunchedEffect
        kotlinx.coroutines.delay(600)
        if (settling) resetDrag()
    }
    var openEpgId by remember { mutableStateOf<Long?>(null) }
    Column(
        modifier = Modifier
            .padding(horizontal = IptvSpacing.screenHorizontal)
            .pointerInput(Unit) { detectTapGestures(onTap = { openEpgId = null }) }
    ) {
        if (sources.isEmpty()) {
            ConfigEmptyCard(
                text = stringResource(R.string.config_epg_empty),
                actionLabel = stringResource(R.string.config_add_epg_action),
                onAction = onAdd
            )
        } else {
            sources.forEachIndexed { index, source ->
                key(source.id) {
                val shape = RoundedCornerShape(IptvRadius.card)
                val deleteWidthPx = with(LocalDensity.current) { 76.dp.toPx() }
                val offsetX = remember(source.id) { Animatable(0f) }
                val isOpen = openEpgId == source.id
                val scope = rememberCoroutineScope()
                LaunchedEffect(isOpen) {
                    if (!isOpen && offsetX.value < 0f) {
                        offsetX.animateTo(0f, tween(durationMillis = 160))
                    }
                }
                val shiftTarget = reorderOffsetForIndex(index, fromIndex, targetIndex, itemHeightPx)
                val shiftY by animateFloatAsState(
                    targetValue = shiftTarget,
                    animationSpec = spring(
                        dampingRatio = 0.82f,
                        stiffness = 720f
                    ),
                    label = "reorderShift"
                )

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 8.dp)
                        .longPressReorder(
                            id = source.id,
                            index = index,
                            originIndex = { originIndex },
                            itemHeightPx = itemHeightPx,
                            draggingId = { draggingId },
                            offset = { dragOffset },
                            displacement = { shiftY },
                            onStart = {
                                draggingId = source.id
                                originIndex = index
                                dragOffset = 0f
                                settling = false
                            },
                            onDelta = onDragDelta,
                            onFinish = finishDrag,
                            onCancel = cancelDrag
                        )
                        .clip(shape)
                ) {
                    // 只渲染右侧删除层，不再铺满整卡深色底，透明玻璃才能透出页面背景
                    if (offsetX.value < -1f) {
                        // 圆形红色删除键，固定 1:1 尺寸，避免被行高拉伸成扁条
                        Box(
                            modifier = Modifier
                                .align(Alignment.CenterEnd)
                                .padding(end = 14.dp)
                                .size(40.dp)
                                .clip(CircleShape)
                                .background(Color(0xE0FF5B6A))
                                .border(1.dp, Color(0x59FFFFFF), CircleShape)
                                .clickable { onDelete(source) },
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Delete,
                                contentDescription = stringResource(R.string.action_delete),
                                tint = Color.White,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }

                    IptvCard(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(52.dp)
                            .offset { IntOffset(offsetX.value.roundToInt(), 0) }
                            .pointerInput(source.id) {
                                detectHorizontalDragGestures(
                                    onDragEnd = {
                                        val target = if (offsetX.value < -deleteWidthPx / 2f) {
                                            -deleteWidthPx
                                        } else {
                                            0f
                                        }
                                        openEpgId = if (target != 0f) source.id else null
                                        scope.launch {
                                            offsetX.animateTo(target, tween(durationMillis = 160))
                                        }
                                    },
                                    onDragCancel = {
                                        openEpgId = null
                                        scope.launch {
                                            offsetX.animateTo(0f, tween(durationMillis = 160))
                                        }
                                    },
                                    onHorizontalDrag = { change, drag ->
                                        change.consume()
                                        if (drag < 0f && openEpgId != source.id) {
                                            openEpgId = source.id
                                        }
                                        scope.launch {
                                            offsetX.snapTo(
                                                (offsetX.value + drag).coerceIn(-deleteWidthPx, 0f)
                                            )
                                        }
                                    }
                                )
                            }
                            .combinedClickable(
                                onClick = {
                                    if (openEpgId != null) {
                                        openEpgId = null
                                    } else {
                                        onEdit(source)
                                    }
                                },
                                onLongClick = null
                            ),
                        onClick = null,
                        shape = shape,
                        container = TransparentCardFill,
                        borderColor = TransparentCardBorder
                    ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(52.dp)
                            .padding(horizontal = 14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    AutoFitText(
                                        text = source.name,
                                        style = IptvText.cardTitle.copy(
                                        fontSize = 15.sp,
                                        fontWeight = FontWeight.Bold
                                    ),
                                        color = Color.White,
                                        maxLines = 1,
                                        modifier = Modifier.weight(1f)
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    if (busyEpgId == source.id) {
                                    val percent = progress[source.id]
                                    if (percent != null) {
                                        Text(
                                            text = stringResource(
                                                R.string.config_progress_percent,
                                                percent
                                            ),
                                            style = IptvText.badge,
                                            color = Color.White
                                        )
                                        Spacer(modifier = Modifier.width(5.dp))
                                    }
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(12.dp),
                                        strokeWidth = 1.5.dp,
                                        color = Color.White
                                    )
                                } else {
                                    LatencyTag(latency = latency[source.id], onDark = true)
                                    Spacer(modifier = Modifier.width(5.dp))
                                }
                                Text(
                                    text = "节目单",
                                    style = IptvText.badge.copy(fontWeight = FontWeight.SemiBold),
                                    color = Color.White
                                )
                            }
                            Spacer(modifier = Modifier.height(3.dp))
                            val importing = busyEpgId == source.id
                            val percent = progress[source.id]
                            val subtitle = if (importing) {
                                buildString {
                                    append(stringResource(R.string.config_epg_importing))
                                    if (percent != null) {
                                        append(" · ")
                                        append(
                                            stringResource(R.string.config_progress_percent, percent)
                                        )
                                    }
                                }
                            } else {
                                stringResource(R.string.config_epg_programs, source.programCount) +
                                    " · " + stringResource(
                                        R.string.config_epg_updated,
                                        TimeFormat.shortDateTime(source.updatedAt)
                                    )
                            }
                            AutoFitText(
                                text = subtitle,
                                style = IptvText.caption.copy(fontSize = 12.sp),
                                color = if (importing) Color.White.copy(alpha = 0.86f)
                                else MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1
                            )
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        if (busyEpgId != source.id) {
                            CompactIconAction(
                                icon = Icons.Filled.Refresh,
                                contentDescription = stringResource(R.string.config_epg_update),
                                tint = Color(0xFF9BB3FF),
                                onClick = { onRefresh(source) }
                            )
                        }
                        Spacer(modifier = Modifier.width(6.dp))
                        ActiveCheckButton(
                            active = source.isDefault,
                            contentDescription = stringResource(R.string.config_epg_set_default),
                            onClick = { onSetDefault(source) }
                        )
                    }
                }
                }
                }
            }
        }
    }
}

@Composable
private fun EpgEditDialog(
    title: String,
    initialName: String,
    initialUrl: String,
    onDismiss: () -> Unit,
    onConfirm: (name: String, url: String) -> Unit
) {
    var name by remember { mutableStateOf(initialName) }
    var url by remember { mutableStateOf(initialUrl) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column {
                Text(
                    text = stringResource(R.string.add_source_name),
                    style = IptvText.caption.copy(fontWeight = FontWeight.Medium),
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.height(6.dp))
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    singleLine = true,
                    shape = RoundedCornerShape(IptvRadius.sm)
                )
                Spacer(modifier = Modifier.height(IptvSpacing.md))
                Text(
                    text = stringResource(R.string.config_epg_url),
                    style = IptvText.caption.copy(fontWeight = FontWeight.Medium),
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.height(6.dp))
                OutlinedTextField(
                    value = url,
                    onValueChange = { url = it },
                    singleLine = true,
                    shape = RoundedCornerShape(IptvRadius.sm),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri),
                    colors = OutlinedTextFieldDefaults.colors()
                )
                Spacer(modifier = Modifier.height(10.dp))
                NetworkTestRow(url = url)
            }
        },
        confirmButton = {
            // 只要链接填了就能保存：名称为空时用链接域名兜底，避免按钮失效、窗口关不掉
            PillDialogButtonRow(
                secondaryText = stringResource(R.string.action_cancel),
                onSecondary = onDismiss,
                primaryText = stringResource(R.string.action_save),
                onPrimary = {
                    val fallbackName = url.trim()
                        .removePrefix("https://")
                        .removePrefix("http://")
                        .substringBefore('/')
                        .ifBlank { "EPG" }
                    onConfirm(name.trim().ifBlank { fallbackName }, url.trim())
                }
            )
        }
    )
}

private fun languagePicker(
    context: Context,
    title: String,
    current: String,
    includeOff: Boolean,
    onPick: (String) -> Unit
): PickerRequest {
    val options = buildList {
        add(PickerOption("auto", context.getString(R.string.config_player_language_auto)))
        if (includeOff) add(PickerOption("off", context.getString(R.string.player_subtitle_off)))
        listOf(
            "zh" to "中文",
            "en" to "English",
            "ja" to "日本語",
            "ko" to "한국어",
            "fr" to "Français",
            "de" to "Deutsch",
            "es" to "Español"
        ).forEach { (code, label) -> add(PickerOption(code, label)) }
    }
    return PickerRequest(title, options, current, onPick)
}

@Composable
private fun languageLabel(tag: String): String = when (tag) {
    "auto" -> stringResource(R.string.config_player_language_auto)
    "off" -> stringResource(R.string.player_subtitle_off)
    "zh" -> "中文"
    "en" -> "English"
    "ja" -> "日本語"
    "ko" -> "한국어"
    "fr" -> "Français"
    "de" -> "Deutsch"
    "es" -> "Español"
    else -> tag
}

/** 本地文件源：选择新文件后读取内容，保存时整体替换频道 */
@Composable
private fun ReplaceFilePicker(
    fileName: String?,
    onPicked: (String, String) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val launcher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            val displayName = queryDisplayName(context, uri) ?: "playlist.m3u"
            val raw = withContext(Dispatchers.IO) {
                runCatching {
                    context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }
                }.getOrNull()
            }
            if (!raw.isNullOrBlank()) onPicked(displayName, raw)
        }
    }

    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = stringResource(R.string.config_edit_file_name),
                style = IptvText.badge,
                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.72f)
            )
            Text(
                text = fileName ?: stringResource(R.string.unknown),
                style = IptvText.caption,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        Spacer(modifier = Modifier.width(10.dp))
        PillDialogButton(
            text = stringResource(R.string.config_replace_file),
            onClick = { launcher.launch(arrayOf("*/*")) },
            tone = PillTone.NEUTRAL
        )
    }
}

private fun queryDisplayName(context: android.content.Context, uri: android.net.Uri): String? =
    runCatching {
        context.contentResolver.query(uri, null, null, null, null)?.use { cursor ->
            val index = cursor.getColumnIndex(android.provider.OpenableColumns.DISPLAY_NAME)
            if (index >= 0 && cursor.moveToFirst()) cursor.getString(index) else null
        }
    }.getOrNull()
