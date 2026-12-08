package com.iptv.player.feature.player

import android.content.Context
import android.os.Build
import android.view.Display
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import com.iptv.player.core.designsystem.theme.DarkTextSecondary
import com.iptv.player.core.designsystem.theme.DarkTextPrimary
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.UploadFile
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.window.DialogWindowProvider
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.iptv.player.R
import com.iptv.player.core.designsystem.theme.IptvRadius
import com.iptv.player.core.designsystem.theme.BrandBlue
import com.iptv.player.core.designsystem.theme.IptvSpacing
import com.iptv.player.core.designsystem.theme.IptvText
import com.iptv.player.core.media.HdrDetection
import com.iptv.player.core.media.HdrFormat
import com.iptv.player.domain.model.Channel
import com.iptv.player.domain.model.DecoderMode
import com.iptv.player.domain.model.EpgProgram
import com.iptv.player.domain.model.AspectRatioMode
import com.iptv.player.domain.model.SubtitleStyle
import com.iptv.player.ui.components.CircleCheckToggle
import com.iptv.player.ui.components.TimeFormat

/**
 * Display.HDR_TYPE_* 常量在公开 SDK 中不可直接引用，
 * 这里按 AOSP 定义复刻数值用于比对 supportedHdrTypes。
 */
private const val HDR_TYPE_DOLBY_VISION = 1
private const val HDR_TYPE_HDR10 = 2
private const val HDR_TYPE_HLG = 3
private const val HDR_TYPE_HDR10_PLUS = 4

/** 读取当前显示设备的 HDR 能力（真实系统数据） */
fun displayHdrTypes(context: Context): Set<Int> {
    return runCatching {
        val display: Display? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            context.display
        } else {
            @Suppress("DEPRECATION")
            (context.getSystemService(Context.WINDOW_SERVICE) as android.view.WindowManager).defaultDisplay
        }
        display?.hdrCapabilities?.supportedHdrTypes?.toSet() ?: emptySet()
    }.getOrDefault(emptySet())
}

