package com.iptv.player.feature.player
import android.widget.Toast

import android.app.Activity
import android.content.Context
import android.content.pm.ActivityInfo
import android.content.res.Configuration
import android.media.AudioManager
import android.os.SystemClock
import android.view.SurfaceView
import android.view.WindowManager
import androidx.annotation.OptIn
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Fullscreen
import androidx.compose.material.icons.filled.AspectRatio
import androidx.compose.material.icons.filled.Translate
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Cast
import androidx.compose.material.icons.filled.PlaylistPlay
import androidx.compose.material.icons.filled.Brightness6
import androidx.compose.material.icons.filled.FullscreenExit
import androidx.compose.material.icons.filled.HighQuality
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Replay10
import androidx.compose.material.icons.filled.Forward10
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.VolumeUp
import androidx.compose.material.icons.filled.SkipPrevious
import androidx.compose.material.icons.filled.Subtitles
import androidx.compose.material.icons.filled.SurroundSound
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.MenuBook
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import com.iptv.player.feature.profile.LanguageDropdown
import com.iptv.player.feature.profile.sourceOptions
import com.iptv.player.feature.profile.targetOptions
import com.iptv.player.ui.components.PillTone
import com.iptv.player.ui.components.PillOptionButton
import com.iptv.player.ui.components.PillDialogButton
import com.iptv.player.core.cast.LiveMetadataBuilder
import com.iptv.player.core.cast.DlnaCastManager
import androidx.compose.material3.AlertDialog
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.res.vectorResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.roundToInt
import androidx.core.view.WindowCompat
import com.iptv.player.ui.components.iptvPageGradient
import com.iptv.player.core.designsystem.theme.TransparentCardFill
import com.iptv.player.core.designsystem.theme.TransparentCardBorder
import com.iptv.player.ui.components.cardShadow
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.CaptionStyleCompat
import androidx.media3.ui.PlayerView
import androidx.compose.foundation.Canvas
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.runtime.mutableLongStateOf
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import com.iptv.player.R
import com.iptv.player.core.designsystem.theme.IptvRadius
import com.iptv.player.core.media.HdrFormat
import com.iptv.player.core.util.CatchupResolver
import com.iptv.player.core.util.StreamProbe
import com.iptv.player.core.designsystem.theme.BrandBlue
import com.iptv.player.core.designsystem.theme.BrandBlueDeep
import com.iptv.player.core.designsystem.theme.BrandBlueSoft
import com.iptv.player.core.designsystem.theme.BrandBlueStart
import com.iptv.player.core.designsystem.theme.IptvSpacing
import com.iptv.player.core.designsystem.theme.IptvText
import com.iptv.player.core.designsystem.theme.PlayerAccent
import com.iptv.player.core.designsystem.theme.PlayerStageEnd
import com.iptv.player.core.designsystem.theme.PlayerStageStart
import com.iptv.player.domain.model.AiSubtitleConfig
import com.iptv.player.domain.model.AspectRatioMode
import com.iptv.player.domain.model.DecoderMode
import com.iptv.player.domain.model.EpgProgram
import com.iptv.player.domain.model.SubtitleStyle
import com.iptv.player.feature.channel.ChannelLogo
import com.iptv.player.ui.components.TimeFormat
import com.iptv.player.ui.components.AutoFitText
import com.iptv.player.ui.components.CircleCheckToggle
import kotlinx.coroutines.delay
import kotlin.math.roundToInt
import kotlin.math.abs

/**
 * 播放页布局：
 * - 竖屏：上方视频（16:9）+ 下方 EPG 节目单列表
 * - 横屏：视频全屏，覆盖式控制层，节目单从顶部按钮弹出
 * 三个轨道弹窗全部由 [PlayerUiState] 中的动态列表驱动（来源 Player.Listener.onTracksChanged）。
 */
