package com.iptv.player.feature.profile

import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.compose.runtime.DisposableEffect
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import android.os.Build
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.Icon
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.IntOffset
import com.iptv.player.core.storage.SIPTVStorage
import com.iptv.player.ui.components.GlassAlertDialog
import com.iptv.player.ui.components.PillTone
import kotlin.math.roundToInt
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.iptv.player.IptvApplication
import com.iptv.player.R
import com.iptv.player.core.designsystem.theme.IptvRadius
import com.iptv.player.core.designsystem.theme.TransparentCardBorder
import com.iptv.player.core.designsystem.theme.TransparentCardFill
import com.iptv.player.core.designsystem.theme.IptvSpacing
import com.iptv.player.core.designsystem.theme.IptvText
import com.iptv.player.core.util.AppLanguage
import com.iptv.player.core.util.findActivity
import com.iptv.player.core.util.LocaleStore
import com.iptv.player.di.AppViewModels
import com.iptv.player.domain.model.ChannelLayout
import com.iptv.player.domain.model.DecoderMode
import com.iptv.player.ui.components.IptvCard
import com.iptv.player.ui.components.IptvFixedTopBarPage
import com.iptv.player.ui.components.IptvIconButton
import com.iptv.player.ui.components.PillDialogButton
import com.iptv.player.ui.components.IptvSelectCard
import com.iptv.player.ui.components.iptvPageGradient
import kotlinx.coroutines.launch

/** 我的 → 视图：三种频道列表样式的独立页面 */
@Composable
fun ViewModeScreen(onBack: () -> Unit) {
    val viewModel: ProfileViewModel = viewModel(factory = AppViewModels.profile)
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val current = state.preferences.channelLayout

    val options = listOf(
        Triple(ChannelLayout.LIST, R.string.profile_view_list, R.string.profile_view_list_desc),
        Triple(ChannelLayout.POSTER, R.string.profile_view_poster, R.string.profile_view_poster_desc),
        Triple(ChannelLayout.LOGO_GRID, R.string.profile_view_logo, R.string.profile_view_logo_desc)
    )

    Box(modifier = Modifier.fillMaxSize().iptvPageGradient()) {
        IptvFixedTopBarPage(
            modifier = Modifier.fillMaxSize(),
            title = stringResource(R.string.profile_view),
            onBack = onBack
        ) {
            Column(
                modifier = Modifier.padding(horizontal = IptvSpacing.screenHorizontal),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                options.forEach { (layout, labelRes, descRes) ->
                    IptvSelectCard(
                        title = stringResource(labelRes),
                        detail = stringResource(descRes),
                        selected = current == layout,
                        onClick = { viewModel.setChannelLayout(layout) }
                    )
                }
            }
        }
    }
}