fun hdrSupportOf(types: Set<Int>, format: HdrFormat): Boolean? = when (format) {
    HdrFormat.SDR -> true
    HdrFormat.HDR10, HdrFormat.HDR10_PLUS -> types.contains(HDR_TYPE_HDR10)
    HdrFormat.HLG -> types.contains(HDR_TYPE_HLG)
    HdrFormat.DOLBY_VISION -> types.contains(HDR_TYPE_DOLBY_VISION)
    HdrFormat.UNKNOWN -> null
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PlayerInfoSheet(
    state: PlayerUiState,
    hdrTypes: Set<Int>,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(topStart = IptvRadius.xl, topEnd = IptvRadius.xl),
        dragHandle = {
            Box(
                modifier = Modifier
                    .padding(top = IptvSpacing.md, bottom = IptvSpacing.xs)
                    .size(width = 40.dp, height = 4.dp)
                    .clip(RoundedCornerShape(IptvRadius.pill))
                    .background(MaterialTheme.colorScheme.onSurface.copy(alpha = 0.22f))
            )
        }
    ) {
        ImmersiveSheetEffect()
        val info = state.videoInfo
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = IptvSpacing.xl)
                .padding(bottom = IptvSpacing.xl)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = stringResource(R.string.player_info),
                    style = IptvText.sheetTitle,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.weight(1f)
                )
                Text(
                    text = stringResource(R.string.player_info_dynamic),
                    style = IptvText.caption,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Spacer(modifier = Modifier.height(IptvSpacing.md))

            if (info == null) {
                Text(
                    text = stringResource(R.string.unknown),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                return@Column
            }

            SectionLabel(stringResource(R.string.player_info_video))
            InfoRow(
                stringResource(R.string.player_info_resolution),
                if (info.width != null && info.height != null) "${info.width}×${info.height}" else "未知"
            )
            InfoRow(
                stringResource(R.string.player_info_frame_rate),
                info.frameRate?.let { "${"%.2f".format(it)} FPS" } ?: "未知"
            )
            InfoRow(
                stringResource(R.string.player_info_bitrate),
                info.bitrate?.let {
                    if (it >= 1_000_000) "%.2f Mbps".format(it / 1_000_000f)
                    else "${it / 1000} kbps"
                } ?: "未知"
            )
            InfoRow(
                stringResource(R.string.player_info_codec),
                buildString {
                    append(info.codecs ?: info.mimeType ?: "未知")
                }
            )
            InfoRow(stringResource(R.string.player_info_track), info.mimeType ?: "未知")
            InfoRow(stringResource(R.string.player_info_container), info.container ?: "未知")
            InfoRow(
                stringResource(R.string.player_info_decoder),
                stringResource(
                    if (info.decoderMode == DecoderMode.HARDWARE) R.string.player_info_decoder_hw
                    else R.string.player_info_decoder_sw
                )
            )

            Spacer(modifier = Modifier.height(IptvSpacing.md))
            SectionLabel(stringResource(R.string.player_info_audio))
            InfoRow(
                stringResource(R.string.player_info_audio_channels),
                info.audioChannels?.let {
                    when (it) {
                        1 -> "1.0"
                        2 -> "2.0"
                        6 -> "5.1"
                        8 -> "7.1"
                        else -> "$it 声道"
                    }
                } ?: "未知"
            )
            InfoRow(
                stringResource(R.string.player_info_audio_language),
                info.audioLanguage ?: "未知"
            )
            InfoRow(
                stringResource(R.string.player_info_codec),
                info.audioCodecs ?: "未知"
            )

            Spacer(modifier = Modifier.height(IptvSpacing.md))
            SectionLabel("HDR")
            val support = hdrSupportOf(hdrTypes, info.hdr.format)
            InfoRow(
                stringResource(R.string.player_info_hdr_stream),
                HdrDetection.displayName(info.hdr.format)
            )
            InfoRow(
                stringResource(R.string.player_info_hdr_device),
                when (support) {
                    true -> stringResource(R.string.player_info_hdr_supported)
                    false -> stringResource(R.string.player_info_hdr_unsupported)
                    null -> "未知"
                }
            )
            InfoRow(
                stringResource(R.string.player_info_hdr_output),
                stringResource(R.string.unknown)
            )
            Text(
                text = info.hdr.note ?: stringResource(R.string.player_info_hdr_output_desc),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Spacer(modifier = Modifier.height(IptvSpacing.lg))
            Text(
                text = stringResource(R.string.player_info_dynamic),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurface
            )
        }
    }
}

/**
 * 全屏（横屏）播放时打开底部弹窗：弹窗是独立窗口，会把系统状态栏带出来。
 * 这里对弹窗自身窗口再隐藏一次系统栏，避免点音轨/字幕时状态栏弹出。
 */
@Composable
fun ImmersiveSheetEffect() {
    val view = LocalView.current
    val landscape = LocalConfiguration.current.orientation ==
        android.content.res.Configuration.ORIENTATION_LANDSCAPE
    LaunchedEffect(view) {
        val window = (view.parent as? DialogWindowProvider)?.window ?: return@LaunchedEffect
        WindowCompat.setDecorFitsSystemWindows(window, false)
        val controller = WindowInsetsControllerCompat(window, window.decorView)
        if (landscape) {
            controller.hide(WindowInsetsCompat.Type.systemBars())
            controller.systemBarsBehavior =
                WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        }
    }
}

@Composable
private fun SectionLabel(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.titleSmall,
        color = MaterialTheme.colorScheme.onSurface,
        modifier = Modifier.padding(top = IptvSpacing.sm, bottom = IptvSpacing.xs)
    )
}

@Composable
private fun InfoRow(label: String, value: String) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 3.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.width(112.dp)
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )
    }
}

/**
 * 字幕弹窗：完全基于 currentTracks 中的 TEXT 轨。
 * - 没有内嵌字幕：只显示“关闭”，并说明原因
 * - 有字幕：关闭 / 逐条列出语言 + 格式
 */