@OptIn(UnstableApi::class)
@Composable
fun PlayerScreen(
    viewModel: PlayerViewModel,
    onBack: () -> Unit,
    onOpenConfig: () -> Unit = {}
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val exoPlayer by viewModel.exoPlayer.collectAsStateWithLifecycle()
    val settings by viewModel.playerSettings.collectAsStateWithLifecycle()
    val subtitleStyle by viewModel.subtitleStyle.collectAsStateWithLifecycle()
    val playerViewRef = remember { mutableStateOf<PlayerView?>(null) }
    var showAiSubtitleSettings by remember { mutableStateOf(false) }
    var aiSubtitleX by remember {
        mutableFloatStateOf(subtitleStyle.aiSubtitleHorizontalPosition)
    }
    var aiSubtitleY by remember {
        mutableFloatStateOf(subtitleStyle.aiSubtitleVerticalPosition)
    }
    var aiSubtitleWidth by remember {
        mutableFloatStateOf(subtitleStyle.aiSubtitleWidthDp)
    }
    var aiSubtitleHeight by remember {
        mutableFloatStateOf(subtitleStyle.aiSubtitleHeightDp)
    }
    LaunchedEffect(
        subtitleStyle.aiSubtitleHorizontalPosition,
        subtitleStyle.aiSubtitleVerticalPosition,
        subtitleStyle.aiSubtitleWidthDp,
        subtitleStyle.aiSubtitleHeightDp
    ) {
        aiSubtitleX = subtitleStyle.aiSubtitleHorizontalPosition
        aiSubtitleY = subtitleStyle.aiSubtitleVerticalPosition
        aiSubtitleWidth = subtitleStyle.aiSubtitleWidthDp
        aiSubtitleHeight = subtitleStyle.aiSubtitleHeightDp
    }

    val context = LocalContext.current
    val activity = context as? Activity
    val recorder = remember(context.applicationContext) {
        SourceRecorder(context.applicationContext)
    }
    val recording by recorder.recording.collectAsStateWithLifecycle()
    // 回看进度条用：每秒一次的播放位置，单独成流，避免整页每秒重组
    val playbackPosition by viewModel.positionMs.collectAsStateWithLifecycle()
    val recordingStartedAt by recorder.recordingStartedAt.collectAsStateWithLifecycle()
    DisposableEffect(recorder) {
        onDispose {
            recorder.stop()
            recorder.release()
        }
    }
    val showRecordResult: (Boolean, Boolean) -> Unit = { saved, audioOk ->
        val message = when {
            !saved -> R.string.player_capture_failed
            !audioOk -> R.string.player_record_audio_failed
            else -> R.string.player_record_saved
        }
        Toast.makeText(context, message, Toast.LENGTH_SHORT).show()
    }
    val captureVideoFrame: () -> Unit = {
        val surface = playerViewRef.value?.videoSurfaceView as? SurfaceView
        if (surface == null) {
            Toast.makeText(context, R.string.player_capture_failed, Toast.LENGTH_SHORT).show()
        } else {
            PlayerCapture.capture(context, surface) { saved ->
                Toast.makeText(
                    context,
                    if (saved) R.string.player_screenshot_saved else R.string.player_capture_failed,
                    Toast.LENGTH_SHORT
                ).show()
            }
        }
    }
    val toggleRecording: () -> Unit = {
        if (recording) {
            recorder.stop(showRecordResult)
        } else if (recorder.isFinalizing) {
            Toast.makeText(context, R.string.player_record_saving, Toast.LENGTH_SHORT).show()
        } else {
            val surface = playerViewRef.value?.videoSurfaceView as? SurfaceView
            if (surface == null) {
                Toast.makeText(context, R.string.player_capture_failed, Toast.LENGTH_SHORT).show()
            } else {
                val started = recorder.start(
                    view = surface,
                    videoWidth = state.videoInfo?.width ?: 0,
                    videoHeight = state.videoInfo?.height ?: 0,
                    onFinish = showRecordResult
                )
                Toast.makeText(
                    context,
                    if (started) R.string.player_record_started else R.string.player_capture_failed,
                    Toast.LENGTH_SHORT
                ).show()
            }
        }
    }
    val view = LocalView.current
    val configuration = LocalConfiguration.current
    val isLandscape = configuration.orientation == Configuration.ORIENTATION_LANDSCAPE
    // 竖屏页面为淡紫底，状态栏图标用深色；横屏沉浸式沿用视频深色
    SideEffect {
        activity?.let {
            val controller = WindowCompat.getInsetsController(it.window, view)
            controller.isAppearanceLightStatusBars = !isLandscape
            controller.isAppearanceLightNavigationBars = !isLandscape
        }
    }

    var showControls by remember { mutableStateOf(true) }
    // 手势 HUD：亮度 / 音量 / 切台提示
    var hudBrightness by remember { mutableStateOf<Float?>(null) }
    var hudVolume by remember { mutableStateOf<Pair<Int, Int>?>(null) }
    var channelToast by remember { mutableStateOf<String?>(null) }
    var pendingSwitch by remember { mutableStateOf(false) }
    var showSubtitleSheet by remember { mutableStateOf(false) }
    var showLinesSheet by remember { mutableStateOf(false) }
    var showDecoderSheet by remember { mutableStateOf(false) }
    var showQualitySheet by remember { mutableStateOf(false) }
    var showAspectRatioSheet by remember { mutableStateOf(false) }
    var showAudioSheet by remember { mutableStateOf(false) }
    var showChannelList by remember { mutableStateOf(false) }

    // ---------------------------------------------------------- DLNA 投屏状态
    val castManager = remember { DlnaCastManager(context.applicationContext) }
    var castDevices by remember { mutableStateOf<List<DlnaCastManager.DlnaDevice>>(emptyList()) }
    var castScanning by remember { mutableStateOf(false) }
    var showCastSheet by remember { mutableStateOf(false) }
    var castingName by remember { mutableStateOf<String?>(null) }
    var castWarning by remember { mutableStateOf<CastWarning?>(null) }
    var pendingCastDevice by remember { mutableStateOf<DlnaCastManager.DlnaDevice?>(null) }
    var wasPlayingBeforeCast by remember { mutableStateOf(false) }

    // 发现设备就追加到列表（SSDP 会陆续通告）
    castManager.onDeviceFound = { device ->
        castDevices = castDevices.filterNot { it.id == device.id } + device
    }
    castManager.onSearchFinished = { castScanning = false }
    castManager.onError = { message ->
        castScanning = false
        Toast.makeText(context, message, Toast.LENGTH_SHORT).show()
        // 投屏没有真正建立时恢复本机播放，避免点了没反应还没声音
        if (!castManager.isCasting && wasPlayingBeforeCast) exoPlayer?.play()
    }

    // 真正发起投屏：暂停本机播放，避免手机和电视同时出声
    val startDlnaCast: (DlnaCastManager.DlnaDevice) -> Unit = { device ->
        val channel = state.channel
        if (channel != null) {
            val mime = LiveMetadataBuilder.detectMime(channel.streamUrl, state.videoInfo?.mimeType)
            wasPlayingBeforeCast = exoPlayer?.isPlaying == true
            exoPlayer?.pause()
            showCastSheet = false
            castManager.cast(
                target = device,
                url = channel.streamUrl,
                title = channel.name,
                mime = mime,
                onStarted = { castingName = device.name }
            )
        }
    }

    // 选中电视后先做可用性检查，再决定是否直接投或先提示
    LaunchedEffect(pendingCastDevice?.id, state.channel?.id) {
        val device = pendingCastDevice ?: return@LaunchedEffect
        val channel = state.channel ?: return@LaunchedEffect
        pendingCastDevice = null
        // 手机端鉴权头无法带到电视上
        val userAgent = viewModel.sourceUserAgent(channel.sourceId)
        val warnings = buildList {
            if (!LiveMetadataBuilder.isDirectlyReachable(channel.streamUrl)) {
                add(context.getString(R.string.cast_unreachable))
            }
            if (LiveMetadataBuilder.requiresRequestHeaders(userAgent)) {
                add(context.getString(R.string.cast_need_headers))
            }
            val mime = LiveMetadataBuilder.detectMime(channel.streamUrl, state.videoInfo?.mimeType)
            if (LiveMetadataBuilder.isRiskyFormat(mime)) {
                add(context.getString(R.string.cast_format_warning))
            }
        }
        if (warnings.isEmpty()) {
            startDlnaCast(device)
        } else {
            castWarning = CastWarning(device, warnings.joinToString("\n"))
        }
    }

    DisposableEffect(castManager) {
        onDispose {
            // 离开播放页时停掉电视端播放并释放 UPnP 服务、组播锁
            if (castManager.isCasting) castManager.stopCast()
            castManager.release()
        }
    }

    if (showCastSheet) {
        AlertDialog(
            onDismissRequest = { showCastSheet = false },
            title = {
                Text(
                    castingName?.let { context.getString(R.string.cast_casting_to, it) }
                        ?: context.getString(R.string.cast_title)
                )
            },
            text = {
                Column {
                    if (castingName == null) {
                        if (castScanning) {
                            Text(
                                text = context.getString(R.string.cast_searching),
                                style = IptvText.body15,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        } else if (castDevices.isEmpty()) {
                            Text(
                                text = context.getString(R.string.cast_no_device),
                                style = IptvText.body15,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        castDevices.forEach { device ->
                            PillOptionButton(
                                text = device.name,
                                onClick = { pendingCastDevice = device },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 4.dp)
                            )
                        }
                    } else {
                        Text(
                            text = context.getString(R.string.cast_live_no_seek),
                            style = IptvText.caption,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            },
            confirmButton = {
                if (castingName != null) {
                    PillDialogButton(
                        text = context.getString(R.string.cast_stop),
                        onClick = {
                            showCastSheet = false
                            castManager.stopCast {
                                castingName = null
                                if (wasPlayingBeforeCast) exoPlayer?.play()
                            }
                        },
                        tone = PillTone.DANGER
                    )
                } else {
                    PillDialogButton(
                        text = context.getString(R.string.cast_retry),
                        onClick = {
                            castDevices = emptyList()
                            castScanning = true
                            castManager.searchDevices()
                        },
                        tone = PillTone.NEUTRAL
                    )
                }
            },
            dismissButton = {
                PillDialogButton(
                    text = context.getString(R.string.action_cancel),
                    onClick = { showCastSheet = false },
                    tone = PillTone.NEUTRAL
                )
            }
        )
    }

    castWarning?.let { warning ->
        AlertDialog(
            onDismissRequest = { castWarning = null },
            title = { Text(context.getString(R.string.cast_warning_title)) },
            text = { Text(warning.message, style = IptvText.body15, color = MaterialTheme.colorScheme.onSurfaceVariant) },
            confirmButton = {
                PillDialogButton(
                    text = context.getString(R.string.cast_continue),
                    onClick = {
                        castWarning = null
                        startDlnaCast(warning.device)
                    },
                    tone = PillTone.BRAND
                )
            },
            dismissButton = {
                PillDialogButton(
                    text = context.getString(R.string.action_cancel),
                    onClick = { castWarning = null },
                    tone = PillTone.NEUTRAL
                )
            }
        )
    }

    val subtitlePicker = rememberLauncherForSubtitle { uri -> viewModel.importExternalSubtitle(uri) }

    LaunchedEffect(showControls, state.isPlaying) {
        if (showControls && state.isPlaying) {
            delay(4000)
            showControls = false
        }
    }

    LaunchedEffect(isLandscape) {
        activity?.let { applyImmersive(it, isLandscape, lightStatusBar = !isLandscape) }
    }

    // HUD 自动消失
    LaunchedEffect(hudBrightness) {
        if (hudBrightness != null) {
            delay(1000)
            hudBrightness = null
        }
    }
    LaunchedEffect(hudVolume) {
        if (hudVolume != null) {
            delay(1000)
            hudVolume = null
        }
    }

    // 切台后中间弹一下频道名
    LaunchedEffect(state.channel?.id) {
        if (pendingSwitch) {
            val name = state.channel?.name
            if (!name.isNullOrBlank()) {
                channelToast = name
                delay(1600)
                channelToast = null
            }
            pendingSwitch = false
        }
    }

    // 全屏（横屏）时按系统返回：退出全屏回到竖屏播放页；竖屏时才退出播放
    BackHandler(enabled = isLandscape) {
        toggleFullscreen(activity, true)
    }

    val audioManager = remember { context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager }
    var brightness by remember { mutableFloatStateOf(currentBrightness(activity)) }

    val stageModifier = if (isLandscape) {
        Modifier.fillMaxSize()
    } else {
        Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp)
            .aspectRatio(16f / 9f)
    }

    Box(modifier = Modifier.fillMaxSize().playerPageGradient()) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                // 横屏沉浸式不再为状态栏留白，视频真正铺满
                .then(if (isLandscape) Modifier else Modifier.statusBarsPadding())
        ) {
            if (!isLandscape) {
                PlayerTopBar(
                    title = state.channel?.name ?: stringResource(R.string.player_no_channel),
                    onBack = onBack,
                    onCast = {
                        if (castingName != null) {
                            showCastSheet = true
                        } else {
                            castDevices = emptyList()
                            castScanning = true
                            showCastSheet = true
                            castManager.searchDevices()
                        }
                    },
                    onPlaylist = { showChannelList = true }
                )
            }
            Box(
                modifier = stageModifier
                    .background(
                        Brush.linearGradient(listOf(PlayerStageStart, PlayerStageEnd))
                    )
            ) {
                VideoLayer(
                    exoPlayer = exoPlayer,
                    aspectRatioMode = settings.aspectRatioMode,
                    subtitleStyle = subtitleStyle,
                    brightnessProvider = { brightness },
                    onBrightness = { brightness = it },
                    onBrightnessChanged = { hudVolume = null; hudBrightness = it },
                    onVolumeChanged = { value, max -> hudBrightness = null; hudVolume = value to max },
                    onToggleControls = { showControls = !showControls },
                    onTogglePlay = viewModel::togglePlayPause,
                    onSwipePrev = { pendingSwitch = true; viewModel.playPrevious() },
                    onSwipeNext = { pendingSwitch = true; viewModel.playNext() },
                    audioManager = audioManager,
                    activity = activity,
                    onPlayerViewReady = { playerViewRef.value = it }
                )

                // 回看源（节目单里有回看入口）才显示：竖屏在画面底部叠一条时间轴
                // 跟控制条同一套显隐：播放时几秒后自动收起，点画面显示、再点收起
                val showCatchupBar = showControls &&
                    state.catchupAvailable && state.epgPrograms.isNotEmpty()
                if (showCatchupBar) {
                    // 全屏时抬到按钮行上方，避免和「线路/解码…」那一行重叠。
                    EpgTimelineBar(
                        state = state,
                        positionMs = playbackPosition,
                        onSeek = viewModel::seekTimeline,
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .padding(bottom = if (isLandscape) 62.dp else 0.dp)
                    )
                }
                if (showCatchupBar) {
                    SeekNudgeButton(
                        icon = Icons.Filled.Replay10,
                        label = "10s",
                        onClick = { viewModel.skipBy(-10_000L) },
                        modifier = Modifier
                            .align(Alignment.CenterStart)
                            .padding(start = if (isLandscape) 20.dp else 4.dp)
                    )
                    SeekNudgeButton(
                        icon = Icons.Filled.Forward10,
                        label = "10s",
                        onClick = { viewModel.skipBy(10_000L) },
                        modifier = Modifier
                            .align(Alignment.CenterEnd)
                            .padding(end = if (isLandscape) 20.dp else 4.dp)
                    )
                }

                if (state.aiSubtitleEnabled) state.aiSubtitle?.let { line ->
                    AiSubtitleOverlay(
                        line = line,
                        style = subtitleStyle,
                        onLayoutCommit = { x, y, width, height ->
                            aiSubtitleX = x
                            aiSubtitleY = y
                            aiSubtitleWidth = width
                            aiSubtitleHeight = height
                            viewModel.setAiSubtitleHorizontalPosition(x)
                            viewModel.setAiSubtitleVerticalPosition(y)
                            viewModel.setAiSubtitleWidthDp(width)
                            viewModel.setAiSubtitleHeightDp(height)
                        },
                        onSettingsClick = { showAiSubtitleSettings = true },
                        modifier = Modifier.fillMaxSize()
                    )
                }

                state.aiSubtitleStatus?.let { status ->
                    Surface(
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .padding(
                                horizontal = if (isLandscape) 72.dp else 12.dp,
                                vertical = if (isLandscape) 150.dp else 70.dp
                            ),
                        color = Color.Black.copy(alpha = 0.55f),
                        shape = RoundedCornerShape(8.dp)
                    ) {
                        Text(
                            text = status,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                            color = Color.White.copy(alpha = 0.9f),
                            fontSize = 12.sp,
                            textAlign = TextAlign.Center
                        )
                    }
                }

                if (state.channel == null && state.errorMessage == null) {
                    LoadingIndicator(text = stringResource(R.string.player_loading))
                } else if (state.isBuffering && state.errorMessage == null) {
                    LoadingIndicator(text = stringResource(R.string.player_buffering))
                }

                if (state.isSwitchingTrack) {
                    Surface(
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .padding(bottom = 92.dp),
                        color = Color(0xCC000000),
                        shape = RoundedCornerShape(IptvRadius.sm)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = IptvSpacing.md, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(14.dp),
                                color = Color.White,
                                strokeWidth = 2.dp
                            )
                            Spacer(modifier = Modifier.width(IptvSpacing.xs))
                            Text(
                                text = stringResource(R.string.player_switching),
                                style = MaterialTheme.typography.labelSmall,
                                color = Color.White
                            )
                        }
                    }
                }

                state.errorMessage?.let { error ->
                    PlaybackErrorCard(
                        error = error,
                        onRetry = viewModel::retry,
                        onBack = onBack,
                        modifier = Modifier
                            .align(Alignment.Center)
                            .padding(IptvSpacing.xxl)
                    )
                }

                if (showControls && state.errorMessage == null) {
                    if (isLandscape) {
                        PlayerTopOverlay(
                            state = state,
                            onBack = onBack,
                            modifier = Modifier.align(Alignment.TopCenter)
                        )
                        PlayerBottomOverlay(
                            state = state,
                            recording = recording,
                            onLines = { showLinesSheet = true },
                            onDecoder = { showDecoderSheet = true },
                            onAiSubtitle = { viewModel.toggleAiSubtitle() },
                            onAspectRatio = { showAspectRatioSheet = true },
                            onSubtitles = { showSubtitleSheet = true },
                            onQuality = { showQualitySheet = true },
                            onAudio = { showAudioSheet = true },
                            onScreenshot = captureVideoFrame,
                            onToggleRecord = toggleRecording,
                            onToggleFullscreen = { toggleFullscreen(activity, true) },
                            modifier = Modifier.align(Alignment.BottomCenter)
                        )
                    } else {
                        // 竖屏：播放控制单独放在下方卡片里
                    }
                }
            hudBrightness?.let { value ->
                GestureHud(
                    icon = Icons.Filled.Brightness6,
                    label = "${stringResource(R.string.player_brightness)} ${(value * 100).toInt()}%",
                    progress = value,
                    modifier = Modifier.align(Alignment.Center)
                )
            }
            hudVolume?.let { (value, max) ->
                GestureHud(
                    icon = Icons.Filled.VolumeUp,
                    label = "${stringResource(R.string.player_volume)} ${
                        if (max > 0) value * 100 / max else 0
                    }%",
                    progress = if (max > 0) value.toFloat() / max else 0f,
                    modifier = Modifier.align(Alignment.Center)
                )
            }
            channelToast?.let { name ->
                Surface(
                    modifier = Modifier.align(Alignment.Center),
                    color = Color(0xCC000000),
                    shape = RoundedCornerShape(IptvRadius.sm)
                ) {
                    Text(
                        text = name,
                        modifier = Modifier.padding(horizontal = 20.dp, vertical = 10.dp),
                        color = Color.White,
                        fontSize = 18.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
            if (recording) {
                RecordingIndicator(
                    startedAtElapsedRealtime = recordingStartedAt,
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(
                            top = if (isLandscape) 52.dp else 8.dp,
                            end = 12.dp
                        )
                )
            }
            }

            if (!isLandscape) {
                Spacer(modifier = Modifier.height(12.dp))
                PortraitControlBar(
                    state = state,
                    recording = recording,
                    onLines = { showLinesSheet = true },
                    onDecoder = { showDecoderSheet = true },
                    onAiSubtitle = { viewModel.toggleAiSubtitle() },
                    onAspectRatio = { showAspectRatioSheet = true },
                    onSubtitles = { showSubtitleSheet = true },
                    onQuality = { showQualitySheet = true },
                    onAudio = { showAudioSheet = true },
                    onScreenshot = captureVideoFrame,
                    onToggleRecord = toggleRecording,
                    onFullscreen = { toggleFullscreen(activity, false) }
                )
                Spacer(modifier = Modifier.height(10.dp))
                ChannelInfoRow(state = state)
                EpgListPanel(
                    state = state,
                    modifier = Modifier.weight(1f),
                    onOpenConfig = onOpenConfig,
                    onPlayCatchup = viewModel::playCatchup,
                    onBackToLive = viewModel::backToLive
                )
            }
        }

        // 全屏（横屏）右上角：播放列表入口，跟随控制层一起显隐
        if (isLandscape && showControls) {
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(top = 14.dp, end = 16.dp)
                    .size(40.dp)
                    .clip(CircleShape)
                    .background(Color(0x66000000))
                    .border(1.dp, Color(0x33FFFFFF), CircleShape)
                    .clickable { showChannelList = true },
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Filled.PlaylistPlay,
                    contentDescription = stringResource(R.string.player_channel_list),
                    tint = Color.White,
                    modifier = Modifier.size(22.dp)
                )
            }
        }

        // 右侧滑出的播放列表：点一项直接切台
        ChannelListDrawer(
            visible = showChannelList,
            channels = state.channelList,
            currentId = state.channel?.id,
            onSelect = { channel ->
                showChannelList = false
                if (channel.id != state.channel?.id) {
                    pendingSwitch = true
                    viewModel.openChannel(channel.id)
                }
            },
            onDismiss = { showChannelList = false }
        )

        // 抽屉打开时，返回键先关抽屉（优先级高于“退出全屏”）
        BackHandler(enabled = showChannelList) { showChannelList = false }
    }

    if (showSubtitleSheet) {
        SubtitleOptionsSheet(
            state = state,
            subtitleStyle = subtitleStyle,
            onSelect = { viewModel.selectSubtitle(it) },
            onOff = { viewModel.disableSubtitle() },
            onImport = { subtitlePicker() },
            onFontSize = viewModel::setSubtitleFontSize,
            onColor = viewModel::setSubtitleColor,
            onOutline = viewModel::setSubtitleOutline,
            onBackgroundAlpha = viewModel::setSubtitleBackgroundAlpha,
            onPosition = viewModel::setSubtitlePosition,
            onDismiss = { showSubtitleSheet = false },
            fullscreen = isLandscape
        )
    }

    if (showQualitySheet) {
        VideoQualitySheet(
            state = state,
            onAuto = { viewModel.autoVideo() },
            onSelect = { viewModel.selectVideo(it) },
            onDismiss = { showQualitySheet = false },
            fullscreen = isLandscape
        )
    }

    if (showAspectRatioSheet) {
        AspectRatioSheet(
            current = settings.aspectRatioMode,
            onSelect = {
                viewModel.setAspectRatio(it)
                showAspectRatioSheet = false
            },
            onDismiss = { showAspectRatioSheet = false },
            fullscreen = isLandscape
        )
    }

    if (showAudioSheet) {
        AudioTrackSheet(
            state = state,
            onSelect = { viewModel.selectAudio(it) },
            onDismiss = { showAudioSheet = false },
            fullscreen = isLandscape
        )
    }

    if (showLinesSheet) {
        val lines = state.channelLines
        PlayerOptionDialog(
            title = stringResource(R.string.player_switch_line),
            options = lines.mapIndexed { index, line ->
                PickerOption(
                    label = stringResource(R.string.player_line_number, index + 1),
                    detail = if (line.sourceName.isBlank()) {
                        line.url
                    } else {
                        stringResource(R.string.player_line_source, line.sourceName, line.url)
                    },
                    selected = line.channelId == state.currentLineId,
                    onClick = {
                        showLinesSheet = false
                        viewModel.switchLine(line.channelId)
                    }
                )
            },
            onDismiss = { showLinesSheet = false },
            fullscreen = isLandscape
        )
    }

    if (showDecoderSheet) {
        val current = settings.decoderMode
        PlayerOptionDialog(
            title = stringResource(R.string.profile_decoder),
            options = listOf(
                PickerOption(
                    label = stringResource(R.string.profile_decoder_auto),
                    detail = stringResource(R.string.profile_decoder_auto_desc),
                    selected = current == DecoderMode.AUTO,
                    onClick = {
                        showDecoderSheet = false
                        viewModel.setDecoderMode(DecoderMode.AUTO)
                    }
                ),
                PickerOption(
                    label = stringResource(R.string.profile_decoder_hardware),
                    detail = stringResource(R.string.profile_decoder_hardware_desc),
                    selected = current == DecoderMode.HARDWARE,
                    onClick = {
                        showDecoderSheet = false
                        viewModel.setDecoderMode(DecoderMode.HARDWARE)
                    }
                ),
                PickerOption(
                    label = stringResource(R.string.profile_decoder_software),
                    detail = stringResource(R.string.profile_decoder_software_desc),
                    selected = current == DecoderMode.SOFTWARE,
                    onClick = {
                        showDecoderSheet = false
                        viewModel.setDecoderMode(DecoderMode.SOFTWARE)
                    }
                ),
                PickerOption(
                    label = stringResource(R.string.profile_decoder_ffmpeg),
                    detail = stringResource(R.string.profile_decoder_ffmpeg_desc),
                    selected = current == DecoderMode.FFMPEG,
                    onClick = {
                        showDecoderSheet = false
                        viewModel.setDecoderMode(DecoderMode.FFMPEG)
                    }
                )
            ),
            onDismiss = { showDecoderSheet = false },
            fullscreen = isLandscape
        )
    }

    if (showAiSubtitleSettings) {
        var alphaValue by remember { mutableFloatStateOf(subtitleStyle.aiSubtitleAlpha) }
        var scaleValue by remember { mutableFloatStateOf(subtitleStyle.aiSubtitleFontScale) }
        var sourceLanguage by remember(state.aiSubtitleConfig) {
            mutableStateOf(state.aiSubtitleConfig.sourceLanguage.ifEmpty { "auto" })
        }
        var targetLanguage by remember(state.aiSubtitleConfig) {
            mutableStateOf(state.aiSubtitleConfig.targetLanguage.ifEmpty { "en" })
        }
        var bilingual by remember(state.aiSubtitleConfig) {
            mutableStateOf(state.aiSubtitleConfig.bilingual)
        }
        AlertDialog(
            onDismissRequest = { showAiSubtitleSettings = false },
            title = { Text(stringResource(R.string.profile_ai_subtitle_settings)) },
            text = {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 540.dp)
                        .verticalScroll(rememberScrollState())
                ) {
                    Text(
                        text = stringResource(R.string.profile_ai_subtitle_language_settings),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.Bottom
                    ) {
                        LanguageDropdown(
                            label = stringResource(R.string.profile_ai_subtitle_source_language),
                            selected = sourceOptions.firstOrNull { it.code == sourceLanguage }
                                ?: sourceOptions.first(),
                            options = sourceOptions,
                            modifier = Modifier.weight(1f),
                            onSelect = { sourceLanguage = it.code }
                        )
                        Text(
                            text = "→",
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 14.dp),
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        LanguageDropdown(
                            label = stringResource(R.string.profile_ai_subtitle_target_language),
                            selected = targetOptions.firstOrNull { it.code == targetLanguage }
                                ?: targetOptions.first(),
                            options = targetOptions,
                            modifier = Modifier.weight(1f),
                            onSelect = { targetLanguage = it.code }
                        )
                    }

                    Spacer(modifier = Modifier.height(14.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = stringResource(R.string.profile_ai_subtitle_bilingual),
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.Medium
                            )
                            Text(
                                text = stringResource(R.string.profile_ai_subtitle_bilingual_hint),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        CircleCheckToggle(
                            checked = bilingual,
                            contentDescription = stringResource(
                                R.string.profile_ai_subtitle_bilingual
                            ),
                            onCheckedChange = { bilingual = it }
                        )
                    }

                    Spacer(modifier = Modifier.height(16.dp))
                    Text(
                        text = stringResource(R.string.profile_ai_subtitle_alpha),
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.Medium
                    )
                    Slider(
                        value = alphaValue,
                        onValueChange = { alphaValue = it },
                        valueRange = 0.3f..1f
                    )
                    Text(
                        text = "${(alphaValue * 100).roundToInt()}%",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    Spacer(modifier = Modifier.height(14.dp))
                    Text(
                        text = stringResource(R.string.profile_ai_subtitle_size),
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.Medium
                    )
                    Slider(
                        value = scaleValue,
                        onValueChange = { scaleValue = it },
                        valueRange = 0.7f..1.6f
                    )
                    Text(
                        text = "${(subtitleStyle.fontSizeSp * scaleValue).roundToInt()} sp",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = stringResource(R.string.profile_ai_subtitle_position_hint),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            },
            confirmButton = {
                PillDialogButton(
                    text = stringResource(R.string.action_save),
                    tone = PillTone.BRAND,
                    onClick = {
                        viewModel.setAiSubtitleConfig(
                            state.aiSubtitleConfig.copy(
                                sourceLanguage = sourceLanguage,
                                targetLanguage = targetLanguage,
                                bilingual = bilingual
                            )
                        )
                        viewModel.setAiSubtitleAlpha(alphaValue)
                        viewModel.setAiSubtitleFontScale(scaleValue)
                        showAiSubtitleSettings = false
                    }
                )
            },
            dismissButton = {
                PillDialogButton(
                    text = stringResource(R.string.action_cancel),
                    onClick = { showAiSubtitleSettings = false }
                )
            }
        )
    }
}

@OptIn(UnstableApi::class)
@Composable
private fun AiSubtitleOverlay(
    line: AiSubtitleLine,
    style: SubtitleStyle,
    onLayoutCommit: (Float, Float, Float, Float) -> Unit,
    onSettingsClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val density = LocalDensity.current
    var selected by remember { mutableStateOf(false) }
    var centerX by remember { mutableFloatStateOf(style.aiSubtitleHorizontalPosition) }
    var centerY by remember { mutableFloatStateOf(style.aiSubtitleVerticalPosition) }
    var widthDp by remember { mutableFloatStateOf(style.aiSubtitleWidthDp) }
    var heightDp by remember { mutableFloatStateOf(style.aiSubtitleHeightDp) }
    LaunchedEffect(
        style.aiSubtitleHorizontalPosition,
        style.aiSubtitleVerticalPosition,
        style.aiSubtitleWidthDp,
        style.aiSubtitleHeightDp
    ) {
        centerX = style.aiSubtitleHorizontalPosition
        centerY = style.aiSubtitleVerticalPosition
        widthDp = style.aiSubtitleWidthDp
        heightDp = style.aiSubtitleHeightDp
    }
    val fontSize = (style.fontSizeSp * style.aiSubtitleFontScale).coerceIn(10f, 40f)
    val shape = RoundedCornerShape(10.dp)
    val accent = Color(0xFF8FB2FF)

    BoxWithConstraints(modifier = modifier) {
        val containerWidth = maxWidth.value.coerceAtLeast(1f)
        val containerHeight = maxHeight.value.coerceAtLeast(1f)
        LaunchedEffect(containerWidth, containerHeight) {
            if (widthDp > containerWidth) widthDp = containerWidth
            if (heightDp > containerHeight) heightDp = containerHeight
        }
        val width = widthDp.coerceIn(160f.coerceAtMost(containerWidth), containerWidth)
        val height = heightDp.coerceIn(44f.coerceAtMost(containerHeight), containerHeight)
        val widthPx = with(density) { width.dp.toPx() }
        val heightPx = with(density) { height.dp.toPx() }
        val containerWidthPx = with(density) { containerWidth.dp.toPx() }
        val containerHeightPx = with(density) { containerHeight.dp.toPx() }
        val leftPx = (centerX * containerWidthPx - widthPx / 2f)
            .coerceIn(0f, (containerWidthPx - widthPx).coerceAtLeast(0f))
        val topPx = (centerY * containerHeightPx - heightPx / 2f)
            .coerceIn(0f, (containerHeightPx - heightPx).coerceAtLeast(0f))
        fun commitGeometry() {
            val currentWidth = widthDp.coerceIn(160f.coerceAtMost(containerWidth), containerWidth)
            val currentHeight = heightDp.coerceIn(44f.coerceAtMost(containerHeight), containerHeight)
            val currentWidthPx = with(density) { currentWidth.dp.toPx() }
            val currentHeightPx = with(density) { currentHeight.dp.toPx() }
            val currentLeftPx = (centerX * containerWidthPx - currentWidthPx / 2f)
                .coerceIn(0f, (containerWidthPx - currentWidthPx).coerceAtLeast(0f))
            val currentTopPx = (centerY * containerHeightPx - currentHeightPx / 2f)
                .coerceIn(0f, (containerHeightPx - currentHeightPx).coerceAtLeast(0f))
            onLayoutCommit(
                (currentLeftPx + currentWidthPx / 2f) / containerWidthPx,
                (currentTopPx + currentHeightPx / 2f) / containerHeightPx,
                currentWidth,
                currentHeight
            )
        }

        Box(
            modifier = Modifier
                .offset { IntOffset(leftPx.roundToInt(), topPx.roundToInt()) }
                .width(width.dp)
                .height(height.dp)
                .then(
                    if (selected) Modifier.border(2.dp, accent, shape) else Modifier
                )
                .pointerInput(Unit) {
                    detectTapGestures(
                        onTap = { selected = !selected },
                        onDoubleTap = { onSettingsClick() }
                    )
                }
                .pointerInput(containerWidthPx, containerHeightPx) {
                    detectDragGestures(
                        onDragStart = { selected = true },
                        onDragEnd = { commitGeometry() },
                        onDragCancel = { commitGeometry() },
                        onDrag = { change, drag ->
                            change.consume()
                            centerX = (centerX + drag.x / containerWidthPx).coerceIn(0f, 1f)
                            centerY = (centerY + drag.y / containerHeightPx).coerceIn(0f, 1f)
                        }
                    )
                }
        ) {
            Surface(
                modifier = Modifier
                    .fillMaxSize()
                    .alpha(style.aiSubtitleAlpha.coerceIn(0.3f, 1f)),
                color = Color.Black.copy(alpha = style.backgroundColorAlpha.coerceIn(0f, 0.8f)),
                shape = shape
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 14.dp, vertical = 6.dp),
                    verticalArrangement = Arrangement.Center,
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        text = line.original,
                        color = Color.White,
                        fontSize = fontSize.sp,
                        lineHeight = (fontSize + 4).sp,
                        fontWeight = FontWeight.Medium,
                        textAlign = TextAlign.Center,
                        maxLines = 3,
                        overflow = TextOverflow.Ellipsis
                    )
                    line.translations.forEach { translation ->
                        if (translation.text.isBlank()) return@forEach
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = translation.text,
                            color = Color.White.copy(alpha = 0.88f),
                            fontSize = (fontSize - 1).coerceAtLeast(10f).sp,
                            lineHeight = (fontSize + 3).sp,
                            fontWeight = FontWeight.Normal,
                            textAlign = TextAlign.Center,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }

        }

        if (selected) {
            val handlePx = with(density) { 15.dp.toPx() }
            val half = handlePx / 2f
            val rightX = (leftPx + widthPx - half)
                .coerceIn(0f, (containerWidthPx - handlePx).coerceAtLeast(0f))
            val rightY = (topPx + heightPx / 2f - half)
                .coerceIn(0f, (containerHeightPx - handlePx).coerceAtLeast(0f))
            val bottomX = (leftPx + widthPx / 2f - half)
                .coerceIn(0f, (containerWidthPx - handlePx).coerceAtLeast(0f))
            val bottomY = (topPx + heightPx - half)
                .coerceIn(0f, (containerHeightPx - handlePx).coerceAtLeast(0f))
            val cornerX = (leftPx + widthPx - half)
                .coerceIn(0f, (containerWidthPx - handlePx).coerceAtLeast(0f))
            val cornerY = (topPx + heightPx - half)
                .coerceIn(0f, (containerHeightPx - handlePx).coerceAtLeast(0f))
            val gearSizePx = with(density) { 26.dp.toPx() }
            val gearX = (leftPx + widthPx - gearSizePx - with(density) { 4.dp.toPx() })
                .coerceIn(0f, (containerWidthPx - gearSizePx).coerceAtLeast(0f))
            val gearY = (topPx + with(density) { 4.dp.toPx() })
                .coerceIn(0f, (containerHeightPx - gearSizePx).coerceAtLeast(0f))

            Box(
                modifier = Modifier
                    .offset { IntOffset(gearX.roundToInt(), gearY.roundToInt()) }
                    .size(26.dp)
                    .clip(CircleShape)
                    .background(Color.Black.copy(alpha = 0.66f))
                    .border(1.dp, Color.White.copy(alpha = 0.38f), CircleShape)
                    .clickable(onClick = onSettingsClick),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Filled.Settings,
                    contentDescription = stringResource(R.string.profile_ai_subtitle_settings),
                    tint = Color.White,
                    modifier = Modifier.size(14.dp)
                )
            }
            SubtitleResizeHandle(
                modifier = Modifier.offset { IntOffset(rightX.roundToInt(), rightY.roundToInt()) },
                onDrag = { dx, _ ->
                    widthDp = (widthDp + dx / density.density)
                        .coerceIn(160f.coerceAtMost(containerWidth), containerWidth)
                },
                onEnd = { commitGeometry() }
            )
            SubtitleResizeHandle(
                modifier = Modifier.offset { IntOffset(bottomX.roundToInt(), bottomY.roundToInt()) },
                onDrag = { _, dy ->
                    heightDp = (heightDp + dy / density.density)
                        .coerceIn(44f.coerceAtMost(containerHeight), containerHeight)
                },
                onEnd = { commitGeometry() }
            )
            SubtitleResizeHandle(
                modifier = Modifier.offset { IntOffset(cornerX.roundToInt(), cornerY.roundToInt()) },
                onDrag = { dx, dy ->
                    widthDp = (widthDp + dx / density.density)
                        .coerceIn(160f.coerceAtMost(containerWidth), containerWidth)
                    heightDp = (heightDp + dy / density.density)
                        .coerceIn(44f.coerceAtMost(containerHeight), containerHeight)
                },
                onEnd = { commitGeometry() }
            )
        }
    }
}