/** 我的 → 应用语言 */
@Composable
fun LanguageSettingsScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val viewModel: ProfileViewModel = viewModel(factory = AppViewModels.profile)
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val current = state.preferences.appLanguage

    Box(modifier = Modifier.fillMaxSize().iptvPageGradient()) {
        IptvFixedTopBarPage(
            modifier = Modifier.fillMaxSize(),
            title = stringResource(R.string.profile_language),
            onBack = onBack
        ) {
            Column(
                modifier = Modifier.padding(horizontal = IptvSpacing.screenHorizontal),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                AppLanguage.supported.forEach { (tag, label) ->
                    IptvSelectCard(
                        title = label,
                        selected = current == tag,
                        onClick = {
                            // 写入本地语言并重建界面，让整站文案立刻切换
                            LocaleStore.write(context, tag)
                            viewModel.setLanguage(tag)
                            context.findActivity()?.recreate()
                        }
                    )
                }
                if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) {
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = stringResource(R.string.profile_language_limit),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}

/** 我的 → 解码设置 */
@Composable
fun DecoderSettingsScreen(onBack: () -> Unit) {
    val viewModel: ProfileViewModel = viewModel(factory = AppViewModels.profile)
    val mode by viewModel.decoderMode.collectAsStateWithLifecycle()

    val options = listOf(
        Triple(DecoderMode.AUTO, R.string.profile_decoder_auto, R.string.profile_decoder_auto_desc),
        Triple(
            DecoderMode.HARDWARE,
            R.string.profile_decoder_hardware,
            R.string.profile_decoder_hardware_desc
        ),
        Triple(
            DecoderMode.SOFTWARE,
            R.string.profile_decoder_software,
            R.string.profile_decoder_software_desc
        ),
        Triple(
            DecoderMode.FFMPEG,
            R.string.profile_decoder_ffmpeg,
            R.string.profile_decoder_ffmpeg_desc
        )
    )

    Box(modifier = Modifier.fillMaxSize().iptvPageGradient()) {
        IptvFixedTopBarPage(
            modifier = Modifier.fillMaxSize(),
            title = stringResource(R.string.profile_decoder),
            onBack = onBack
        ) {
            Column(
                modifier = Modifier.padding(horizontal = IptvSpacing.screenHorizontal),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                options.forEach { (value, labelRes, descRes) ->
                    IptvSelectCard(
                        title = stringResource(labelRes),
                        detail = stringResource(descRes),
                        selected = mode == value,
                        onClick = { viewModel.setDecoderMode(value) }
                    )
                }
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = stringResource(R.string.profile_decoder_hint),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

/** 我的 → 台标管理：固定读取手机存储 /SIPTV/logo，不做任何回退 */
@Composable
fun LogoManagerScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val container = remember { (context.applicationContext as IptvApplication).container }
    val logoStore = remember { container.localLogos }
    val localLogos by logoStore.logos.collectAsStateWithLifecycle()
    val folderName by logoStore.folderName.collectAsStateWithLifecycle()
    val folderPath = remember(context) { logoStore.folderPath }

    // 从系统设置授权返回时自动复检并重新扫描
    var hasAccess by remember { mutableStateOf(logoStore.hasPublicAccess) }
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                hasAccess = logoStore.hasPublicAccess
                if (hasAccess) logoStore.refresh()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    Box(modifier = Modifier.fillMaxSize().iptvPageGradient()) {
        IptvFixedTopBarPage(
            modifier = Modifier.fillMaxSize(),
            title = stringResource(R.string.profile_logo_manager),
            onBack = onBack
        ) {
            Column(
                modifier = Modifier.padding(horizontal = IptvSpacing.screenHorizontal),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                IptvCard(
                    shape = RoundedCornerShape(IptvRadius.cardTight),
                    container = TransparentCardFill,
                    borderColor = TransparentCardBorder
                ) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        Text(
                            text = stringResource(R.string.profile_logo_desc, folderName),
                            style = IptvText.body15,
                            color = Color.White
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        Text(
                            text = folderPath,
                            style = IptvText.caption,
                            color = Color.White.copy(alpha = 0.86f)
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = stringResource(
                                R.string.profile_logo_status,
                                folderName,
                                localLogos.size
                            ),
                            style = IptvText.caption,
                            color = Color.White.copy(alpha = 0.72f)
                        )
                        if (SIPTVStorage.hasNoMediaMarker(SIPTVStorage.LOGO)) {
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = stringResource(R.string.profile_logo_gallery_hidden),
                                style = IptvText.caption,
                                color = Color(0xFF8FD69A)
                            )
                        }
                    }
                }

                if (!hasAccess) {
                    Text(
                        text = stringResource(R.string.profile_logo_permission_required, folderPath),
                        style = IptvText.caption,
                        color = Color(0xFFFFC46B)
                    )
                    PillDialogButton(
                        text = stringResource(R.string.profile_logo_open_settings),
                        modifier = Modifier.fillMaxWidth(),
                        onClick = {
                            val intent = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                                Intent(
                                    Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION,
                                    Uri.parse("package:${context.packageName}")
                                )
                            } else {
                                Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS)
                                    .setData(Uri.parse("package:${context.packageName}"))
                            }
                            runCatching { context.startActivity(intent) }
                        }
                    )
                }

                PillDialogButton(
                    text = stringResource(R.string.profile_logo_rescan),
                    modifier = Modifier.fillMaxWidth(),
                    onClick = {
                        hasAccess = logoStore.hasPublicAccess
                        logoStore.refresh()
                    }
                )
            }
        }
    }
}

/** 我的 → 天气 API */
@Composable
fun WeatherApiScreen(onBack: () -> Unit) {
    val viewModel: ProfileViewModel = viewModel(factory = AppViewModels.profile)
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val urls = state.preferences.weatherApiUrls
    var editorIndex by remember { mutableStateOf<Int?>(null) }
    var showEditor by remember { mutableStateOf(false) }
    var openIndex by remember { mutableStateOf<Int?>(null) }
    var deleteIndex by remember { mutableStateOf<Int?>(null) }

    Box(modifier = Modifier.fillMaxSize().iptvPageGradient()) {
        IptvFixedTopBarPage(
            modifier = Modifier.fillMaxSize(),
            title = stringResource(R.string.profile_weather_api),
            onBack = onBack,
            actions = {
                IptvIconButton(
                    icon = Icons.Filled.Add,
                    contentDescription = stringResource(R.string.profile_weather_api_add),
                    onClick = {
                        editorIndex = null
                        showEditor = true
                    }
                )
            }
        ) {
            Column(
                modifier = Modifier.padding(horizontal = IptvSpacing.screenHorizontal),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (urls.isEmpty()) {
                    Text(
                        text = stringResource(R.string.profile_weather_api_empty),
                        style = IptvText.body15,
                        color = Color.White.copy(alpha = 0.72f)
                    )
                } else {
                    urls.forEachIndexed { index, url ->
                        WeatherApiSwipeRow(
                            url = url,
                            primary = index == 0,
                            open = openIndex == index,
                            onOpenChange = { isOpen -> openIndex = if (isOpen) index else null },
                            onClick = {
                                editorIndex = index
                                showEditor = true
                            },
                            onDelete = { deleteIndex = index }
                        )
                    }
                }
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = stringResource(R.string.profile_weather_api_manager_hint),
                    style = MaterialTheme.typography.bodySmall,
                    color = Color.White.copy(alpha = 0.72f)
                )
            }
        }
    }

    deleteIndex?.let { index ->
        GlassAlertDialog(
            onDismissRequest = { deleteIndex = null },
            title = { Text(stringResource(R.string.profile_weather_api_delete_title)) },
            text = {
                Text(
                    stringResource(
                        R.string.profile_weather_api_delete_desc,
                        urls.getOrNull(index).orEmpty()
                    )
                )
            },
            confirmButton = {
                PillDialogButton(
                    text = stringResource(R.string.action_delete),
                    tone = PillTone.DANGER,
                    onClick = {
                        viewModel.deleteWeatherApi(index)
                        deleteIndex = null
                        openIndex = null
                    }
                )
            },
            dismissButton = {
                PillDialogButton(
                    text = stringResource(R.string.action_cancel),
                    onClick = { deleteIndex = null }
                )
            }
        )
    }

    if (showEditor) {
        val index = editorIndex
        val editingUrl = index?.let { urls.getOrNull(it) }.orEmpty()
        val isEditing = index != null && editingUrl.isNotEmpty()
        WeatherApiEditorDialog(
            initialUrl = editingUrl,
            isEdit = isEditing,
            onDismiss = { showEditor = false },
            onSave = { url ->
                viewModel.saveWeatherApi(if (isEditing) index else null, url)
                showEditor = false
            }
        )
    }
}

