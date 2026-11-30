package com.iptv.player.feature.player

import android.app.Activity
import android.content.Context
import android.content.pm.ActivityInfo
import android.content.res.Configuration
import android.media.AudioManager
import android.view.WindowManager
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Fullscreen
import androidx.compose.material.icons.filled.FullscreenExit
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.SkipPrevious
import androidx.compose.material.icons.filled.Subtitles
import androidx.compose.material.icons.outlined.LiveTv
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.media3.common.util.UnstableApi
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.CaptionStyleCompat
import androidx.media3.ui.PlayerView
import com.iptv.player.R
import com.iptv.player.core.designsystem.theme.IptvRadius
import com.iptv.player.core.designsystem.theme.IptvSpacing
import com.iptv.player.domain.model.AspectRatioMode
import com.iptv.player.domain.model.SubtitleStyle
import com.iptv.player.feature.channel.ChannelLogo
import com.iptv.player.ui.components.TimeFormat
import kotlinx.coroutines.delay

@androidx.annotation.OptIn(UnstableApi::class)
@Composable
fun PlayerScreen(
    viewModel: PlayerViewModel,
    onBack: () -> Unit
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val exoPlayer by viewModel.exoPlayer.collectAsStateWithLifecycle()
    val settings by viewModel.playerSettings.collectAsStateWithLifecycle()
    val subtitleStyle by viewModel.subtitleStyle.collectAsStateWithLifecycle()

    val context = LocalContext.current
    val activity = context as? Activity
    val configuration = LocalConfiguration.current
    val isLandscape = configuration.orientation == Configuration.ORIENTATION_LANDSCAPE

    val hdrTypes = remember(context) { displayHdrTypes(context) }

    var showControls by remember { mutableStateOf(true) }
    var controlsLocked by remember { mutableStateOf(false) }
    var showInfoSheet by remember { mutableStateOf(false) }
    var showTracksSheet by remember { mutableStateOf(false) }
    var showEpgSheet by remember { mutableStateOf(false) }
    var showChannelList by remember { mutableStateOf(false) }
    var selectedProgram by remember { mutableStateOf<com.iptv.player.domain.model.EpgProgram?>(null) }

    val subtitlePicker = rememberLauncherForSubtitle { uri -> viewModel.importExternalSubtitle(uri) }

    // 自动隐藏控制条
    LaunchedEffect(showControls, state.isPlaying, controlsLocked) {
        if (showControls && state.isPlaying && !controlsLocked) {
            delay(4000)
            showControls = false
        }
    }

    // 横屏时进入沉浸式
    LaunchedEffect(isLandscape, controlsLocked) {
        activity?.let { applyImmersive(it, isLandscape || controlsLocked) }
    }

    val audioManager = remember {
        context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
    }
    var brightness by remember { mutableFloatStateOf(currentBrightness(activity)) }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
            .pointerInput(controlsLocked) {
                detectTapGestures(
                    onTap = {
                        showControls = if (controlsLocked) true else !showControls
                    },
                    onDoubleTap = {
                        if (!controlsLocked) viewModel.togglePlayPause()
                    }
                )
            }
            .pointerInput(controlsLocked, exoPlayer) {
                if (controlsLocked) return@pointerInput
                detectVerticalDragGestures { change, dragAmount ->
                    change.consume()
                    val ratio = -dragAmount / size.height * 2.0f
                    val leftSide = change.position.x < size.width / 2f
                    if (leftSide) {
                        brightness = (brightness + ratio).coerceIn(0.02f, 1f)
                        activity?.window?.let { window ->
                            val params = window.attributes
                            params.screenBrightness = brightness
                            window.attributes = params
                        }
                        showControls = true
                    } else {
                        audioManager?.let { manager ->
                            val max = manager.getStreamMaxVolume(AudioManager.STREAM_MUSIC)
                            val current = manager.getStreamVolume(AudioManager.STREAM_MUSIC)
                            val target = (current + ratio * max).toInt().coerceIn(0, max)
                            if (target != current) {
                                manager.setStreamVolume(AudioManager.STREAM_MUSIC, target, 0)
                            }
                        }
                        showControls = true
                    }
                }
            }
    ) {
        // ===== 视频画面 =====
        AndroidView(
            factory = { ctx ->
                PlayerView(ctx).apply {
                    useController = false
                    setShowBuffering(PlayerView.SHOW_BUFFERING_NEVER)
                    setBackgroundColor(android.graphics.Color.BLACK)
                    resizeMode = when (settings.aspectRatioMode) {
                        AspectRatioMode.FIT -> AspectRatioFrameLayout.RESIZE_MODE_FIT
                        AspectRatioMode.FILL -> AspectRatioFrameLayout.RESIZE_MODE_FILL
                        AspectRatioMode.ZOOM -> AspectRatioFrameLayout.RESIZE_MODE_ZOOM
                    }
                    keepScreenOn = true
                    applySubtitleStyle(this, subtitleStyle)
                }
            },
            update = { view ->
                if (view.player !== exoPlayer) view.player = exoPlayer
                view.resizeMode = when (settings.aspectRatioMode) {
                    AspectRatioMode.FIT -> AspectRatioFrameLayout.RESIZE_MODE_FIT
                    AspectRatioMode.FILL -> AspectRatioFrameLayout.RESIZE_MODE_FILL
                    AspectRatioMode.ZOOM -> AspectRatioFrameLayout.RESIZE_MODE_ZOOM
                }
                applySubtitleStyle(view, subtitleStyle)
            },
            modifier = Modifier.fillMaxSize()
        )

        // ===== 缓冲 / 加载 =====
        if (state.isBuffering && state.errorMessage == null) {
            Column(
                modifier = Modifier.align(Alignment.Center),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                CircularProgressIndicator(color = Color.White, strokeWidth = 3.dp)
                Spacer(modifier = Modifier.height(IptvSpacing.sm))
                Text(
                    text = stringResource(R.string.player_buffering),
                    style = MaterialTheme.typography.bodySmall,
                    color = Color.White
                )
            }
        }

        // ===== 播放错误 =====
        state.errorMessage?.let { error ->
            Surface(
                modifier = Modifier
                    .align(Alignment.Center)
                    .padding(IptvSpacing.xxl),
                shape = RoundedCornerShape(IptvRadius.md),
                color = Color(0xF01A1F2B)
            ) {
                Column(
                    modifier = Modifier.padding(IptvSpacing.xl),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        text = stringResource(R.string.player_error),
                        style = MaterialTheme.typography.titleSmall,
                        color = Color.White
                    )
                    Spacer(modifier = Modifier.height(IptvSpacing.xs))
                    Text(
                        text = stringResource(R.string.player_error_desc),
                        style = MaterialTheme.typography.bodySmall,
                        color = Color(0xFFB8C2D0)
                    )
                    Spacer(modifier = Modifier.height(IptvSpacing.xs))
                    Text(
                        text = error,
                        style = MaterialTheme.typography.labelSmall,
                        color = Color(0xFF8E9BAE)
                    )
                    Spacer(modifier = Modifier.height(IptvSpacing.md))
                    Row(horizontalArrangement = Arrangement.spacedBy(IptvSpacing.sm)) {
                        PlayerTextButton(
                            text = stringResource(R.string.player_reconnect),
                            onClick = viewModel::retry
                        )
                        PlayerTextButton(
                            text = stringResource(R.string.action_back),
                            onClick = onBack
                        )
                    }
                }
            }
        }

        if (showControls && state.errorMessage == null) {
            // ===== 顶部信息栏 =====
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .statusBarsPadding()
                    .background(
                        Brush.verticalGradient(listOf(Color(0xCC000000), Color(0x00000000)))
                    )
                    .padding(horizontal = IptvSpacing.sm, vertical = IptvSpacing.sm),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = onBack) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = stringResource(R.string.action_back),
                        tint = Color.White
                    )
                }
                ChannelLogo(
                    logoUrl = state.channel?.logoUrl,
                    name = state.channel?.name ?: "",
                    size = 32.dp
                )
                Spacer(modifier = Modifier.width(IptvSpacing.sm))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = state.channel?.name ?: stringResource(R.string.player_no_channel),
                        style = MaterialTheme.typography.titleSmall,
                        color = Color.White,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    val sub = state.channel?.groupName ?: state.channel?.sourceName
                    if (!sub.isNullOrBlank()) {
                        Text(
                            text = sub,
                            style = MaterialTheme.typography.labelSmall,
                            color = Color(0xFFB8C2D0),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                IconButton(onClick = { showInfoSheet = true }) {
                    Icon(
                        imageVector = Icons.Filled.Info,
                        contentDescription = stringResource(R.string.player_info),
                        tint = Color.White
                    )
                }
                IconButton(onClick = { showTracksSheet = true }) {
                    Icon(
                        imageVector = Icons.Filled.Subtitles,
                        contentDescription = stringResource(R.string.player_tracks),
                        tint = Color.White
                    )
                }
                IconButton(onClick = {
                    activity?.let { act ->
                        if (isLandscape) {
                            act.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
                        } else {
                            act.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
                        }
                    }
                }) {
                    Icon(
                        imageVector = if (isLandscape) Icons.Filled.FullscreenExit
                        else Icons.Filled.Fullscreen,
                        contentDescription = stringResource(
                            if (isLandscape) R.string.player_exit_fullscreen else R.string.player_fullscreen
                        ),
                        tint = Color.White
                    )
                }
            }

            // ===== 底部控制栏 =====
            Column(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .background(
                        Brush.verticalGradient(listOf(Color(0x00000000), Color(0xCC000000)))
                    )
                    .padding(horizontal = IptvSpacing.lg, vertical = IptvSpacing.lg)
            ) {
                EpgStrip(
                    state = state,
                    onClick = { showEpgSheet = true }
                )

                Spacer(modifier = Modifier.height(IptvSpacing.md))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    IconButton(onClick = viewModel::playPrevious) {
                        Icon(
                            imageVector = Icons.Filled.SkipPrevious,
                            contentDescription = stringResource(R.string.player_prev_channel),
                            tint = Color.White,
                            modifier = Modifier.size(30.dp)
                        )
                    }
                    Box(contentAlignment = Alignment.Center) {
                        IconButton(
                            onClick = viewModel::togglePlayPause,
                            modifier = Modifier
                                .size(56.dp)
                                .clip(CircleShape)
                                .background(Color(0x33FFFFFF))
                        ) {
                            Icon(
                                imageVector = if (state.isPlaying) Icons.Filled.Pause
                                else Icons.Filled.PlayArrow,
                                contentDescription = stringResource(R.string.player_play_pause),
                                tint = Color.White,
                                modifier = Modifier.size(30.dp)
                            )
                        }
                    }
                    IconButton(onClick = viewModel::playNext) {
                        Icon(
                            imageVector = Icons.Filled.SkipNext,
                            contentDescription = stringResource(R.string.player_next_channel),
                            tint = Color.White,
                            modifier = Modifier.size(30.dp)
                        )
                    }
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(IptvSpacing.xs)
                    ) {
                        IconButton(onClick = { showChannelList = true }) {
                            Icon(
                                imageVector = Icons.Outlined.LiveTv,
                                contentDescription = stringResource(R.string.player_channel_list),
                                tint = Color.White
                            )
                        }
                        IconButton(onClick = { controlsLocked = !controlsLocked }) {
                            Icon(
                                imageVector = if (controlsLocked) Icons.Filled.Lock else Icons.Filled.LockOpen,
                                contentDescription = stringResource(
                                    if (controlsLocked) R.string.player_unlock else R.string.player_lock
                                ),
                                tint = Color.White
                            )
                        }
                    }
                }
            }
        }

        // 锁定状态提示
        if (controlsLocked) {
            Row(
                modifier = Modifier
                    .align(Alignment.CenterStart)
                    .padding(start = IptvSpacing.md),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    shape = CircleShape,
                    color = Color(0x66000000),
                    modifier = Modifier
                        .size(36.dp)
                        .clip(CircleShape)
                ) {
                    Icon(
                        imageVector = Icons.Filled.Lock,
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier
                            .padding(8.dp)
                            .size(18.dp)
                    )
                }
            }
        }
    }

    if (showInfoSheet) {
        PlayerInfoSheet(
            state = state,
            hdrTypes = hdrTypes,
            onDismiss = { showInfoSheet = false }
        )
    }

    if (showTracksSheet) {
        PlayerTracksSheet(
            state = state,
            subtitleStyle = subtitleStyle,
            onSelectAudio = viewModel::selectAudio,
            onSelectSubtitle = viewModel::selectSubtitle,
            onDisableSubtitle = viewModel::disableSubtitle,
            onImportSubtitle = { subtitlePicker() },
            onFontSize = viewModel::setSubtitleFontSize,
            onColor = viewModel::setSubtitleColor,
            onOutline = viewModel::setSubtitleOutline,
            onBackgroundAlpha = viewModel::setSubtitleBackgroundAlpha,
            onPosition = viewModel::setSubtitlePosition,
            onDismiss = { showTracksSheet = false }
        )
    }

    if (showEpgSheet) {
        PlayerEpgSheet(state = state, onDismiss = { showEpgSheet = false })
    }

    if (showChannelList) {
        ChannelListSheet(
            channels = state.channelList,
            currentId = state.channel?.id,
            onSelect = { channel ->
                showChannelList = false
                viewModel.openChannel(channel.id)
            },
            onDismiss = { showChannelList = false }
        )
    }

    selectedProgram?.let { program ->
        EpgProgramDialog(program = program, onDismiss = { selectedProgram = null })
    }
}