@Composable
private fun SubtitleResizeHandle(
    modifier: Modifier,
    onDrag: (Float, Float) -> Unit,
    onEnd: () -> Unit
) {
    val currentOnDrag by rememberUpdatedState(onDrag)
    val currentOnEnd by rememberUpdatedState(onEnd)
    Box(
        modifier = modifier
            .size(15.dp)
            .clip(CircleShape)
            .background(Color.White)
            .border(1.dp, Color(0xFF8FB2FF), CircleShape)
            .pointerInput(Unit) {
                detectDragGestures(
                    onDragEnd = { currentOnEnd() },
                    onDragCancel = { currentOnEnd() },
                    onDrag = { change, drag ->
                        change.consume()
                        currentOnDrag(drag.x, drag.y)
                    }
                )
            }
    )
}

@Composable
private fun VideoLayer(
    exoPlayer: ExoPlayer?,
    aspectRatioMode: AspectRatioMode,
    subtitleStyle: SubtitleStyle,
    brightnessProvider: () -> Float,
    onBrightness: (Float) -> Unit,
    onBrightnessChanged: (Float) -> Unit,
    onVolumeChanged: (Int, Int) -> Unit,
    onToggleControls: () -> Unit,
    onTogglePlay: () -> Unit,
    onSwipePrev: () -> Unit,
    onSwipeNext: () -> Unit,
    audioManager: AudioManager?,
    activity: Activity?,
    onPlayerViewReady: (PlayerView) -> Unit
) {
    BoxWithConstraints(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.Center
    ) {
        val ratio = aspectRatioMode.fixedRatio
        val useHeight = ratio != null && maxWidth.value / maxHeight.value > ratio
        val targetWidth = when {
            ratio == null -> maxWidth
            useHeight -> (maxHeight.value * ratio).dp
            else -> maxWidth
        }
        val targetHeight = when {
            ratio == null -> maxHeight
            useHeight -> maxHeight
            else -> (maxWidth.value / ratio).dp
        }
        AndroidView(
        factory = { ctx ->
            PlayerView(ctx).apply {
                useController = false
                setShowBuffering(PlayerView.SHOW_BUFFERING_NEVER)
                setBackgroundColor(android.graphics.Color.BLACK)
                keepScreenOn = true
                resizeMode = aspectRatioMode.toResizeMode()
                applySubtitleStyle(this, subtitleStyle)
                onPlayerViewReady(this)
            }
        },
        update = { view ->
            if (view.player !== exoPlayer) view.player = exoPlayer
            view.resizeMode = aspectRatioMode.toResizeMode()
            applySubtitleStyle(view, subtitleStyle)
        },
        modifier = Modifier
            .width(targetWidth)
            .height(targetHeight)
            .pointerInput(Unit) {
                detectTapGestures(
                    onTap = { onToggleControls() },
                    onDoubleTap = { onTogglePlay() }
                )
            }
            // 手势：左右滑动切频道；左半屏上下滑动调亮度；右半屏上下滑动调音量（竖屏与横屏一致）
            .pointerInput(Unit) {
                var horizontal = false
                var decided = false
                var totalX = 0f
                var totalY = 0f
                var startBrightness = brightnessProvider()
                var startVolume = 0
                var maxVolume = 0
                detectDragGestures(
                    onDragStart = {
                        decided = false
                        horizontal = false
                        totalX = 0f
                        totalY = 0f
                        startBrightness = brightnessProvider()
                        audioManager?.let { manager ->
                            maxVolume = manager.getStreamMaxVolume(AudioManager.STREAM_MUSIC)
                            startVolume = manager.getStreamVolume(AudioManager.STREAM_MUSIC)
                        }
                    },
                    onDrag = { change, dragAmount ->
                        if (!decided) {
                            if (abs(dragAmount.x) > abs(dragAmount.y)) {
                                horizontal = true
                                decided = true
                            } else if (abs(dragAmount.y) > 2f) {
                                horizontal = false
                                decided = true
                            }
                        }
                        change.consume()
                        if (horizontal) {
                            totalX += dragAmount.x
                        } else {
                            totalY += dragAmount.y
                            val factor = (-totalY / size.height) * 1.6f
                            val leftSide = change.position.x < size.width / 2f
                            if (leftSide) {
                                val target = (startBrightness + factor).coerceIn(0.02f, 1f)
                                onBrightness(target)
                                onBrightnessChanged(target)
                                activity?.window?.let { window ->
                                    val params = window.attributes
                                    params.screenBrightness = target
                                    window.attributes = params
                                }
                            } else {
                                audioManager?.let { manager ->
                                    val target = (startVolume + factor * maxVolume)
                                        .toInt()
                                        .coerceIn(0, maxVolume)
                                    if (target != manager.getStreamVolume(AudioManager.STREAM_MUSIC)) {
                                        manager.setStreamVolume(AudioManager.STREAM_MUSIC, target, 0)
                                    }
                                    onVolumeChanged(target, maxVolume)
                                }
                            }
                        }
                    },
                    onDragEnd = {
                        if (horizontal) {
                            val threshold = 56.dp.toPx()
                            when {
                                totalX <= -threshold -> onSwipePrev()
                                totalX >= threshold -> onSwipeNext()
                            }
                        }
                        decided = false
                    },
                    onDragCancel = {
                        decided = false
                    }
                )
            }
        )
    }
}