@Composable
fun SubtitleOptionsSheet(
    state: PlayerUiState,
    subtitleStyle: SubtitleStyle,
    onSelect: (TrackOption) -> Unit,
    onOff: () -> Unit,
    onImport: () -> Unit,
    onFontSize: (Int) -> Unit,
    onColor: (Long) -> Unit,
    onOutline: (Boolean) -> Unit,
    onBackgroundAlpha: (Float) -> Unit,
    onPosition: (Float) -> Unit,
    onDismiss: () -> Unit,
    fullscreen: Boolean = false
) {
    var showStyle by remember { mutableStateOf(false) }
    val hasTracks = state.subtitleTracks.isNotEmpty()

    val options = buildList {
        add(
            PickerOption(
                label = stringResource(R.string.player_subtitle_off),
                selected = !state.subtitleEnabled,
                onClick = onOff
            )
        )
        if (hasTracks) {
            state.subtitleTracks.forEach { option ->
                add(
                    PickerOption(
                        label = option.label,
                        detail = option.detail,
                        selected = option.selected && state.subtitleEnabled,
                        onClick = { onSelect(option) }
                    )
                )
            }
        }
    }

    PlayerOptionDialog(
        title = stringResource(R.string.player_subtitle_track),
        options = options,
        onDismiss = onDismiss,
        fullscreen = fullscreen,
        glass = true,
        cardOptions = true,
        footer = {
            Row(
                modifier = Modifier
                    .fillMaxWidth(0.9f)
                    .widthIn(max = 520.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                PickerActionButton(
                    text = stringResource(R.string.player_subtitle_import),
                    onClick = onImport,
                    modifier = Modifier.weight(1f)
                )
                PickerActionButton(
                    text = stringResource(R.string.player_subtitle_style),
                    onClick = { showStyle = !showStyle },
                    modifier = Modifier.weight(1f)
                )
            }
        },
        extra = {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                if (!hasTracks) {
                    PickerHint(stringResource(R.string.player_subtitle_empty_hint))
                }
                state.externalSubtitleName?.let { name ->
                    Text(
                        text = "${stringResource(R.string.player_subtitle_import)}: $name",
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        fontSize = 12.sp
                    )
                }
                if (showStyle) {
                    Column(modifier = Modifier.padding(horizontal = 2.dp)) {
                        SubtitleStyleEditor(
                            style = subtitleStyle,
                            onFontSize = onFontSize,
                            onColor = onColor,
                            onOutline = onOutline,
                            onBackgroundAlpha = onBackgroundAlpha,
                            onPosition = onPosition
                        )
                    }
                }
            }
        }
    )
}

/** 画面比例弹窗：默认 / 16:9 / 4:3 / 填充 / 裁剪 / 电影 */
@Composable
fun AspectRatioSheet(
    current: AspectRatioMode,
    onSelect: (AspectRatioMode) -> Unit,
    onDismiss: () -> Unit,
    fullscreen: Boolean = false
) {
    val options = AspectRatioMode.entries.map { mode ->
        PickerOption(
            label = stringResource(mode.labelRes()),
            selected = current == mode,
            onClick = { onSelect(mode) }
        )
    }
    PlayerOptionDialog(
        title = stringResource(R.string.player_aspect_ratio),
        options = options,
        onDismiss = onDismiss,
        fullscreen = fullscreen
    )
}

private fun AspectRatioMode.labelRes(): Int = when (this) {
    AspectRatioMode.FIT -> R.string.player_aspect_default
    AspectRatioMode.RATIO_16_9 -> R.string.player_aspect_16_9
    AspectRatioMode.RATIO_4_3 -> R.string.player_aspect_4_3
    AspectRatioMode.FILL -> R.string.player_aspect_fill
    AspectRatioMode.ZOOM -> R.string.player_aspect_crop
    AspectRatioMode.CINEMA -> R.string.player_aspect_cinema
}

/**
 * 视频清晰度弹窗：遍历 C.TRACK_TYPE_VIDEO。
 * 多码率（HLS/DASH 的 ABR 变体）时每个 track 就是一档；单码率只显示“自动”。
 */
