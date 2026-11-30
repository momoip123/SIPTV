package com.iptv.player.feature.config

import android.content.Context
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.outlined.CloudDownload
import androidx.compose.material.icons.outlined.StarBorder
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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.iptv.player.R
import com.iptv.player.core.designsystem.theme.IptvRadius
import com.iptv.player.core.designsystem.theme.IptvSpacing
import com.iptv.player.core.media.DecoderCapabilities
import com.iptv.player.di.AppViewModels
import com.iptv.player.domain.model.AspectRatioMode
import com.iptv.player.domain.model.DecoderMode
import com.iptv.player.domain.model.EpgSource
import com.iptv.player.domain.model.LiveSource
import com.iptv.player.ui.components.IptvCard
import com.iptv.player.ui.components.IptvDivider
import com.iptv.player.ui.components.IptvTopBar
import com.iptv.player.ui.components.InfoPill
import com.iptv.player.ui.components.SectionHeader
import com.iptv.player.ui.components.SettingSwitchRow
import com.iptv.player.ui.components.SettingValueRow
import com.iptv.player.ui.components.TimeFormat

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
    onOpenEpgMapping: (sourceId: Long) -> Unit,
    viewModel: ConfigViewModel = viewModel(factory = AppViewModels.config)
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val snackbarHostState = remember { SnackbarHostState() }
    val decoderTitle = stringResource(R.string.config_player_hardware_decode)
    val aspectTitle = stringResource(R.string.config_player_aspect_ratio)

    var renameTarget by remember { mutableStateOf<LiveSource?>(null) }
    var sourceActions by remember { mutableStateOf<LiveSource?>(null) }
    var deleteSourceTarget by remember { mutableStateOf<LiveSource?>(null) }
    var assignEpgTarget by remember { mutableStateOf<LiveSource?>(null) }
    var showAddEpg by remember { mutableStateOf(false) }
    var editEpgTarget by remember { mutableStateOf<EpgSource?>(null) }
    var deleteEpgTarget by remember { mutableStateOf<EpgSource?>(null) }
    var picker by remember { mutableStateOf<PickerRequest?>(null) }
    var slider by remember { mutableStateOf<SliderRequest?>(null) }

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
            }
            snackbarHostState.showSnackbar(message)
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding()
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
        ) {
            IptvTopBar(title = stringResource(R.string.config_title))

            SourceSection(
                sources = state.sources,
                busySourceId = state.busySourceId,
                onAdd = onNavigateAddSource,
                onRefresh = viewModel::refreshSource,
                onMore = { if (it != null) sourceActions = it },
                onSetDefault = viewModel::setDefaultSource
            )

            Spacer(modifier = Modifier.height(IptvSpacing.xl))

            EpgSection(
                sources = state.epgSources,
                busyEpgId = state.busyEpgId,
                onAdd = { showAddEpg = true },
                onRefresh = viewModel::refreshEpg,
                onSetDefault = viewModel::setDefaultEpg,
                onDelete = { deleteEpgTarget = it },
                onEdit = { editEpgTarget = it }
            )

            Spacer(modifier = Modifier.height(IptvSpacing.xl))

            PlayerSettingsSection(
                state = state,
                onDecoder = {
                    picker = PickerRequest(
                        title = decoderTitle,
                        options = buildList {
                            add(PickerOption(DecoderMode.HARDWARE.name, context.getString(R.string.config_player_hardware_decode)))
                            if (DecoderCapabilities.hasSoftwareVideoDecoder()) {
                                add(PickerOption(DecoderMode.SOFTWARE.name, context.getString(R.string.config_player_software_decode)))
                            }
                        },
                        current = state.playerSettings.decoderMode.name,
                        onPick = { value ->
                            viewModel.setDecoderMode(
                                runCatching { DecoderMode.valueOf(value) }.getOrDefault(DecoderMode.HARDWARE)
                            )
                        }
                    )
                },
                onAspect = {
                    picker = PickerRequest(
                        title = aspectTitle,
                        options = AspectRatioMode.entries.map {
                            PickerOption(it.name, context.getString(it.labelRes()))
                        },
                        current = state.playerSettings.aspectRatioMode.name,
                        onPick = { value ->
                            viewModel.setAspectRatio(
                                runCatching { AspectRatioMode.valueOf(value) }.getOrDefault(AspectRatioMode.FIT)
                            )
                        }
                    )
                },
                onAudioLanguage = {
                    picker = languagePicker(
                        context = context,
                        title = context.getString(R.string.config_player_audio_lang),
                        current = state.playerSettings.audioLanguage,
                        includeOff = false
                    ) { viewModel.setAudioLanguage(it) }
                },
                onSubtitleLanguage = {
                    picker = languagePicker(
                        context = context,
                        title = context.getString(R.string.config_player_subtitle_lang),
                        current = state.playerSettings.subtitleLanguage,
                        includeOff = true
                    ) { viewModel.setSubtitleLanguage(it) }
                },
                onAutoNext = viewModel::setAutoNextChannel,
                onAutoResume = viewModel::setAutoResumeLast,
                onBufferLive = {
                    slider = SliderRequest(
                        title = context.getString(R.string.config_player_buffer_for_live),
                        value = state.playerSettings.bufferForLiveMs,
                        min = 500,
                        max = 5000,
                        step = 500,
                        unit = context.getString(R.string.unit_ms),
                        onConfirm = viewModel::setBufferForLive
                    )
                },
                onBufferPlayback = {
                    slider = SliderRequest(
                        title = context.getString(R.string.config_player_buffer_for_playback),
                        value = state.playerSettings.bufferForPlaybackMs,
                        min = 1000,
                        max = 8000,
                        step = 500,
                        unit = context.getString(R.string.unit_ms),
                        onConfirm = viewModel::setBufferForPlayback
                    )
                },
                onConnectTimeout = {
                    slider = SliderRequest(
                        title = context.getString(R.string.config_player_timeout_connect),
                        value = state.playerSettings.connectTimeoutMs / 1000,
                        min = 3,
                        max = 30,
                        step = 1,
                        unit = context.getString(R.string.player_sec),
                        onConfirm = { seconds -> viewModel.setConnectTimeout(seconds * 1000) }
                    )
                },
                onReadTimeout = {
                    slider = SliderRequest(
                        title = context.getString(R.string.config_player_timeout_read),
                        value = state.playerSettings.readTimeoutMs / 1000,
                        min = 3,
                        max = 30,
                        step = 1,
                        unit = context.getString(R.string.player_sec),
                        onConfirm = { seconds -> viewModel.setReadTimeout(seconds * 1000) }
                    )
                }
            )

            Spacer(modifier = Modifier.height(IptvSpacing.xxxl))
        }

        SnackbarHost(
            hostState = snackbarHostState,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(IptvSpacing.lg)
        )
    }

    // ===== 源操作对话框 =====
    sourceActions?.let { source ->
        AlertDialog(
            onDismissRequest = { sourceActions = null },
            title = { Text(source.name, maxLines = 1, overflow = TextOverflow.Ellipsis) },
            text = {
                Column {
                    DialogAction(stringResource(R.string.action_edit)) {
                        sourceActions = null
                        renameTarget = source
                    }
                    DialogAction(stringResource(R.string.config_source_set_default)) {
                        viewModel.setDefaultSource(source)
                        sourceActions = null
                    }
                    DialogAction(
                        if (source.enabled) stringResource(R.string.config_source_disable)
                        else stringResource(R.string.config_source_enable)
                    ) {
                        viewModel.setSourceEnabled(source, !source.enabled)
                        sourceActions = null
                    }
                    DialogAction(stringResource(R.string.config_source_refresh)) {
                        viewModel.refreshSource(source)
                        sourceActions = null
                    }
                    DialogAction(stringResource(R.string.config_source_assign_epg)) {
                        sourceActions = null
                        assignEpgTarget = source
                    }
                    DialogAction(stringResource(R.string.config_epg_mapping)) {
                        sourceActions = null
                        onOpenEpgMapping(source.id)
                    }
                    DialogAction(
                        stringResource(R.string.config_delete_source_title),
                        destructive = true
                    ) {
                        sourceActions = null
                        deleteSourceTarget = source
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { sourceActions = null }) {
                    Text(stringResource(R.string.action_close))
                }
            }
        )
    }

    renameTarget?.let { source ->
        var text by remember(source.id) { mutableStateOf(source.name) }
        AlertDialog(
            onDismissRequest = { renameTarget = null },
            title = { Text(stringResource(R.string.action_edit)) },
            text = {
                OutlinedTextField(
                    value = text,
                    onValueChange = { text = it },
                    singleLine = true,
                    label = { Text(stringResource(R.string.add_source_name)) },
                    shape = RoundedCornerShape(IptvRadius.sm)
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    viewModel.renameSource(source, text)
                    renameTarget = null
                }) { Text(stringResource(R.string.action_save)) }
            },
            dismissButton = {
                TextButton(onClick = { renameTarget = null }) {
                    Text(stringResource(R.string.action_cancel))
                }
            }
        )
    }

    deleteSourceTarget?.let { source ->
        AlertDialog(
            onDismissRequest = { deleteSourceTarget = null },
            title = { Text(stringResource(R.string.config_delete_source_title)) },
            text = { Text(stringResource(R.string.config_delete_source_desc, source.name)) },
            confirmButton = {
                TextButton(onClick = {
                    viewModel.deleteSource(source)
                    deleteSourceTarget = null
                }) { Text(stringResource(R.string.action_delete)) }
            },
            dismissButton = {
                TextButton(onClick = { deleteSourceTarget = null }) {
                    Text(stringResource(R.string.action_cancel))
                }
            }
        )
    }

    assignEpgTarget?.let { source ->
        AlertDialog(
            onDismissRequest = { assignEpgTarget = null },
            title = { Text(stringResource(R.string.config_source_assign_epg)) },
            text = {
                Column {
                    val options = listOf(
                        null to stringResource(R.string.config_epg_not_selected)
                    ) + state.epgSources.map { it.id to it.name }
                    options.forEach { (id, label) ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    viewModel.assignEpgToSource(source.id, id)
                                    assignEpgTarget = null
                                }
                                .padding(vertical = IptvSpacing.xs),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            RadioButton(
                                selected = source.epgSourceId == id,
                                onClick = {
                                    viewModel.assignEpgToSource(source.id, id)
                                    assignEpgTarget = null
                                }
                            )
                            Text(label, style = MaterialTheme.typography.bodyMedium)
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { assignEpgTarget = null }) {
                    Text(stringResource(R.string.action_close))
                }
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
        AlertDialog(
            onDismissRequest = { deleteEpgTarget = null },
            title = { Text(stringResource(R.string.action_delete)) },
            text = { Text(stringResource(R.string.config_epg_delete_desc, source.name)) },
            confirmButton = {
                TextButton(onClick = {
                    viewModel.deleteEpg(source)
                    deleteEpgTarget = null
                }) { Text(stringResource(R.string.action_delete)) }
            },
            dismissButton = {
                TextButton(onClick = { deleteEpgTarget = null }) {
                    Text(stringResource(R.string.action_cancel))
                }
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
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    request.onPick(option.value)
                                    picker = null
                                }
                                .padding(vertical = IptvSpacing.xs),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            RadioButton(
                                selected = request.current == option.value,
                                onClick = {
                                    request.onPick(option.value)
                                    picker = null
                                }
                            )
                            Text(option.label, style = MaterialTheme.typography.bodyMedium)
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { picker = null }) {
                    Text(stringResource(R.string.action_close))
                }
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
                        color = MaterialTheme.colorScheme.primary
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
                TextButton(onClick = {
                    request.onConfirm(value.toInt())
                    slider = null
                }) { Text(stringResource(R.string.action_ok)) }
            },
            dismissButton = {
                TextButton(onClick = { slider = null }) {
                    Text(stringResource(R.string.action_cancel))
                }
            }
        )
    }
}