@Composable
private fun PlayerTopBar(
    title: String,
    onBack: () -> Unit,
    onCast: () -> Unit,
    onPlaylist: () -> Unit
) {
    // 用 Box 叠放而不是 Row 排布：左右按钮数量不同（1 个返回 vs 2 个图标），
    // 用 weight 分剩余空间会让标题整体偏左，这里让标题相对整屏居中。
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 8.dp, vertical = 4.dp)
    ) {
        Text(
            text = title,
            style = IptvText.cardTitle.copy(fontWeight = FontWeight.SemiBold),
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center,
            // 左右对称留白，避让两侧按钮，同时保持中心点就是屏幕中心
            modifier = Modifier
                .align(Alignment.Center)
                .fillMaxWidth()
                .padding(horizontal = 48.dp)
        )
        Box(
            modifier = Modifier
                .align(Alignment.CenterStart)
                .size(40.dp)
                .clip(CircleShape)
                .clickable(onClick = onBack),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                contentDescription = stringResource(R.string.action_back),
                tint = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.size(22.dp)
            )
        }
        Row(modifier = Modifier.align(Alignment.CenterEnd)) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(CircleShape)
                    .clickable(onClick = onCast),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Filled.Cast,
                    contentDescription = "投屏",
                    tint = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.size(22.dp)
                )
            }
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(CircleShape)
                    .clickable(onClick = onPlaylist),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Filled.PlaylistPlay,
                    contentDescription = stringResource(R.string.player_channel_list),
                    tint = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.size(22.dp)
                )
            }
        }
    }
}

