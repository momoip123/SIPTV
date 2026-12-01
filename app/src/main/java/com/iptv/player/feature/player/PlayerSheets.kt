package com.iptv.player.feature.player

import android.content.Context
import android.os.Build
import android.view.Display
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.iptv.player.R
import com.iptv.player.core.designsystem.theme.IptvRadius
import com.iptv.player.core.designsystem.theme.BrandBlue
import com.iptv.player.core.designsystem.theme.IptvSpacing
import com.iptv.player.core.designsystem.theme.IptvText
import com.iptv.player.core.designsystem.theme.SurfaceWhite
import com.iptv.player.core.designsystem.theme.TextPrimary
import com.iptv.player.core.media.HdrDetection
import com.iptv.player.core.media.HdrFormat
import com.iptv.player.domain.model.Channel
import com.iptv.player.domain.model.DecoderMode
import com.iptv.player.domain.model.EpgProgram
import com.iptv.player.domain.model.SubtitleStyle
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
        containerColor = SurfaceWhite,
        shape = RoundedCornerShape(topStart = IptvRadius.xl, topEnd = IptvRadius.xl),
        dragHandle = {
            Box(
                modifier = Modifier
                    .padding(top = IptvSpacing.md, bottom = IptvSpacing.xs)
                    .size(width = 40.dp, height = 4.dp)
                    .clip(RoundedCornerShape(IptvRadius.pill))
                    .background(Color(0xFFE4E7EC))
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
                    color = TextPrimary,
                    modifier = Modifier.weight(1f)
                )
                Text(
                    text = stringResource(R.string.player_info_dynamic),
                    style = IptvText.caption,
                    color = BrandBlue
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
                color = MaterialTheme.colorScheme.primary
            )
        }
    }
}

/**
 * 全屏（横屏）播放时打开底部弹窗：弹窗是独立窗口，会把系统状态栏带出来。
 * 这里对弹窗自身窗口再隐藏一次系统栏，避免点音轨/字幕时状态栏弹出。
 */
