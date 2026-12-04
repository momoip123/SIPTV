package com.iptv.player.feature.profile

import android.os.Build
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Cloud
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.VpnLock
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PlayCircle
import androidx.compose.material.icons.filled.Send
import androidx.compose.material.icons.filled.SystemUpdate
import androidx.compose.material.icons.filled.Subtitles
import androidx.compose.material.icons.outlined.CloudOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import kotlinx.coroutines.launch
import com.iptv.player.R
import com.iptv.player.feature.player.LocalSubtitleModels
import com.iptv.player.ui.components.PillDialogButton
import com.iptv.player.ui.components.GlassAlertDialog
import com.iptv.player.ui.components.PillOptionButton
import com.iptv.player.core.designsystem.theme.BrandBlue
import com.iptv.player.core.designsystem.theme.BrandBlueDeep
import com.iptv.player.core.designsystem.theme.BrandBlueSoft
import com.iptv.player.core.designsystem.theme.BrandBlueStart
import com.iptv.player.core.designsystem.theme.IptvRadius
import com.iptv.player.core.designsystem.theme.IptvSpacing
import com.iptv.player.core.designsystem.theme.IptvText
import com.iptv.player.core.designsystem.theme.SurfaceBlueWhiteAlt
import com.iptv.player.core.designsystem.theme.SurfaceMist
import com.iptv.player.core.designsystem.theme.SurfaceWhite
import com.iptv.player.core.designsystem.theme.TransparentCardFill
import com.iptv.player.core.designsystem.theme.TransparentCardBorder
import com.iptv.player.core.designsystem.theme.TextPrimary
import com.iptv.player.core.designsystem.theme.TextTertiary
import com.iptv.player.core.designsystem.theme.TextSecondary
import com.iptv.player.core.util.AppLanguage
import com.iptv.player.core.util.LocaleStore
import com.iptv.player.core.util.findActivity
import com.iptv.player.domain.model.ChannelLayout
import com.iptv.player.domain.model.DecoderMode
import com.iptv.player.di.AppViewModels
import com.iptv.player.ui.components.AutoFitText
import com.iptv.player.ui.components.IptvCard
import com.iptv.player.ui.components.IptvFixedTopBarPage
import com.iptv.player.ui.components.glassBorderColor
import com.iptv.player.ui.components.glassSurfaceColor
import com.iptv.player.ui.components.InfoPill
import com.iptv.player.ui.components.iptvPageGradient
import com.iptv.player.ui.components.PrimaryButton
import com.iptv.player.ui.components.cardShadow