@Composable
private fun RecordingIndicator(
    startedAtElapsedRealtime: Long,
    modifier: Modifier = Modifier
) {
    var elapsedSeconds by remember { mutableStateOf(0L) }
    LaunchedEffect(startedAtElapsedRealtime) {
        if (startedAtElapsedRealtime <= 0L) {
            elapsedSeconds = 0L
            return@LaunchedEffect
        }
        while (true) {
            elapsedSeconds = ((SystemClock.elapsedRealtime() - startedAtElapsedRealtime) / 1000L)
                .coerceAtLeast(0L)
            delay(500)
        }
    }
    val minutes = elapsedSeconds / 60
    val seconds = (elapsedSeconds % 60).toInt()
    Surface(
        modifier = modifier,
        color = Color(0xB3000000),
        shape = RoundedCornerShape(8.dp)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = stringResource(R.string.player_recording_indicator),
                color = Color(0xFFFF3B30),
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = stringResource(
                    R.string.player_recording_elapsed,
                    minutes,
                    seconds
                ),
                color = Color.White,
                fontSize = 12.sp,
                fontWeight = FontWeight.Medium
            )
        }
    }
}

@Composable
private fun PortraitStageBar(
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .background(Brush.verticalGradient(listOf(Color(0x99000000), Color(0x00000000))))
            .padding(horizontal = 6.dp, vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        IconButton(onClick = onBack, modifier = Modifier.size(38.dp)) {
            Icon(
                imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                contentDescription = stringResource(R.string.action_back),
                tint = Color.White,
                modifier = Modifier.size(20.dp)
            )
        }
        Spacer(modifier = Modifier.weight(1f))
    }
}