@Composable
private fun EpgStrip(state: PlayerUiState, onClick: () -> Unit) {
    val program = state.epgNow
    if (program == null) return
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(IptvRadius.sm))
            .padding(0.dp),
        color = Color(0x33000000),
        shape = RoundedCornerShape(IptvRadius.sm)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clickable(onClick = onClick)
                .padding(IptvSpacing.md)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = stringResource(R.string.player_epg_now),
                    style = MaterialTheme.typography.labelSmall,
                    color = Color(0xFF8FB8FF)
                )
                Spacer(modifier = Modifier.width(IptvSpacing.xs))
                Text(
                    text = program.title,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.Medium,
                    color = Color.White,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                Text(
                    text = "${TimeFormat.shortDateTime(program.startTime).substringAfter(' ')} - " +
                        "${TimeFormat.shortDateTime(program.endTime).substringAfter(' ')}",
                    style = MaterialTheme.typography.labelSmall,
                    color = Color(0xFFB8C2D0)
                )
            }
            Spacer(modifier = Modifier.height(IptvSpacing.xs))
            LinearProgressIndicator(
                progress = { TimeFormat.progressOf(program.startTime, program.endTime) },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(2.dp),
                color = Color(0xFF5D9BFF),
                trackColor = Color(0x33FFFFFF)
            )
            val next = state.nextProgram
            if (next != null) {
                Spacer(modifier = Modifier.height(IptvSpacing.xs))
                Text(
                    text = "${stringResource(R.string.player_epg_next)} · ${next.title}",
                    style = MaterialTheme.typography.labelSmall,
                    color = Color(0xFFB8C2D0),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
private fun PlayerTextButton(text: String, onClick: () -> Unit) {
    Surface(
        modifier = Modifier
            .height(38.dp)
            .clip(RoundedCornerShape(IptvRadius.sm))
            .clickable(onClick = onClick),
        color = Color(0x33FFFFFF),
        shape = RoundedCornerShape(IptvRadius.sm)
    ) {
        Box(
            modifier = Modifier.padding(horizontal = IptvSpacing.lg),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = text,
                style = MaterialTheme.typography.labelMedium,
                color = Color.White
            )
        }
    }
}

private fun applySubtitleStyle(view: PlayerView, style: SubtitleStyle) {
    val captionView = view.subtitleView ?: return
    val edgeType = if (style.outlineEnabled) CaptionStyleCompat.EDGE_TYPE_OUTLINE
    else CaptionStyleCompat.EDGE_TYPE_NONE
    val textColor = android.graphics.Color.argb(
        255,
        (style.textColorArgb shr 16 and 0xFF).toInt(),
        (style.textColorArgb shr 8 and 0xFF).toInt(),
        (style.textColorArgb and 0xFF).toInt()
    )
    val backgroundColor = android.graphics.Color.argb(
        (style.backgroundColorAlpha.coerceIn(0f, 1f) * 255).toInt(), 0, 0, 0
    )
    val styleCompat = CaptionStyleCompat(
        textColor,
        android.graphics.Color.TRANSPARENT,
        backgroundColor,
        edgeType,
        android.graphics.Color.BLACK,
        null
    )
    captionView.setStyle(styleCompat)
    captionView.setFixedTextSize(
        android.util.TypedValue.COMPLEX_UNIT_SP,
        style.fontSizeSp.toFloat()
    )
    captionView.setBottomPaddingFraction((1f - style.verticalPosition).coerceIn(0f, 0.6f))
    captionView.setApplyEmbeddedStyles(true)
    captionView.setApplyEmbeddedFontSizes(false)
}

private fun currentBrightness(activity: Activity?): Float {
    val params = activity?.window?.attributes ?: return 0.5f
    return if (params.screenBrightness < 0f) 0.5f else params.screenBrightness
}

private fun applyImmersive(activity: Activity, immersive: Boolean) {
    val window = activity.window ?: return
    val controller = WindowInsetsControllerCompat(window, window.decorView)
    if (immersive) {
        controller.hide(WindowInsetsCompat.Type.systemBars())
        controller.systemBarsBehavior =
            WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
    } else {
        controller.show(WindowInsetsCompat.Type.systemBars())
    }
}

@Composable
private fun rememberLauncherForSubtitle(onPicked: (android.net.Uri) -> Unit): () -> Unit {
    val launcher = androidx.activity.compose.rememberLauncherForActivityResult(
        contract = androidx.activity.result.contract.ActivityResultContracts.OpenDocument()
    ) { uri -> uri?.let(onPicked) }
    return {
        launcher.launch(arrayOf("application/x-subrip", "text/vtt", "text/plain", "*/*"))
    }
}