@Composable
private fun ImmersiveSheetEffect() {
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
        color = MaterialTheme.colorScheme.primary,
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
 * - 没有内嵌字幕：只显示“关闭”，且列表不可点，并说明原因
 * - 有字幕：自动（按语言偏好）/ 关闭 / 逐条列出语言 + 格式
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SubtitleOptionsSheet(
    state: PlayerUiState,
    subtitleStyle: SubtitleStyle,
    onSelect: (TrackOption) -> Unit,
    onOff: () -> Unit,
    onAuto: () -> Unit,
    onImport: () -> Unit,
    onFontSize: (Int) -> Unit,
    onColor: (Long) -> Unit,
    onOutline: (Boolean) -> Unit,
    onBackgroundAlpha: (Float) -> Unit,
    onPosition: (Float) -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var showStyle by remember { mutableStateOf(false) }
    val hasTracks = state.subtitleTracks.isNotEmpty()

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = SurfaceWhite,
        shape = RoundedCornerShape(topStart = IptvRadius.xl, topEnd = IptvRadius.xl),
        dragHandle = {
            Box(
                modifier = Modifier
                    .padding(top = IptvSpacing.md, bottom = IptvSpacing.xs)
                    .size(width = 40.dp, height = 4.dp)
                    .clip(RoundedCornerShape(IptvRadius.pill))
                    .background(Color(0xFFE4E7EC))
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
            SheetTitle(stringResource(R.string.player_subtitle_track))

            TrackRow(
                title = stringResource(R.string.player_subtitle_off),
                subtitle = null,
                selected = !state.subtitleEnabled,
                enabled = true,
                onClick = onOff
            )

            if (!hasTracks) {
                HintText(stringResource(R.string.player_subtitle_empty_hint))
            } else {
                TrackRow(
                    title = stringResource(R.string.player_subtitle_auto),
                    subtitle = stringResource(R.string.player_subtitle_auto_desc),
                    selected = state.subtitleEnabled && state.selectedSubtitleId == null,
                    enabled = true,
                    onClick = onAuto
                )
                state.subtitleTracks.forEach { option ->
                    TrackRow(
                        title = option.label,
                        subtitle = option.detail,
                        selected = option.selected && state.subtitleEnabled,
                        enabled = true,
                        onClick = { onSelect(option) }
                    )
                }
            }

            state.externalSubtitleName?.let { name ->
                Spacer(modifier = Modifier.height(IptvSpacing.xs))
                Text(
                    text = "${stringResource(R.string.player_subtitle_import)}: $name",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary
                )
            }

            Spacer(modifier = Modifier.height(IptvSpacing.md))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(IptvSpacing.sm)
            ) {
                SheetAction(
                    text = stringResource(R.string.player_subtitle_import),
                    icon = Icons.Filled.UploadFile,
                    onClick = onImport,
                    modifier = Modifier.weight(1f)
                )
                SheetAction(
                    text = stringResource(R.string.player_subtitle_style),
                    icon = Icons.Filled.Check,
                    onClick = { showStyle = !showStyle },
                    modifier = Modifier.weight(1f)
                )
            }

            if (showStyle) {
                Spacer(modifier = Modifier.height(IptvSpacing.md))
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

/**
 * 视频清晰度弹窗：遍历 C.TRACK_TYPE_VIDEO。
 * 多码率（HLS/DASH 的 ABR 变体）时每个 track 就是一档；单码率只显示“自动”。
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun VideoQualitySheet(
    state: PlayerUiState,
    onAuto: () -> Unit,
    onSelect: (VideoTrackOption) -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val tracks = state.videoTracks
    val autoSelected = state.selectedVideoId == null

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = SurfaceWhite,
        shape = RoundedCornerShape(topStart = IptvRadius.xl, topEnd = IptvRadius.xl),
        dragHandle = {
            Box(
                modifier = Modifier
                    .padding(top = IptvSpacing.md, bottom = IptvSpacing.xs)
                    .size(width = 40.dp, height = 4.dp)
                    .clip(RoundedCornerShape(IptvRadius.pill))
                    .background(Color(0xFFE4E7EC))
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
            SheetTitle(stringResource(R.string.player_quality))

            if (tracks.isEmpty()) {
                TrackRow(
                    title = stringResource(R.string.player_quality_auto),
                    subtitle = null,
                    selected = true,
                    enabled = false,
                    onClick = {}
                )
                HintText(stringResource(R.string.player_quality_unavailable))
                return@Column
            }

            TrackRow(
                title = stringResource(R.string.player_quality_auto),
                subtitle = if (tracks.size > 1) stringResource(R.string.player_quality_auto_desc)
                    else stringResource(R.string.player_quality_single),
                selected = autoSelected,
                enabled = tracks.size > 1,
                onClick = onAuto
            )

            if (tracks.size > 1) {
                tracks.sortedWith(compareByDescending<VideoTrackOption> { it.height }.thenByDescending { it.bitrate })
                    .forEach { option ->
                        TrackRow(
                            title = option.label,
                            subtitle = option.detail,
                            selected = option.id == state.selectedVideoId,
                            enabled = true,
                            onClick = { onSelect(option) }
                        )
                    }
                Spacer(modifier = Modifier.height(IptvSpacing.sm))
                HintText(stringResource(R.string.player_quality_switch_tip))
            }
        }
    }
}

/**
 * 音轨弹窗：遍历 C.TRACK_TYPE_AUDIO。
 * 直播流常常只有一条音轨，此时只显示“自动”并置灰；多音轨时列出语言 + 声道 + 编码。
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AudioTrackSheet(
    state: PlayerUiState,
    onAuto: () -> Unit,
    onSelect: (TrackOption) -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val tracks = state.audioTracks
    val autoSelected = state.selectedAudioId == null

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = SurfaceWhite,
        shape = RoundedCornerShape(topStart = IptvRadius.xl, topEnd = IptvRadius.xl),
        dragHandle = {
            Box(
                modifier = Modifier
                    .padding(top = IptvSpacing.md, bottom = IptvSpacing.xs)
                    .size(width = 40.dp, height = 4.dp)
                    .clip(RoundedCornerShape(IptvRadius.pill))
                    .background(Color(0xFFE4E7EC))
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
            SheetTitle(stringResource(R.string.player_audio_track))

            if (tracks.isEmpty()) {
                TrackRow(
                    title = stringResource(R.string.player_audio_auto),
                    subtitle = null,
                    selected = true,
                    enabled = false,
                    onClick = {}
                )
                HintText(stringResource(R.string.player_audio_unavailable))
                return@Column
            }

            TrackRow(
                title = stringResource(R.string.player_audio_auto),
                subtitle = if (tracks.size > 1) stringResource(R.string.player_audio_auto_desc)
                    else stringResource(R.string.player_single_audio_track),
                selected = autoSelected,
                enabled = tracks.size > 1,
                onClick = onAuto
            )

            if (tracks.size > 1) {
                tracks.forEach { option ->
                    TrackRow(
                        title = option.label,
                        subtitle = option.detail,
                        selected = option.id == state.selectedAudioId,
                        enabled = true,
                        onClick = { onSelect(option) }
                    )
                }
            }
        }
    }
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
            .clickable(enabled = enabled, onClick = onClick)
            .padding(vertical = IptvSpacing.xs),
        verticalAlignment = Alignment.CenterVertically
    ) {
        RadioButton(
            selected = selected,
            onClick = onClick,
            enabled = enabled,
            modifier = Modifier.size(32.dp)
        )
        Spacer(modifier = Modifier.width(IptvSpacing.xs))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyMedium,
                color = (if (selected) MaterialTheme.colorScheme.primary
                else MaterialTheme.colorScheme.onSurface).copy(alpha = contentAlpha)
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
            .clip(RoundedCornerShape(IptvRadius.sm))
            .clickable(onClick = onClick),
        color = MaterialTheme.colorScheme.surfaceVariant,
        shape = RoundedCornerShape(IptvRadius.sm)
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
                        modifier = Modifier.size(24.dp),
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
            androidx.compose.material3.Switch(
                checked = style.outlineEnabled,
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
        containerColor = SurfaceWhite,
        shape = RoundedCornerShape(topStart = IptvRadius.xl, topEnd = IptvRadius.xl),
        dragHandle = {
            Box(
                modifier = Modifier
                    .padding(top = IptvSpacing.md, bottom = IptvSpacing.xs)
                    .size(width = 40.dp, height = 4.dp)
                    .clip(RoundedCornerShape(IptvRadius.pill))
                    .background(Color(0xFFE4E7EC))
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
                color = if (isCurrent) MaterialTheme.colorScheme.primary
                else MaterialTheme.colorScheme.onSurface,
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
                color = MaterialTheme.colorScheme.primary
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ChannelListSheet(
    channels: List<Channel>,
    currentId: Long?,
    onSelect: (Channel) -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = SurfaceWhite,
        shape = RoundedCornerShape(topStart = IptvRadius.xl, topEnd = IptvRadius.xl),
        dragHandle = {
            Box(
                modifier = Modifier
                    .padding(top = IptvSpacing.md, bottom = IptvSpacing.xs)
                    .size(width = 40.dp, height = 4.dp)
                    .clip(RoundedCornerShape(IptvRadius.pill))
                    .background(Color(0xFFE4E7EC))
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
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = stringResource(R.string.player_channel_list),
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.weight(1f)
                )
                IconButton(onClick = onDismiss) {
                    Icon(
                        imageVector = Icons.Filled.Close,
                        contentDescription = stringResource(R.string.action_close),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            LazyColumn(modifier = Modifier.height(400.dp)) {
                items(channels, key = { it.id }) { channel ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onSelect(channel) }
                            .padding(vertical = IptvSpacing.md),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = channel.name,
                            style = MaterialTheme.typography.bodyMedium,
                            color = if (channel.id == currentId) MaterialTheme.colorScheme.primary
                            else MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        if (channel.id == currentId) {
                            Icon(
                                imageVector = Icons.Filled.Check,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun EpgProgramDialog(program: EpgProgram, onDismiss: () -> Unit) {
    androidx.compose.material3.AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(program.title) },
        text = {
            Column {
                Text(
                    text = TimeFormat.shortDateTime(program.startTime) + " - " +
                        TimeFormat.shortDateTime(program.endTime),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.primary
                )
                Spacer(modifier = Modifier.height(IptvSpacing.sm))
                Text(
                    text = program.description ?: stringResource(R.string.unknown),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_close)) }
        }
    )
}