/** 竖屏播放控制条：只保留功能键（播放/暂停由左下角悬浮键负责）。 */
@Composable
private fun PortraitControlBar(
    state: PlayerUiState,
    recording: Boolean,
    onLines: () -> Unit,
    onDecoder: () -> Unit,
    onAiSubtitle: () -> Unit,
    onAspectRatio: () -> Unit,
    onSubtitles: () -> Unit,
    onQuality: () -> Unit,
    onAudio: () -> Unit,
    onScreenshot: () -> Unit,
    onToggleRecord: () -> Unit,
    onFullscreen: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp)
            .cardShadow(RoundedCornerShape(0.dp))
            .clip(RoundedCornerShape(0.dp))
            .background(TransparentCardFill)
            .border(
                1.dp,
                TransparentCardBorder,
                RoundedCornerShape(0.dp)
            )
            .padding(horizontal = 6.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        PortraitFunction(
            icon = ImageVector.vectorResource(R.drawable.ic_player_lines),
            label = stringResource(R.string.player_lines),
            onClick = onLines,
            enabled = state.channelLines.size > 1,
            modifier = Modifier.weight(1f)
        )
        PortraitFunction(
            icon = ImageVector.vectorResource(R.drawable.ic_player_decoder),
            label = stringResource(R.string.player_decoder),
            onClick = onDecoder,
            modifier = Modifier.weight(1f)
        )
        PortraitFunction(
            icon = Icons.Filled.Translate,
            label = stringResource(R.string.player_ai_subtitle),
            onClick = onAiSubtitle,
            active = state.aiSubtitleEnabled,
            stateful = true,
            modifier = Modifier.weight(1f)
        )
        PortraitFunction(
            icon = Icons.Filled.AspectRatio,
            label = stringResource(R.string.player_aspect_ratio),
            onClick = onAspectRatio,
            modifier = Modifier.weight(1f)
        )
        PortraitFunction(
            icon = Icons.Filled.Subtitles,
            label = stringResource(R.string.player_subtitle_track),
            onClick = onSubtitles,
            enabled = state.subtitleTracks.isNotEmpty(),
            modifier = Modifier.weight(1f)
        )
        PortraitFunction(
            icon = Icons.Filled.HighQuality,
            label = stringResource(R.string.player_quality),
            onClick = onQuality,
            enabled = state.videoTracks.size > 1,
            modifier = Modifier.weight(1f)
        )
        PortraitFunction(
            icon = Icons.Filled.SurroundSound,
            label = stringResource(R.string.player_audio_track),
            onClick = onAudio,
            enabled = state.audioTracks.size > 1,
            modifier = Modifier.weight(1f)
        )
        PortraitFunction(
            icon = ImageVector.vectorResource(R.drawable.ic_player_screenshot),
            label = stringResource(R.string.player_screenshot),
            onClick = onScreenshot,
            modifier = Modifier.weight(1f)
        )
        PortraitFunction(
            icon = ImageVector.vectorResource(
                if (recording) R.drawable.ic_player_stop else R.drawable.ic_player_record
            ),
            label = stringResource(
                if (recording) R.string.player_record_stop else R.string.player_record
            ),
            onClick = onToggleRecord,
            active = recording,
            activeColor = Color(0xFFFF6B78),
            modifier = Modifier.weight(1f)
        )
        PortraitFunction(
            icon = Icons.Filled.Fullscreen,
            label = stringResource(R.string.player_fullscreen),
            onClick = onFullscreen,
            modifier = Modifier.weight(1f)
        )
    }
}

@Composable
private fun PortraitFunction(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    active: Boolean = false,
    stateful: Boolean = false,
    activeColor: Color = Color.White
) {
    // 录制备注：不传 stateful，未录制时也保持可用白色；录制中换成激活色
    val controlColor = when {
        !enabled -> Color.White.copy(alpha = 0.32f)
        stateful && !active -> Color.White.copy(alpha = 0.32f)
        active -> activeColor
        else -> Color.White
    }
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(10.dp))
            .clickable(enabled = enabled, onClick = onClick)
            .padding(vertical = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Icon(
            imageVector = icon,
            contentDescription = label,
            tint = controlColor,
            modifier = Modifier.size(18.dp)
        )
        Spacer(modifier = Modifier.height(3.dp))
        Text(
            text = label,
            modifier = Modifier.fillMaxWidth(),
            fontSize = 10.sp,
            lineHeight = 12.sp,
            fontWeight = FontWeight.Medium,
            color = controlColor,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center
        )
    }
}

@Composable
private fun PortraitIconAction(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    description: String,
    onClick: () -> Unit,
    enabled: Boolean = true
) {
    Box(
        modifier = Modifier
            .size(36.dp)
            .clip(RoundedCornerShape(IptvRadius.tile))
            .clickable(enabled = enabled, onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = description,
            tint = if (enabled) playerAccentColor() else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.35f),
            modifier = Modifier.size(21.dp)
        )
    }
}

/** 手势提示：亮度 / 音量数值 + 进度条，1 秒后自动隐藏 */
@Composable
private fun GestureHud(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    progress: Float,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        color = Color(0xCC000000),
        shape = RoundedCornerShape(IptvRadius.sm)
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 18.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = label,
                    color = Color.White,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Medium
                )
            }
            Box(
                modifier = Modifier
                    .width(132.dp)
                    .height(4.dp)
                    .clip(RoundedCornerShape(2.dp))
                    .background(Color(0x33FFFFFF))
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(progress.coerceIn(0f, 1f))
                        .height(4.dp)
                        .clip(RoundedCornerShape(2.dp))
                        .background(Color.White)
                )
            }
        }
    }
}

private val AspectRatioMode.fixedRatio: Float?
    get() = when (this) {
        AspectRatioMode.RATIO_16_9 -> 16f / 9f
        AspectRatioMode.RATIO_4_3 -> 4f / 3f
        AspectRatioMode.CINEMA -> 2.35f
        else -> null
    }

private fun AspectRatioMode.toResizeMode(): Int = when (this) {
    // 默认保留片源比例，只做完整显示
    AspectRatioMode.FIT -> AspectRatioFrameLayout.RESIZE_MODE_FIT
    // 16:9 / 4:3 / 电影：把视频画面本身拉伸到目标比例，而不是只缩放播放器外框
    AspectRatioMode.RATIO_16_9,
    AspectRatioMode.RATIO_4_3,
    AspectRatioMode.CINEMA -> AspectRatioFrameLayout.RESIZE_MODE_FILL
    AspectRatioMode.FILL -> AspectRatioFrameLayout.RESIZE_MODE_FILL
    AspectRatioMode.ZOOM -> AspectRatioFrameLayout.RESIZE_MODE_ZOOM
}

@Composable
private fun PlayerTopOverlay(
    state: PlayerUiState,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .background(Brush.verticalGradient(listOf(Color(0xCC000000), Color(0x00000000))))
            .padding(horizontal = IptvSpacing.xs, vertical = IptvSpacing.xs),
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
            size = 42.dp
        )
        Spacer(modifier = Modifier.width(IptvSpacing.sm))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = state.channel?.name ?: stringResource(R.string.player_no_channel),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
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
    }
}

/**
 * 全屏底部控制条：只保留功能入口（线路 / 解码 / 轨道 / 画面比例 / 截屏 / 录制 / 全屏）。
 * 播放与暂停交给画面左下角悬浮键，双击画面同样可切换。
 */

/** 时间轴上的一个节目片段（已按窗口裁剪） */
private data class TimelineSegment(val start: Long, val end: Long, val title: String)

private fun formatClock(millis: Long): String =
    SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date(millis))

/** 进度条上方的「22:00 12/06」：时刻 + 日期，和节目单里的时间口径一致 */
private fun formatClockDate(millis: Long): String =
    SimpleDateFormat("HH:mm MM/dd", Locale.getDefault()).format(Date(millis))

/**
 * 播放时间轴（参考主流 IPTV 播放器：节目信息在轨道上方，轨道横贯整宽）。
 *
 * - 看直播：窗口是当天 00:00-24:00，指针跟着真实时间走；
 * - 看回看：窗口固定为整期节目，指针 = 流起点 + 播放位置。
 *
 * 拖动松手后把落点交给 [onSeek]，由上层按目标时刻重新拼 playseek 地址起播；
 * 这里不使用 seek——运营商时移流是 live window，seek 会被拉回直播边缘。
 */