@Composable
fun ProfileScreen(
    onOpenProxy: () -> Unit,
    onPlayChannel: (channelId: Long, sourceId: Long?) -> Unit,
    viewModel: ProfileViewModel = viewModel(factory = AppViewModels.profile)
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val decoderMode by viewModel.decoderMode.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()

    var showLanguagePicker by remember { mutableStateOf(false) }
    var showDecoderPicker by remember { mutableStateOf(false) }
    var showViewPicker by remember { mutableStateOf(false) }
    var showUpdateInfo by remember { mutableStateOf(false) }
    var showLogoManager by remember { mutableStateOf(false) }
    var showWeatherApiManager by remember { mutableStateOf(false) }
    var showWeatherApiEditor by remember { mutableStateOf(false) }
    var weatherApiEditorIndex by remember { mutableStateOf<Int?>(null) }
    var showAiSubtitleSettings by remember { mutableStateOf(false) }

    val channelLayout = state.preferences.channelLayout
    val channelLayoutLabel = when (channelLayout) {
        ChannelLayout.LIST -> stringResource(R.string.profile_view_list)
        ChannelLayout.POSTER -> stringResource(R.string.profile_view_poster)
        ChannelLayout.LOGO_GRID -> stringResource(R.string.profile_view_logo)
    }
    val weatherApiUrls = state.preferences.weatherApiUrls
    val weatherApiValue = when {
        weatherApiUrls.isEmpty() -> stringResource(R.string.profile_weather_api_not_configured)
        weatherApiUrls.size > 1 -> stringResource(
            R.string.profile_weather_api_count,
            weatherApiUrls.size
        )
        else -> apiHost(weatherApiUrls.first())
            ?: stringResource(R.string.profile_weather_api_configured)
    }
    val aiSubtitle = state.preferences.aiSubtitle
    val subtitleDownload by LocalSubtitleModels.downloadState.collectAsStateWithLifecycle()
    val downloading = subtitleDownload.asr.active || subtitleDownload.translation.active
    val sourceLabel = when (aiSubtitle.sourceLanguage.lowercase()) {
        "zh" -> stringResource(R.string.profile_ai_subtitle_language_zh)
        "en" -> stringResource(R.string.profile_ai_subtitle_language_en)
        "ja" -> stringResource(R.string.profile_ai_subtitle_language_ja)
        else -> stringResource(R.string.profile_ai_subtitle_language_auto)
    }
    val targetLabel = when (aiSubtitle.targetLanguage.lowercase()) {
        "zh" -> stringResource(R.string.profile_ai_subtitle_language_zh)
        "en" -> stringResource(R.string.profile_ai_subtitle_language_en)
        "ja" -> stringResource(R.string.profile_ai_subtitle_language_ja)
        else -> stringResource(R.string.profile_ai_subtitle_language_en)
    }
    val aiSubtitleValue = when {
        downloading -> subtitleDownload.summary?.label
            ?: stringResource(R.string.profile_ai_subtitle_downloading)
        !aiSubtitle.enabled -> stringResource(R.string.profile_ai_subtitle_off)
        !aiSubtitle.bilingual -> stringResource(R.string.profile_ai_subtitle_on_single)
        else -> stringResource(
            R.string.profile_ai_subtitle_on_pair,
            sourceLabel,
            targetLabel
        )
    }

    val app = context.applicationContext as com.iptv.player.IptvApplication
    val logoStore = remember { app.container.localLogos }
    val localLogos by logoStore.logos.collectAsStateWithLifecycle()
    val logoFolderName by logoStore.folderName.collectAsStateWithLifecycle()
    val folderPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocumentTree()
    ) { uri ->
        if (uri != null) {
            scope.launch {
                logoStore.setFolder(uri)
                snackbarHostState.showSnackbar(context.getString(R.string.profile_logo_selected))
            }
        }
    }

    LaunchedEffect(viewModel) {
        viewModel.events.collect { event ->
            when (event) {
                ProfileEvent.HistoryCleared -> snackbarHostState.showSnackbar(
                    context.getString(R.string.profile_history_cleared)
                )

                ProfileEvent.UpdateUnavailable -> showUpdateInfo = true
            }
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
            title = stringResource(R.string.profile_title),
            subtitle = "SIPTV · v${state.versionName}",
            pinnedContent = {
                ProfileHeader(versionName = state.versionName)
                Spacer(modifier = Modifier.height(14.dp))
            }
        ) {
            ProfileSection {
                MenuRow(
                    title = stringResource(R.string.profile_view),
                    value = channelLayoutLabel,
                    onClick = { showViewPicker = true }
                )
                MenuRow(
                    title = stringResource(R.string.profile_language),
                    value = AppLanguage.displayName(state.preferences.appLanguage),
                    onClick = { showLanguagePicker = true }
                )
                MenuRow(
                    title = stringResource(R.string.profile_decoder),
                    value = stringResource(
                        when (decoderMode) {
                            DecoderMode.AUTO -> R.string.profile_decoder_auto
                            DecoderMode.SOFTWARE -> R.string.profile_decoder_software
                            DecoderMode.FFMPEG -> R.string.profile_decoder_ffmpeg
                            else -> R.string.profile_decoder_hardware
                        }
                    ),
                    onClick = { showDecoderPicker = true }
                )
            }

            Spacer(modifier = Modifier.height(16.dp))

            ProfileSection {
                MenuRow(
                    title = stringResource(R.string.profile_proxy),
                    onClick = onOpenProxy
                )
                MenuRow(
                    title = stringResource(R.string.profile_logo_manager),
                    value = logoFolderName ?: stringResource(R.string.profile_logo_none),
                    onClick = { showLogoManager = true }
                )
                MenuRow(
                    title = stringResource(R.string.profile_weather_api),
                    value = weatherApiValue,
                    onClick = { showWeatherApiManager = true }
                )
                MenuRow(
                    title = stringResource(R.string.profile_ai_subtitle),
                    value = aiSubtitleValue,
                    onClick = { showAiSubtitleSettings = true }
                )
            }

            Spacer(modifier = Modifier.height(16.dp))

            ProfileSection {
                MenuRow(
                    title = stringResource(R.string.profile_check_update),
                    onClick = viewModel::checkUpdate
                )
            }

            Spacer(modifier = Modifier.height(IptvSpacing.contentBottomInset))
        }

        SnackbarHost(
            hostState = snackbarHostState,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(IptvSpacing.lg)
        )
    }

    if (showViewPicker) {
        val options = listOf(
            Triple(
                ChannelLayout.LIST,
                R.string.profile_view_list,
                R.string.profile_view_list_desc
            ),
            Triple(
                ChannelLayout.POSTER,
                R.string.profile_view_poster,
                R.string.profile_view_poster_desc
            ),
            Triple(
                ChannelLayout.LOGO_GRID,
                R.string.profile_view_logo,
                R.string.profile_view_logo_desc
            )
        )
        GlassAlertDialog(
            onDismissRequest = { showViewPicker = false },
            title = { Text(stringResource(R.string.profile_view)) },
            text = {
                Column {
                    options.forEach { (layout, labelRes, descRes) ->
                        PillOptionButton(
                            text = stringResource(labelRes),
                            detail = stringResource(descRes),
                            selected = channelLayout == layout,
                            onClick = {
                                viewModel.setChannelLayout(layout)
                                showViewPicker = false
                            }
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                    }
                }
            },
            confirmButton = {
                PillDialogButton(
                    text = stringResource(R.string.action_close),
                    onClick = { showViewPicker = false }
                )
            }
        )
    }

    if (showLanguagePicker) {
        GlassAlertDialog(
            onDismissRequest = { showLanguagePicker = false },
            title = { Text(stringResource(R.string.profile_language)) },
            text = {
                Column {
                    AppLanguage.supported.forEach { (tag, label) ->
                        PillOptionButton(
                            text = label,
                            selected = state.preferences.appLanguage == tag,
                            onClick = {
                                // 写入本地语言并重建界面，让整站文案立刻切换
                                LocaleStore.write(context, tag)
                                viewModel.setLanguage(tag)
                                context.findActivity()?.recreate()
                                showLanguagePicker = false
                            }
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                    }
                    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) {
                        Text(
                            text = stringResource(R.string.profile_language_limit),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            },
            confirmButton = {
                PillDialogButton(
                    text = stringResource(R.string.action_close),
                    onClick = { showLanguagePicker = false }
                )
            }
        )
    }

    if (showDecoderPicker) {
        GlassAlertDialog(
            onDismissRequest = { showDecoderPicker = false },
            title = { Text(stringResource(R.string.profile_decoder)) },
            text = {
                Column {
                    PillOptionButton(
                        text = stringResource(R.string.profile_decoder_auto),
                        detail = stringResource(R.string.profile_decoder_auto_desc),
                        selected = decoderMode == DecoderMode.AUTO,
                        onClick = {
                            viewModel.setDecoderMode(DecoderMode.AUTO)
                            showDecoderPicker = false
                        }
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    PillOptionButton(
                        text = stringResource(R.string.profile_decoder_hardware),
                        detail = stringResource(R.string.profile_decoder_hardware_desc),
                        selected = decoderMode == DecoderMode.HARDWARE,
                        onClick = {
                            viewModel.setDecoderMode(DecoderMode.HARDWARE)
                            showDecoderPicker = false
                        }
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    PillOptionButton(
                        text = stringResource(R.string.profile_decoder_software),
                        detail = stringResource(R.string.profile_decoder_software_desc),
                        selected = decoderMode == DecoderMode.SOFTWARE,
                        onClick = {
                            viewModel.setDecoderMode(DecoderMode.SOFTWARE)
                            showDecoderPicker = false
                        }
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    PillOptionButton(
                        text = stringResource(R.string.profile_decoder_ffmpeg),
                        detail = stringResource(R.string.profile_decoder_ffmpeg_desc),
                        selected = decoderMode == DecoderMode.FFMPEG,
                        onClick = {
                            viewModel.setDecoderMode(DecoderMode.FFMPEG)
                            showDecoderPicker = false
                        }
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    Text(
                        text = stringResource(R.string.profile_decoder_hint),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            },
            confirmButton = {
                PillDialogButton(
                    text = stringResource(R.string.action_close),
                    onClick = { showDecoderPicker = false }
                )
            }
        )
    }

    if (showLogoManager) {
        GlassAlertDialog(
            onDismissRequest = { showLogoManager = false },
            title = { Text(stringResource(R.string.profile_logo_manager)) },
            text = {
                Column {
                    Text(
                        text = stringResource(R.string.profile_logo_desc),
                        style = MaterialTheme.typography.bodyMedium
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    Text(
                        text = stringResource(
                            R.string.profile_logo_status,
                            logoFolderName ?: stringResource(R.string.profile_logo_none),
                            localLogos.size
                        ),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            },
            confirmButton = {
                PillDialogButton(
                    text = stringResource(R.string.profile_logo_select),
                    onClick = { folderPicker.launch(null) }
                )
            },
            dismissButton = {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (logoFolderName != null) {
                        PillDialogButton(
                            text = stringResource(R.string.profile_logo_rescan),
                            onClick = { scope.launch { logoStore.refresh() } }
                        )
                    }
                    PillDialogButton(
                        text = stringResource(R.string.action_close),
                        onClick = { showLogoManager = false }
                    )
                }
            }
        )
    }

    if (showWeatherApiManager) {
        WeatherApiManagerDialog(
            urls = weatherApiUrls,
            onAdd = {
                weatherApiEditorIndex = null
                showWeatherApiEditor = true
            },
            onEdit = {
                weatherApiEditorIndex = it
                showWeatherApiEditor = true
            },
            onDelete = viewModel::deleteWeatherApi,
            onClose = {
                showWeatherApiManager = false
                showWeatherApiEditor = false
            }
        )
    }

    if (showWeatherApiEditor) {
        val editingIndex = weatherApiEditorIndex
        val editingUrl = editingIndex?.let { weatherApiUrls.getOrNull(it) }.orEmpty()
        val isEditing = editingIndex != null && editingUrl.isNotEmpty()
        WeatherApiEditorDialog(
            initialUrl = editingUrl,
            isEdit = isEditing,
            onDismiss = { showWeatherApiEditor = false },
            onSave = { url ->
                viewModel.saveWeatherApi(if (isEditing) editingIndex else null, url)
                showWeatherApiEditor = false
            }
        )
    }

    if (showAiSubtitleSettings) {
        AiSubtitleSettingsDialog(
            initial = aiSubtitle,
            onDismiss = { showAiSubtitleSettings = false },
            onSave = { config ->
                viewModel.saveAiSubtitleConfig(config)
                showAiSubtitleSettings = false
            }
        )
    }

    if (showUpdateInfo) {
        GlassAlertDialog(
            onDismissRequest = { showUpdateInfo = false },
            title = { Text(stringResource(R.string.profile_check_update)) },
            text = { Text(stringResource(R.string.profile_update_latest)) },
            confirmButton = {
                PillDialogButton(
                    text = stringResource(R.string.action_ok),
                    onClick = { showUpdateInfo = false }
                )
            }
        )
    }
}

@Composable
private fun ProfileHeader(versionName: String) {
    IptvCard(
        modifier = Modifier
            .padding(horizontal = IptvSpacing.screenHorizontal)
            .height(150.dp),
        shape = RoundedCornerShape(IptvRadius.hero)
    ) {
        Column(
            modifier = Modifier
                .fillMaxHeight()
                .padding(18.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(52.dp)
                        .clip(RoundedCornerShape(18.dp))
                        .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.14f))
                        .border(1.dp, glassBorderColor(), RoundedCornerShape(18.dp)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Filled.Person,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(26.dp)
                    )
                }
                Spacer(modifier = Modifier.width(14.dp))
                Column(modifier = Modifier.weight(1f)) {
                    AutoFitText(
                        text = stringResource(R.string.profile_guest),
                        style = IptvText.statValue.copy(fontSize = 20.sp, fontWeight = FontWeight.SemiBold),
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        minFontSize = 12.sp
                    )
                    Spacer(modifier = Modifier.height(3.dp))
                    AutoFitText(
                        text = stringResource(R.string.profile_guest_desc),
                        style = IptvText.caption,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        minFontSize = 9.sp
                    )
                }
                InfoPill(text = "v$versionName")
            }
            Spacer(modifier = Modifier.height(16.dp))
            Column {
                Text(
                    text = "本机播放器 · 无需账号",
                    style = IptvText.caption,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = "所有数据仅保存在这台设备",
                    style = IptvText.badge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.8f)
                )
            }
        }
    }
}

@Composable
private fun ProfileSection(content: @Composable () -> Unit) {
    Column(
        modifier = Modifier.padding(horizontal = IptvSpacing.screenHorizontal),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) { content() }
}

@Composable
private fun StatsRow(sources: Int, channels: Int, favorites: Int, history: Int) {
    IptvCard(
        modifier = Modifier
            .padding(horizontal = IptvSpacing.screenHorizontal)
            .height(74.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .fillMaxHeight()
                .padding(vertical = 16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            StatItem(stringResource(R.string.profile_stat_sources), sources, Modifier.weight(1f), true)
            StatDivider()
            StatItem(stringResource(R.string.profile_stat_channels), channels, Modifier.weight(1f), false)
            StatDivider()
            StatItem(stringResource(R.string.profile_stat_favorites), favorites, Modifier.weight(1f), false)
            StatDivider()
            StatItem(stringResource(R.string.profile_stat_history), history, Modifier.weight(1f), false)
        }
    }
}

@Composable
private fun StatDivider() {
    Box(
        modifier = Modifier
            .width(1.dp)
            .height(30.dp)
            .background(MaterialTheme.colorScheme.outlineVariant)
    )
}

@Composable
private fun StatItem(label: String, value: Int, modifier: Modifier = Modifier, highlight: Boolean = false) {
    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        AutoFitText(
            text = value.toString(),
            style = IptvText.statValue,
            color = if (highlight) MaterialTheme.colorScheme.onSurface
            else MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            minFontSize = 14.sp
        )
        Spacer(modifier = Modifier.height(3.dp))
        AutoFitText(
            text = label,
            style = IptvText.statLabel,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            minFontSize = 8.sp
        )
    }
}

@Composable
private fun MenuRow(
    title: String,
    modifier: Modifier = Modifier,
    value: String? = null,
    enabled: Boolean = true,
    onClick: () -> Unit
) {
    IptvCard(
        modifier = modifier.height(52.dp),
        onClick = if (enabled) onClick else null,
        container = TransparentCardFill,
        borderColor = TransparentCardBorder
    ) {
        Row(
            modifier = Modifier
                .fillMaxHeight()
                .padding(horizontal = 14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                AutoFitText(
                    text = title,
                    style = IptvText.body16.copy(
                        fontSize = 15.sp,
                        fontWeight = FontWeight.SemiBold
                    ),
                    color = if (enabled) Color.White
                    else Color.White.copy(alpha = 0.48f),
                    maxLines = 1
                )
                if (value != null) {
                    Spacer(modifier = Modifier.height(2.dp))
                    AutoFitText(
                        text = value,
                        style = IptvText.caption.copy(fontSize = 12.sp),
                        color = Color(0xFFB6C2D2),
                        maxLines = 1
                    )
                }
            }
            if (enabled) {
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