@Composable
fun VideoQualitySheet(
    state: PlayerUiState,
    onAuto: () -> Unit,
    onSelect: (VideoTrackOption) -> Unit,
    onDismiss: () -> Unit,
    fullscreen: Boolean = false
) {
    val tracks = state.videoTracks
    val autoSelected = state.selectedVideoId == null

    val options = if (tracks.isEmpty()) {
        listOf(
            PickerOption(
                label = stringResource(R.string.player_quality_auto),
                selected = true,
                enabled = false,
                onClick = {}
            )
        )
    } else {
        buildList {
            add(
                PickerOption(
                    label = stringResource(R.string.player_quality_auto),
                    detail = if (tracks.size > 1) stringResource(R.string.player_quality_auto_desc)
                    else stringResource(R.string.player_quality_single),
                    selected = autoSelected,
                    enabled = tracks.size > 1,
                    onClick = onAuto
                )
            )
            if (tracks.size > 1) {
                tracks.sortedWith(
                    compareByDescending<VideoTrackOption> { it.height }.thenByDescending { it.bitrate }
                ).forEach { option ->
                    add(
                        PickerOption(
                            label = option.label,
                            detail = option.detail,
                            selected = option.id == state.selectedVideoId,
                            onClick = { onSelect(option) }
                        )
                    )
                }
            }
        }
    }

    PlayerOptionDialog(
        title = stringResource(R.string.player_quality),
        options = options,
        onDismiss = onDismiss,
        fullscreen = fullscreen,
        extra = {
            val hint = when {
                tracks.isEmpty() -> stringResource(R.string.player_quality_unavailable)
                tracks.size > 1 -> stringResource(R.string.player_quality_switch_tip)
                else -> null
            }
            hint?.let { PickerHint(it) }
        }
    )
}

/**
 * 音轨弹窗：遍历 C.TRACK_TYPE_AUDIO。
 * 不再提供“自动选择轨道”：有多条音轨时由用户明确点选，避免语言偏好/默认策略替用户选错。
 */
@Composable
fun AudioTrackSheet(
    state: PlayerUiState,
    onSelect: (TrackOption) -> Unit,
    onDismiss: () -> Unit,
    fullscreen: Boolean = false
) {
    val tracks = state.audioTracks

    val options = if (tracks.isEmpty()) {
        listOf(
            PickerOption(
                label = stringResource(R.string.player_audio_unavailable),
                selected = true,
                enabled = false,
                onClick = {}
            )
        )
    } else {
        tracks.map { option ->
            PickerOption(
                label = option.label,
                detail = option.detail,
                selected = option.id == state.selectedAudioId,
                onClick = { onSelect(option) }
            )
        }
    }

    PlayerOptionDialog(
        title = stringResource(R.string.player_audio_track),
        options = options,
        onDismiss = onDismiss,
        fullscreen = fullscreen
    )
}

@Composable
private fun SheetTitle(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.titleMedium,
        color = MaterialTheme.colorScheme.onSurface
    )
    Spacer(modifier = Modifier.height(IptvSpacing.sm))
}

@Composable
private fun HintText(text: String) {
    Spacer(modifier = Modifier.height(IptvSpacing.xs))
    Text(
        text = text,
        style = MaterialTheme.typography.labelSmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant
    )
}

@Composable
private fun TrackRow(
    title: String,
    subtitle: String?,
    selected: Boolean,
    enabled: Boolean,
    onClick: () -> Unit
) {
    val contentAlpha = if (enabled) 1f else 0.45f
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(percent = 50))
            .background(
                if (selected) MaterialTheme.colorScheme.primary.copy(alpha = 0.10f)
                else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
            )
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = 18.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface.copy(alpha = contentAlpha)
            )
            if (subtitle != null) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = contentAlpha)
                )
            }
        }
    }
}

@Composable
private fun SheetAction(
    text: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier
            .height(44.dp)
            .clip(RoundedCornerShape(percent = 50))
            .clickable(onClick = onClick),
        color = MaterialTheme.colorScheme.surfaceVariant,
        shape = RoundedCornerShape(percent = 50)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = IptvSpacing.md),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(16.dp)
            )
            Spacer(modifier = Modifier.width(IptvSpacing.xs))
            Text(
                text = text,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1
            )
        }
    }
}