/** 我的 → AI 字幕：整页配置，不再用悬浮窗 */
@Composable
fun AiSubtitleSettingsScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val viewModel: ProfileViewModel = viewModel(factory = AppViewModels.profile)
    val container = remember { (context.applicationContext as IptvApplication).container }
    val prefs by container.settings.appPreferences.collectAsStateWithLifecycle(
        initialValue = null
    )
    val current = prefs ?: return
    AiSubtitleSettingsContent(
        initial = current.aiSubtitle,
        onBack = onBack,
        onSave = { config ->
            viewModel.saveAiSubtitleConfig(config)
            onBack()
        }
    )
}


/** 天气接口行：点击编辑，左滑露出红色删除键（删除前二次确认由页面处理）。 */
@Composable
private fun WeatherApiSwipeRow(
    url: String,
    primary: Boolean,
    open: Boolean,
    onOpenChange: (Boolean) -> Unit,
    onClick: () -> Unit,
    onDelete: () -> Unit
) {
    val deleteWidthPx = with(LocalDensity.current) { 76.dp.toPx() }
    val offsetX = remember(url) { Animatable(0f) }
    val scope = rememberCoroutineScope()

    LaunchedEffect(open) {
        if (!open && offsetX.value < 0f) offsetX.animateTo(0f, tween(durationMillis = 160))
    }

    Box(modifier = Modifier.fillMaxWidth()) {
        if (offsetX.value < -1f) {
            Box(
                modifier = Modifier
                    .align(Alignment.CenterEnd)
                    .padding(end = 6.dp)
                    .size(40.dp)
                    .clip(CircleShape)
                    .background(Color(0xE0FF5B6A))
                    .border(1.dp, Color(0x59FFFFFF), CircleShape)
                    .clickable(onClick = onDelete),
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
        Box(
            modifier = Modifier
                .offset { IntOffset(offsetX.value.roundToInt(), 0) }
                .pointerInput(url) {
                    detectHorizontalDragGestures(
                        onDragEnd = {
                            val target = if (offsetX.value < -deleteWidthPx / 2f) {
                                -deleteWidthPx
                            } else {
                                0f
                            }
                            onOpenChange(target != 0f)
                            scope.launch { offsetX.animateTo(target, tween(durationMillis = 160)) }
                        },
                        onDragCancel = {
                            onOpenChange(false)
                            scope.launch { offsetX.animateTo(0f, tween(durationMillis = 160)) }
                        },
                        onHorizontalDrag = { change, drag ->
                            change.consume()
                            scope.launch {
                                offsetX.snapTo((offsetX.value + drag).coerceIn(-deleteWidthPx, 0f))
                            }
                        }
                    )
                }
        ) {
            WeatherApiRow(
                url = url,
                primary = primary,
                onClick = { if (open) onOpenChange(false) else onClick() }
            )
        }
    }
}