@Composable
private fun DialogAction(
    label: String,
    destructive: Boolean = false,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(vertical = IptvSpacing.md),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyLarge,
            color = if (destructive) MaterialTheme.colorScheme.error
            else MaterialTheme.colorScheme.onSurface
        )
    }
}

@Composable
private fun SourceSection(
    sources: List<LiveSource>,
    busySourceId: Long?,
    onAdd: () -> Unit,
    onRefresh: (LiveSource) -> Unit,
    onMore: (LiveSource?) -> Unit,
    onSetDefault: (LiveSource) -> Unit
) {
    Column(modifier = Modifier.padding(horizontal = IptvSpacing.screenHorizontal)) {
        SectionHeader(
            title = stringResource(R.string.config_section_sources),
            actionLabel = stringResource(R.string.config_add_source),
            onAction = onAdd
        )

        if (sources.isEmpty()) {
            IptvCard {
                Text(
                    text = stringResource(R.string.config_sources_empty),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(IptvSpacing.lg)
                )
            }
        } else {
            sources.forEach { source ->
                Spacer(modifier = Modifier.height(IptvSpacing.sm))
                IptvCard {
                    Column(modifier = Modifier.padding(IptvSpacing.lg)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = source.name,
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                            if (source.isDefault) {
                                InfoPill(
                                    text = stringResource(R.string.config_source_default),
                                    highlighted = true
                                )
                                Spacer(modifier = Modifier.width(IptvSpacing.xs))
                            }
                            if (!source.enabled) {
                                InfoPill(text = stringResource(R.string.config_source_disabled))
                            }
                        }
                        Spacer(modifier = Modifier.height(IptvSpacing.xs))
                        Text(
                            text = stringResource(R.string.config_source_channels, source.channelCount) +
                                " · " + stringResource(
                                    R.string.config_source_updated,
                                    TimeFormat.shortDateTime(source.updatedAt)
                                ),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(modifier = Modifier.height(IptvSpacing.sm))
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            InfoPill(
                                text = when (source.type) {
                                    com.iptv.player.domain.model.SourceType.LOCAL_FILE -> "本地文件"
                                    com.iptv.player.domain.model.SourceType.TEXT -> "文本"
                                    com.iptv.player.domain.model.SourceType.URL -> "网络"
                                }
                            )
                            Spacer(modifier = Modifier.weight(1f))
                            if (busySourceId == source.id) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(18.dp),
                                    strokeWidth = 2.dp
                                )
                            } else {
                                IconButton(onClick = { onRefresh(source) }) {
                                    Icon(
                                        imageVector = Icons.Filled.Refresh,
                                        contentDescription = stringResource(R.string.config_source_refresh),
                                        tint = MaterialTheme.colorScheme.primary
                                    )
                                }
                            }
                            if (!source.isDefault) {
                                IconButton(onClick = { onSetDefault(source) }) {
                                    Icon(
                                        imageVector = Icons.Outlined.StarBorder,
                                        contentDescription = stringResource(R.string.config_source_set_default),
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            } else {
                                Icon(
                                    imageVector = Icons.Filled.Star,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.padding(horizontal = IptvSpacing.md)
                                )
                            }
                            IconButton(onClick = { onMore(source) }) {
                                Icon(
                                    imageVector = Icons.Filled.MoreVert,
                                    contentDescription = stringResource(R.string.action_edit),
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant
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
private fun EpgSection(
    sources: List<EpgSource>,
    busyEpgId: Long?,
    onAdd: () -> Unit,
    onRefresh: (EpgSource) -> Unit,
    onSetDefault: (EpgSource) -> Unit,
    onDelete: (EpgSource) -> Unit,
    onEdit: (EpgSource) -> Unit
) {
    Column(modifier = Modifier.padding(horizontal = IptvSpacing.screenHorizontal)) {
        SectionHeader(
            title = stringResource(R.string.config_section_epg),
            actionLabel = stringResource(R.string.config_epg_add),
            onAction = onAdd
        )
        if (sources.isEmpty()) {
            IptvCard {
                Text(
                    text = stringResource(R.string.config_epg_empty),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(IptvSpacing.lg)
                )
            }
        } else {
            sources.forEach { source ->
                Spacer(modifier = Modifier.height(IptvSpacing.sm))
                IptvCard {
                    Column(modifier = Modifier.padding(IptvSpacing.lg)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Outlined.CloudDownload,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(IptvSpacing.sm))
                            Text(
                                text = source.name,
                                style = MaterialTheme.typography.titleSmall,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                            if (source.isDefault) {
                                InfoPill(
                                    text = stringResource(R.string.config_source_default),
                                    highlighted = true
                                )
                            }
                        }
                        Spacer(modifier = Modifier.height(IptvSpacing.xs))
                        Text(
                            text = stringResource(R.string.config_epg_programs, source.programCount) +
                                " · " + stringResource(
                                    R.string.config_epg_updated,
                                    TimeFormat.shortDateTime(source.updatedAt)
                                ),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(modifier = Modifier.height(IptvSpacing.sm))
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            if (busyEpgId == source.id) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(18.dp),
                                    strokeWidth = 2.dp
                                )
                            } else {
                                IconButton(onClick = { onRefresh(source) }) {
                                    Icon(
                                        imageVector = Icons.Filled.Refresh,
                                        contentDescription = stringResource(R.string.config_epg_update),
                                        tint = MaterialTheme.colorScheme.primary
                                    )
                                }
                            }
                            IconButton(onClick = { onEdit(source) }) {
                                Icon(
                                    imageVector = Icons.Filled.Edit,
                                    contentDescription = stringResource(R.string.action_edit),
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Spacer(modifier = Modifier.weight(1f))
                            if (!source.isDefault) {
                                IconButton(onClick = { onSetDefault(source) }) {
                                    Icon(
                                        imageVector = Icons.Outlined.StarBorder,
                                        contentDescription = stringResource(R.string.config_epg_set_default),
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                            IconButton(onClick = { onDelete(source) }) {
                                Icon(
                                    imageVector = Icons.Filled.Delete,
                                    contentDescription = stringResource(R.string.action_delete),
                                    tint = MaterialTheme.colorScheme.error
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
private fun PlayerSettingsSection(
    state: ConfigUiState,
    onDecoder: () -> Unit,
    onAspect: () -> Unit,
    onAudioLanguage: () -> Unit,
    onSubtitleLanguage: () -> Unit,
    onAutoNext: (Boolean) -> Unit,
    onAutoResume: (Boolean) -> Unit,
    onBufferLive: () -> Unit,
    onBufferPlayback: () -> Unit,
    onConnectTimeout: () -> Unit,
    onReadTimeout: () -> Unit
) {
    val settings = state.playerSettings
    Column(modifier = Modifier.padding(horizontal = IptvSpacing.screenHorizontal)) {
        SectionHeader(title = stringResource(R.string.config_section_player))
        IptvCard {
            Column {
                SettingValueRow(
                    title = stringResource(R.string.config_player_hardware_decode),
                    description = stringResource(R.string.config_player_hardware_decode_desc),
                    value = stringResource(
                        if (settings.decoderMode == DecoderMode.HARDWARE) R.string.config_player_hardware_decode
                        else R.string.config_player_software_decode
                    ),
                    onClick = onDecoder
                )
                IptvDivider()
                SettingValueRow(
                    title = stringResource(R.string.config_player_aspect_ratio),
                    value = stringResource(settings.aspectRatioMode.labelRes()),
                    onClick = onAspect
                )
                IptvDivider()
                SettingSwitchRow(
                    title = stringResource(R.string.config_player_auto_next),
                    checked = settings.autoNextChannel,
                    onCheckedChange = onAutoNext
                )
                IptvDivider()
                SettingSwitchRow(
                    title = stringResource(R.string.config_player_auto_resume),
                    checked = settings.autoResumeLastChannel,
                    onCheckedChange = onAutoResume
                )
                IptvDivider()
                SettingValueRow(
                    title = stringResource(R.string.config_player_audio_lang),
                    value = languageLabel(settings.audioLanguage),
                    onClick = onAudioLanguage
                )
                IptvDivider()
                SettingValueRow(
                    title = stringResource(R.string.config_player_subtitle_lang),
                    value = languageLabel(settings.subtitleLanguage),
                    onClick = onSubtitleLanguage
                )
                IptvDivider()
                SettingValueRow(
                    title = stringResource(R.string.config_player_buffer_for_live),
                    value = "${settings.bufferForLiveMs} ${stringResource(R.string.unit_ms)}",
                    onClick = onBufferLive
                )
                IptvDivider()
                SettingValueRow(
                    title = stringResource(R.string.config_player_buffer_for_playback),
                    value = "${settings.bufferForPlaybackMs} ${stringResource(R.string.unit_ms)}",
                    onClick = onBufferPlayback
                )
                IptvDivider()
                SettingValueRow(
                    title = stringResource(R.string.config_player_timeout_connect),
                    value = "${settings.connectTimeoutMs / 1000} ${stringResource(R.string.player_sec)}",
                    onClick = onConnectTimeout
                )
                IptvDivider()
                SettingValueRow(
                    title = stringResource(R.string.config_player_timeout_read),
                    value = "${settings.readTimeoutMs / 1000} ${stringResource(R.string.player_sec)}",
                    onClick = onReadTimeout
                )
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
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    singleLine = true,
                    label = { Text(stringResource(R.string.add_source_name)) },
                    shape = RoundedCornerShape(IptvRadius.sm)
                )
                Spacer(modifier = Modifier.height(IptvSpacing.sm))
                OutlinedTextField(
                    value = url,
                    onValueChange = { url = it },
                    singleLine = true,
                    label = { Text(stringResource(R.string.config_epg_url)) },
                    shape = RoundedCornerShape(IptvRadius.sm),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri),
                    colors = OutlinedTextFieldDefaults.colors()
                )
            }
        },
        confirmButton = {
            TextButton(
                onClick = { onConfirm(name.trim(), url.trim()) },
                enabled = name.isNotBlank() && url.isNotBlank()
            ) { Text(stringResource(R.string.action_save)) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_cancel)) }
        }
    )
}

private fun AspectRatioMode.labelRes(): Int = when (this) {
    AspectRatioMode.FIT -> R.string.config_player_aspect_fit
    AspectRatioMode.FILL -> R.string.config_player_aspect_fill
    AspectRatioMode.ZOOM -> R.string.config_player_aspect_zoom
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