@Composable
private fun EpgTimelineBar(
    state: PlayerUiState,
    positionMs: Long,
    onSeek: (Long) -> Unit,
    modifier: Modifier = Modifier
) {
    if (!state.catchupAvailable) return

    var nowMs by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) {
        while (true) {
            delay(1_000L)
            nowMs = System.currentTimeMillis()
        }
    }

    val catchup = state.catchupProgram
    // 节目单数据是当天的，但进度条只画「正在播的这一档」：
    // 直播时用当前节目区间，回看时用当前回看节目区间。铺满 24 小时会让指针几乎不动，
    // 也没法精细拖动——跨节目跳转走下方节目单的回看入口即可。
    // 用节目表按「当前时刻」自行判断正在播哪档，而不是依赖 epgNow：
    // epgNow 只在节目单刷新时更新，跨节目后可能还停在上一个节目上
    val liveProgram = state.epgPrograms.firstOrNull {
        it.startTime <= nowMs && it.endTime > nowMs
    } ?: state.epgNow
    if (catchup == null && liveProgram == null) return

    val windowStart: Long
    val windowEnd: Long
    if (catchup != null) {
        windowStart = state.catchupWindowStart ?: catchup.startTime
        windowEnd = state.catchupWindowEnd ?: catchup.endTime
    } else {
        val program = liveProgram ?: return
        windowStart = program.startTime
        windowEnd = program.endTime
    }
    if (windowEnd <= windowStart) return
    val span = (windowEnd - windowStart).toFloat()

    val streamStart = if (catchup != null) (state.catchupStreamStart ?: windowStart) else nowMs
    val playhead = (if (catchup != null) streamStart + positionMs else nowMs)
        .coerceIn(windowStart, windowEnd)

    var dragging by remember { mutableStateOf(false) }
    var dragTime by remember { mutableLongStateOf(0L) }
    val shownTime = if (dragging) dragTime else playhead

    val segments = remember(state.epgPrograms, windowStart, windowEnd) {
        state.epgPrograms.mapNotNull { program ->
            val segmentStart = maxOf(program.startTime, windowStart)
            val segmentEnd = minOf(program.endTime, windowEnd)
            if (segmentEnd <= segmentStart) null
            else TimelineSegment(segmentStart, segmentEnd, program.title)
        }
    }

    val programs = state.epgPrograms.sortedBy { it.startTime }
    // 拖动时按落点时间找节目；不拖动时回看用当前节目、直播用正在播的节目
    val currentProgram = if (dragging) {
        programs.firstOrNull { it.startTime <= shownTime && it.endTime > shownTime }
    } else if (catchup != null) {
        catchup
    } else {
        programs.firstOrNull { it.startTime <= nowMs && it.endTime > nowMs }
    } ?: catchup

    val nextProgram = currentProgram?.let { current ->
        programs.firstOrNull { it.startTime >= current.endTime }
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(
                Brush.verticalGradient(
                    listOf(Color(0x00000000), Color(0x99000000), Color(0xD9000000))
                )
            )
            .padding(start = 10.dp, end = 10.dp, top = 10.dp, bottom = 6.dp)
    ) {
        Row(verticalAlignment = Alignment.Bottom) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = formatClockDate(shownTime),
                    color = Color.White,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1
                )
                Text(
                    text = currentProgram?.title.orEmpty(),
                    color = Color.White.copy(alpha = 0.82f),
                    fontSize = 11.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Spacer(modifier = Modifier.width(12.dp))
            if (nextProgram != null) {
                Column(horizontalAlignment = Alignment.End) {
                    Text(
                        text = formatClockDate(nextProgram.startTime),
                        color = Color.White.copy(alpha = 0.9f),
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1
                    )
                    Text(
                        text = nextProgram.title,
                        color = Color.White.copy(alpha = 0.7f),
                        fontSize = 11.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
        Spacer(modifier = Modifier.height(4.dp))
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(20.dp)
                .pointerInput(windowStart, windowEnd) {
                    val width = size.width.toFloat().coerceAtLeast(1f)
                    detectHorizontalDragGestures(
                        onDragStart = { offset ->
                            dragging = true
                            val fraction = (offset.x / width).coerceIn(0f, 1f)
                            dragTime = windowStart + (fraction * span).toLong()
                        },
                        onDragEnd = {
                            if (dragging) onSeek(dragTime)
                            dragging = false
                        },
                        onDragCancel = { dragging = false }
                    ) { change, _ ->
                        change.consume()
                        val fraction = (change.position.x / width).coerceIn(0f, 1f)
                        dragTime = windowStart + (fraction * span).toLong()
                    }
                }
                .pointerInput(windowStart, windowEnd) {
                    detectTapGestures { offset ->
                        val width = size.width.toFloat().coerceAtLeast(1f)
                        val fraction = (offset.x / width).coerceIn(0f, 1f)
                        onSeek(windowStart + (fraction * span).toLong())
                    }
                }
        ) {
            val trackHeight = 3.dp.toPx()
            val trackTop = (size.height - trackHeight) / 2f
            val radius = CornerRadius(trackHeight / 2f, trackHeight / 2f)
            val playheadFraction = ((shownTime - windowStart).toFloat() / span).coerceIn(0f, 1f)

            drawRoundRect(
                color = Color.White.copy(alpha = 0.28f),
                topLeft = Offset(0f, trackTop),
                size = Size(size.width, trackHeight),
                cornerRadius = radius
            )
            // 已播出的部分用红色，和参考图一致
            drawRoundRect(
                color = Color(0xFFE53935),
                topLeft = Offset(0f, trackTop),
                size = Size(size.width * playheadFraction, trackHeight),
                cornerRadius = radius
            )
            // 节目分界刻度
            segments.drop(1).forEach { segment ->
                val x = ((segment.start - windowStart).toFloat() / span) * size.width
                drawRoundRect(
                    color = Color.White.copy(alpha = 0.75f),
                    topLeft = Offset(x - 0.5.dp.toPx(), trackTop),
                    size = Size(1.dp.toPx(), trackHeight),
                    cornerRadius = CornerRadius(0.5.dp.toPx(), 0.5.dp.toPx())
                )
            }
            val pointerX = (size.width * playheadFraction).coerceIn(0f, size.width)
            drawCircle(
                color = Color.White,
                radius = 5.dp.toPx(),
                center = Offset(pointerX, trackTop + trackHeight / 2f)
            )
        }
    }
}

/** 左右两侧的快退 / 快进按钮（±10 秒），只在源支持回看时出现 */
@Composable
private fun SeekNudgeButton(
    icon: ImageVector,
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .size(50.dp)
            .clip(CircleShape)
            .background(Color(0x59000000))
            .clickable(onClick = onClick),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = label,
            tint = Color.White,
            modifier = Modifier.size(22.dp)
        )
        Text(
            text = label,
            color = Color.White.copy(alpha = 0.85f),
            fontSize = 9.sp,
            lineHeight = 10.sp
        )
    }
}

@Composable
private fun PlayerBottomOverlay(
    state: PlayerUiState,
    recording: Boolean,
    onLines: () -> Unit,
    onDecoder: () -> Unit,
    onAiSubtitle: () -> Unit,
    onAspectRatio: () -> Unit,
    onSubtitles: () -> Unit,
    onQuality: () -> Unit,
    onAudio: () -> Unit,
    onScreenshot: () -> Unit,
    onToggleRecord: () -> Unit,
    onToggleFullscreen: () -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .background(Brush.verticalGradient(listOf(Color(0x00000000), Color(0xCC000000))))
            .padding(horizontal = IptvSpacing.sm, vertical = IptvSpacing.xs),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Spacer(modifier = Modifier.weight(1f))
        Row(horizontalArrangement = Arrangement.spacedBy(IptvSpacing.xxs)) {
            TrackButton(
                icon = ImageVector.vectorResource(R.drawable.ic_player_lines),
                label = stringResource(R.string.player_lines),
                available = state.channelLines.size > 1,
                onClick = onLines
            )
            TrackButton(
                icon = ImageVector.vectorResource(R.drawable.ic_player_decoder),
                label = stringResource(R.string.player_decoder),
                available = true,
                onClick = onDecoder
            )
            TrackButton(
                icon = Icons.Filled.Translate,
                label = stringResource(R.string.player_ai_subtitle),
                available = true,
                active = state.aiSubtitleEnabled,
                stateful = true,
                onClick = onAiSubtitle
            )
            TrackButton(
                icon = Icons.Filled.AspectRatio,
                label = stringResource(R.string.player_aspect_ratio),
                available = true,
                onClick = onAspectRatio
            )
            TrackButton(
                icon = Icons.Filled.Subtitles,
                label = stringResource(R.string.player_subtitle_track),
                available = state.subtitleTracks.isNotEmpty(),
                onClick = onSubtitles
            )
            TrackButton(
                icon = Icons.Filled.HighQuality,
                label = stringResource(R.string.player_quality),
                available = state.videoTracks.size > 1,
                onClick = onQuality
            )
            TrackButton(
                icon = Icons.Filled.SurroundSound,
                label = stringResource(R.string.player_audio_track),
                available = state.audioTracks.size > 1,
                onClick = onAudio
            )
            TrackButton(
                icon = ImageVector.vectorResource(R.drawable.ic_player_screenshot),
                label = stringResource(R.string.player_screenshot),
                available = true,
                onClick = onScreenshot
            )
            TrackButton(
                icon = ImageVector.vectorResource(
                    if (recording) R.drawable.ic_player_stop else R.drawable.ic_player_record
                ),
                label = stringResource(
                    if (recording) R.string.player_record_stop else R.string.player_record
                ),
                available = true,
                active = recording,
                activeColor = Color(0xFFFF6B78),
                onClick = onToggleRecord
            )
            TrackButton(
                icon = Icons.Filled.FullscreenExit,
                label = stringResource(R.string.player_exit_fullscreen),
                available = true,
                onClick = onToggleFullscreen
            )
        }
    }
}

@Composable
private fun TransportButton(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    description: String,
    onClick: () -> Unit,
    highlighted: Boolean = false
) {
    Box(
        modifier = Modifier
            .size(if (highlighted) 34.dp else 40.dp)
            .clip(if (highlighted) CircleShape else RoundedCornerShape(10.dp))
            .background(if (highlighted) Color.White else Color.Transparent)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = description,
            tint = if (highlighted) Color(0xFF07090E) else Color.White,
            modifier = Modifier.size(if (highlighted) 18.dp else 22.dp)
        )
    }
}