@Composable
private fun SubtitleStyleEditor(
    style: SubtitleStyle,
    onFontSize: (Int) -> Unit,
    onColor: (Long) -> Unit,
    onOutline: (Boolean) -> Unit,
    onBackgroundAlpha: (Float) -> Unit,
    onPosition: (Float) -> Unit
) {
    val colors = listOf(
        0xFFFFFFFF to "白色",
        0xFFFFEB3B to "黄色",
        0xFF80D8FF to "浅蓝",
        0xFF69F0AE to "浅绿",
        0xFF000000 to "黑色"
    )
    Column {
        Text(
            text = "${stringResource(R.string.player_subtitle_font_size)}: ${style.fontSizeSp}",
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurface
        )
        Slider(
            value = style.fontSizeSp.toFloat(),
            onValueChange = { onFontSize(it.toInt()) },
            valueRange = 12f..36f,
            steps = 11
        )
        Text(
            text = stringResource(R.string.player_subtitle_color),
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurface
        )
        Row(horizontalArrangement = Arrangement.spacedBy(IptvSpacing.sm)) {
            colors.forEach { (argb, _) ->
                Box(
                    modifier = Modifier
                        .size(28.dp)
                        .clip(CircleShape)
                        .clickable { onColor(argb) },
                    contentAlignment = Alignment.Center
                ) {
                    Surface(
                        modifier = Modifier
                            .size(24.dp)
                            // 白玻璃面板上的白色色块要描一圈细线，否则看不见
                            .border(1.dp, Color(0x331B1C20), CircleShape),
                        shape = CircleShape,
                        color = Color(argb)
                    ) {}
                    if (style.textColorArgb == argb) {
                        Icon(
                            imageVector = Icons.Filled.Check,
                            contentDescription = null,
                            tint = if (argb == 0xFF000000) Color.White else Color.Black,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
            }
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = stringResource(R.string.player_subtitle_outline),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.weight(1f)
            )
            CircleCheckToggle(
                checked = style.outlineEnabled,
                contentDescription = stringResource(R.string.player_subtitle_outline),
                onCheckedChange = onOutline
            )
        }
        Text(
            text = "${stringResource(R.string.player_subtitle_background)}: ${(style.backgroundColorAlpha * 100).toInt()}%",
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurface
        )
        Slider(
            value = style.backgroundColorAlpha,
            onValueChange = onBackgroundAlpha,
            valueRange = 0f..1f
        )
        Text(
            text = stringResource(R.string.player_subtitle_position),
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurface
        )
        Slider(
            value = style.verticalPosition,
            onValueChange = onPosition,
            valueRange = 0.5f..0.98f
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PlayerEpgSheet(
    state: PlayerUiState,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(topStart = IptvRadius.xl, topEnd = IptvRadius.xl),
        dragHandle = {
            Box(
                modifier = Modifier
                    .padding(top = IptvSpacing.md, bottom = IptvSpacing.xs)
                    .size(width = 40.dp, height = 4.dp)
                    .clip(RoundedCornerShape(IptvRadius.pill))
                    .background(MaterialTheme.colorScheme.onSurface.copy(alpha = 0.22f))
            )
        }
    ) {
        ImmersiveSheetEffect()
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = IptvSpacing.xl)
                .padding(bottom = IptvSpacing.xl)
        ) {
            Text(
                text = stringResource(R.string.player_epg_title),
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface
            )
            Spacer(modifier = Modifier.height(IptvSpacing.md))
            val programs = listOfNotNull(state.epgNow) + state.epgUpcoming
            if (programs.isEmpty()) {
                Text(
                    text = stringResource(R.string.player_epg_none),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else {
                LazyColumn(modifier = Modifier.height(360.dp)) {
                    items(programs, key = { it.id }) { program ->
                        ProgramRow(program = program, isCurrent = program.id == state.epgNow?.id)
                    }
                }
            }
        }
    }
}

@Composable
private fun ProgramRow(program: EpgProgram, isCurrent: Boolean, onClick: (() -> Unit)? = null) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .then(
                if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier
            )
            .padding(vertical = IptvSpacing.sm),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = program.title,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = TimeFormat.shortDateTime(program.startTime) + " - " +
                    TimeFormat.shortDateTime(program.endTime),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            if (!program.description.isNullOrBlank()) {
                Text(
                    text = program.description,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
        if (isCurrent) {
            Text(
                text = stringResource(R.string.player_epg_now),
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.Medium,
                color = MaterialTheme.colorScheme.onSurface
            )
        }
    }
}

/**
 * 播放列表抽屉：从屏幕右侧滑出的侧栏，全屏横屏与竖屏播放页共用。
 * - 遮罩层点击即关闭
 * - 选中某一项立即切台，由调用方负责关闭抽屉
 */
@Composable
fun BoxScope.ChannelListDrawer(
    visible: Boolean,
    channels: List<Channel>,
    currentId: Long?,
    onSelect: (Channel) -> Unit,
    onDismiss: () -> Unit
) {
    val screenWidth = LocalConfiguration.current.screenWidthDp.dp
    val panelWidth = minOf(screenWidth * 0.46f, 380.dp)

    AnimatedVisibility(
        visible = visible,
        enter = fadeIn(tween(180)),
        exit = fadeOut(tween(160)),
        modifier = Modifier.fillMaxSize()
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color(0x99000000))
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = onDismiss
                )
        )
    }

    AnimatedVisibility(
        visible = visible,
        enter = slideInHorizontally(animationSpec = tween(260)) { it },
        exit = slideOutHorizontally(animationSpec = tween(220)) { it },
        modifier = Modifier.align(Alignment.CenterEnd)
    ) {
        Column(
            modifier = Modifier
                .fillMaxHeight()
                .width(panelWidth)
                .background(
                    brush = Brush.horizontalGradient(
                        listOf(Color(0xF5161A21), Color(0xF5111318))
                    ),
                    shape = RoundedCornerShape(topStart = 22.dp, bottomStart = 22.dp)
                )
                .border(
                    width = 1.dp,
                    color = Color(0x1FFFFFFF),
                    shape = RoundedCornerShape(topStart = 22.dp, bottomStart = 22.dp)
                )
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(top = 18.dp)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 20.dp, end = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.player_channel_list),
                        color = DarkTextPrimary,
                        fontSize = 17.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        text = stringResource(R.string.player_channel_list_count, channels.size),
                        color = DarkTextSecondary,
                        fontSize = 12.sp,
                        modifier = Modifier.padding(top = 2.dp)
                    )
                }
                IconButton(onClick = onDismiss) {
                    Icon(
                        imageVector = Icons.Filled.Close,
                        contentDescription = stringResource(R.string.action_close),
                        tint = DarkTextSecondary,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(6.dp))

            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = androidx.compose.foundation.layout.PaddingValues(
                    start = 10.dp, end = 10.dp, top = 4.dp, bottom = 28.dp
                )
            ) {
                itemsIndexed(channels, key = { _, channel -> channel.id }) { index, channel ->
                    val playing = channel.id == currentId
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(IptvRadius.md))
                            .background(
                                if (playing) Color(0x1F4C7DFF) else Color.Transparent
                            )
                            .clickable { onSelect(channel) }
                            .padding(horizontal = 12.dp, vertical = 11.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = (index + 1).toString(),
                            color = if (playing) BrandBlue else DarkTextSecondary,
                            fontSize = 12.sp,
                            modifier = Modifier.width(26.dp)
                        )
                        Text(
                            text = channel.name,
                            color = if (playing) DarkTextPrimary else DarkTextPrimary.copy(alpha = 0.86f),
                            fontSize = 14.sp,
                            fontWeight = if (playing) FontWeight.SemiBold else FontWeight.Normal,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        if (playing) {
                            Icon(
                                imageVector = Icons.Filled.Check,
                                contentDescription = null,
                                tint = BrandBlue,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}