@Composable
private fun TrackButton(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    available: Boolean,
    onClick: () -> Unit,
    active: Boolean = false,
    stateful: Boolean = false,
    activeColor: Color = Color.White
) {
    val lit = available && (!stateful || active)
    val controlColor = when {
        !lit -> Color.White.copy(alpha = 0.32f)
        active -> activeColor
        else -> Color.White
    }
    // 没有可切换轨道时置灰且不响应点击（和竖屏口径一致）
    Column(
        modifier = Modifier
            .clip(RoundedCornerShape(IptvRadius.sm))
            .clickable(enabled = available, onClick = onClick)
            .padding(horizontal = 6.dp, vertical = 2.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Icon(
            imageVector = icon,
            contentDescription = label,
            tint = controlColor,
            modifier = Modifier.size(20.dp)
        )
        Text(
            text = label,
            fontSize = 10.sp,
            lineHeight = 12.sp,
            fontWeight = FontWeight.Medium,
            color = controlColor,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun ChannelInfoRow(
    state: PlayerUiState
) {
    val infoLines = videoInfoLines(state.videoInfo, state.isBuffering, state.ipFamily)
    if (infoLines.isEmpty()) return

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp)
            .cardShadow(RoundedCornerShape(0.dp))
            .clip(RoundedCornerShape(0.dp))
            .background(TransparentCardFill)
            .border(
                1.dp,
                TransparentCardBorder,
                RoundedCornerShape(0.dp)
            )
            .padding(horizontal = 14.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            infoLines.forEach { line ->
                Text(
                    text = line,
                    style = IptvText.caption,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    softWrap = true
                )
            }
        }
    }
}

/** 声道数转成人能直接看懂的描述：2 → 立体声，6 → 5.1 环绕声 */
private fun audioChannelLabel(channels: Int): String = when (channels) {
    1 -> "单声道"
    2 -> "立体声"
    3 -> "2.1 环绕声"
    6 -> "5.1 环绕声"
    8 -> "7.1 环绕声"
    else -> "$channels 声道"
}

/** 播放页信息卡里的真实流信息：分辨率/帧率/码率 一行，声道/编码 一行 */
private fun videoInfoLines(info: VideoInfo?, buffering: Boolean, ipFamily: String?): List<String> {
    if (info == null) return if (buffering) listOf("正在检测流信息…") else emptyList()
    // 只显示结果，不带「分辨率/帧率/码率」这类标签
    val first = buildList {
        if (info.width != null && info.height != null && info.width > 0 && info.height > 0) {
            add("${info.width}×${info.height}")
        }
        info.frameRate?.takeIf { it > 0f }?.let { fps ->
            // 帧率只保留整数
            add("${fps.roundToInt()}帧")
        }
        // HDR 流在帧率后标一个 HDR；SDR/未知不额外占位
        if (info.hdr.format != HdrFormat.SDR && info.hdr.format != HdrFormat.UNKNOWN) {
            add("HDR")
        }
        info.bitrate?.takeIf { it > 0 }?.let { bps ->
            add(if (bps >= 1_000_000) "%.2f Mbps".format(bps / 1_000_000f) else "${bps / 1000} kbps")
        }
    }
    val codecs = listOfNotNull(
        StreamProbe.friendlyCodec(info.codecs ?: info.mimeType),
        StreamProbe.friendlyCodec(info.audioCodecs)
    ).distinct().joinToString(" / ")
    val second = buildList {
        info.audioChannels?.takeIf { it > 0 }?.let { add(audioChannelLabel(it)) }
        if (codecs.isNotBlank()) add(codecs)
        // 最右侧显示直播点的地址类型
        ipFamily?.let { add(it) }
    }
    // 分辨率/帧率/码率/声道/编码 全部并到同一行
    return listOfNotNull(
        (first + second).takeIf { it.isNotEmpty() }?.joinToString(" · ")
    )
}

/** 竖屏下半部分：EPG 节目单卡（当前节目高亮并自动定位） */
@Composable
private fun EpgListPanel(
    state: PlayerUiState,
    modifier: Modifier = Modifier,
    onOpenConfig: () -> Unit,
    onPlayCatchup: (EpgProgram) -> Unit = {},
    onBackToLive: () -> Unit = {}
) {
    val listState = rememberLazyListState()

    LaunchedEffect(state.epgPrograms, state.epgNow?.id) {
        val index = state.epgPrograms.indexOfFirst { it.id == state.epgNow?.id }
        if (index >= 0) {
            // 列表可能在协程恢复的瞬间换了一批数据，索引必须夹到当前范围内再滚
            val target = (index - 1).coerceIn(0, (state.epgPrograms.size - 1).coerceAtLeast(0))
            runCatching { listState.scrollToItem(target) }
        }
    }

    Column(modifier = modifier.fillMaxWidth().padding(top = 12.dp, bottom = 16.dp)) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp)
                .weight(1f)
                .cardShadow(RoundedCornerShape(0.dp))
                .clip(RoundedCornerShape(0.dp))
                .background(TransparentCardFill)
                .border(
                    1.dp,
                    TransparentCardBorder,
                    RoundedCornerShape(0.dp)
                )
                .padding(horizontal = 14.dp, vertical = 12.dp)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = stringResource(R.string.player_epg_title),
                    style = IptvText.sectionTitle,
                    color = Color.White,
                    modifier = Modifier.weight(1f, fill = false)
                )
                if (state.catchupProgram != null) {
                    Spacer(modifier = Modifier.weight(1f))
                    Box(
                        modifier = Modifier
                            .height(26.dp)
                            .clip(RoundedCornerShape(IptvRadius.pill))
                            .background(Color.White.copy(alpha = 0.12f))
                            .border(
                                1.dp,
                                Color.White.copy(alpha = 0.18f),
                                RoundedCornerShape(IptvRadius.pill)
                            )
                            .clickable(onClick = onBackToLive),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = stringResource(R.string.player_epg_back_live),
                            style = IptvText.badge,
                            color = Color.White,
                            modifier = Modifier.padding(horizontal = 10.dp)
                        )
                    }
                } else {
                    Spacer(modifier = Modifier.weight(1f))
                }
            }

            if (state.epgPrograms.isEmpty()) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Icon(
                        imageVector = Icons.Outlined.MenuBook,
                        contentDescription = null,
                        tint = Color.White.copy(alpha = 0.55f),
                        modifier = Modifier.size(34.dp)
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    Text(
                        text = stringResource(R.string.player_epg_empty_desc),
                        style = IptvText.caption,
                        color = Color.White.copy(alpha = 0.68f)
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    Box(
                        modifier = Modifier
                            .height(38.dp)
                            .clip(RoundedCornerShape(IptvRadius.chip))
                            .background(Color.White.copy(alpha = 0.12f))
                            .clickable(onClick = onOpenConfig),
                        contentAlignment = Alignment.Center
                    ) {
                        Box(
                            modifier = Modifier.padding(horizontal = 16.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = stringResource(R.string.player_go_config),
                                style = IptvText.chip,
                                color = Color.White
                            )
                        }
                    }
                }
            } else {
                LazyColumn(state = listState, modifier = Modifier.fillMaxWidth()) {
                    items(state.epgPrograms, key = { it.id }) { program ->
                        val isReplaying = program.id == state.catchupProgram?.id
                        // 已播完、仍在时移窗口内的节目才给回看入口
                        val canReplay = !isReplaying &&
                            CatchupResolver.canReplay(state.channel, program.endTime)
                        EpgListRow(
                            program = program,
                            isCurrent = program.id == state.epgNow?.id,
                            isPast = program.endTime <= System.currentTimeMillis() &&
                                program.id != state.epgNow?.id,
                            canReplay = canReplay,
                            isReplaying = isReplaying,
                            onReplay = { onPlayCatchup(program) }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun EpgListRow(
    program: EpgProgram,
    isCurrent: Boolean,
    isPast: Boolean,
    canReplay: Boolean = false,
    isReplaying: Boolean = false,
    onReplay: () -> Unit = {}
) {
    val alpha = if (isPast) 0.55f else 1f
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(
                when {
                    isReplaying -> Color(0xFFFF6B78).copy(alpha = 0.14f)
                    isCurrent -> Color(0xFF7B8CFF).copy(alpha = 0.16f)
                    else -> Color.Transparent
                }
            )
            .padding(horizontal = 8.dp, vertical = 7.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = "${TimeFormat.shortDateTime(program.startTime).substringAfter(' ')} - " +
                TimeFormat.shortDateTime(program.endTime).substringAfter(' '),
            style = IptvText.badge,
            color = Color(0xFFB6C2D2).copy(alpha = alpha),
            modifier = Modifier.width(90.dp),
            maxLines = 1
        )
        Spacer(modifier = Modifier.width(8.dp))
        Text(
            text = program.title,
            style = IptvText.chip.copy(fontSize = 13.sp),
            fontWeight = if (isCurrent) FontWeight.Bold else FontWeight.Normal,
            color = Color.White.copy(alpha = if (isCurrent) 1f else alpha),
            modifier = Modifier.weight(1f),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        if (canReplay || isReplaying) {
            Spacer(modifier = Modifier.width(8.dp))
            Box(
                modifier = Modifier
                    .height(24.dp)
                    .clip(RoundedCornerShape(IptvRadius.pill))
                    .background(
                        if (isReplaying) Color(0xFFFF6B78).copy(alpha = 0.22f)
                        else Color.White.copy(alpha = 0.10f)
                    )
                    .border(
                        1.dp,
                        if (isReplaying) Color(0xFFFF6B78).copy(alpha = 0.55f)
                        else Color.White.copy(alpha = 0.16f),
                        RoundedCornerShape(IptvRadius.pill)
                    )
                    .then(
                        if (isReplaying) Modifier else Modifier.clickable(onClick = onReplay)
                    ),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = stringResource(
                        if (isReplaying) R.string.player_epg_replaying else R.string.player_epg_replay
                    ),
                    style = IptvText.badge,
                    color = Color.White,
                    modifier = Modifier.padding(horizontal = 9.dp)
                )
            }
        }
    }
}

@Composable
private fun LoadingIndicator(text: String) {
    Column(
        modifier = Modifier.fillMaxSize(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        CircularProgressIndicator(color = Color.White, strokeWidth = 3.dp)
        Spacer(modifier = Modifier.height(IptvSpacing.sm))
        Text(text = text, style = MaterialTheme.typography.bodySmall, color = Color.White)
    }
}

@Composable
private fun PlaybackErrorCard(
    error: String,
    onRetry: () -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(modifier = modifier, shape = RoundedCornerShape(IptvRadius.md), color = MaterialTheme.colorScheme.surface) {
        Column(
            modifier = Modifier.padding(IptvSpacing.xl),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = stringResource(R.string.player_error),
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface
            )
            Spacer(modifier = Modifier.height(IptvSpacing.xs))
            Text(
                text = stringResource(R.string.player_error_desc),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(modifier = Modifier.height(IptvSpacing.xs))
            Text(
                text = error,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(modifier = Modifier.height(IptvSpacing.md))
            Row(horizontalArrangement = Arrangement.spacedBy(IptvSpacing.sm)) {
                PlayerTextButton(text = stringResource(R.string.player_reconnect), onClick = onRetry)
                PlayerTextButton(text = stringResource(R.string.action_back), onClick = onBack)
            }
        }
    }
}

@Composable
private fun PlayerTextButton(text: String, onClick: () -> Unit) {
    Surface(
        modifier = Modifier
            .height(38.dp)
            .clip(RoundedCornerShape(percent = 50))
            .clickable(onClick = onClick),
        color = MaterialTheme.colorScheme.surfaceVariant,
        shape = RoundedCornerShape(percent = 50)
    ) {
        Box(
            modifier = Modifier.padding(horizontal = 20.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = text,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurface
            )
        }
    }
}

// ===== 小工具 =====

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
    captionView.setFixedTextSize(android.util.TypedValue.COMPLEX_UNIT_SP, style.fontSizeSp.toFloat())
    captionView.setBottomPaddingFraction((1f - style.verticalPosition).coerceIn(0f, 0.6f))
    captionView.setApplyEmbeddedStyles(true)
    captionView.setApplyEmbeddedFontSizes(false)
}

private fun currentBrightness(activity: Activity?): Float {
    val params = activity?.window?.attributes ?: return 0.5f
    return if (params.screenBrightness < 0f) 0.5f else params.screenBrightness
}

private fun toggleFullscreen(activity: Activity?, isLandscape: Boolean) {
    activity ?: return
    activity.requestedOrientation = if (isLandscape) {
        ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
    } else {
        ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
    }
}

private fun applyImmersive(activity: Activity, immersive: Boolean, lightStatusBar: Boolean = false) {
    val window = activity.window ?: return
    val controller = WindowInsetsControllerCompat(window, window.decorView)
    // 竖屏为浅色页面：状态栏图标用深色；横屏/锁定时为沉浸式深色视频
    controller.isAppearanceLightStatusBars = !immersive && lightStatusBar
    if (immersive) {
        // FLAG_FULLSCREEN 让状态栏在窗口层面就隐藏，避免每次点播放按钮时被系统重新拉出来闪一下
        window.addFlags(WindowManager.LayoutParams.FLAG_FULLSCREEN)
        controller.hide(WindowInsetsCompat.Type.systemBars())
        controller.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
    } else {
        window.clearFlags(WindowManager.LayoutParams.FLAG_FULLSCREEN)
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

/** 投屏前的风险提示：设备 + 提示文案 */
private data class CastWarning(
    val device: DlnaCastManager.DlnaDevice,
    val message: String
)


private val PlayerLightAccent = Color(0xFF007FFD)

@Composable
private fun playerAccentColor(): Color =
    if (MaterialTheme.colorScheme.background.luminance() < 0.5f) PlayerAccent else PlayerLightAccent

@Composable
private fun Modifier.playerPageGradient(): Modifier = this.iptvPageGradient()
