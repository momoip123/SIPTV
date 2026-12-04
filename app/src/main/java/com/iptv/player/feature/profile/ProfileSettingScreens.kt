package com.iptv.player.feature.profile

import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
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
import androidx.compose.ui.Modifier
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
import com.iptv.player.ui.components.PillOptionButton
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
                    PillOptionButton(
                        text = stringResource(labelRes),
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
                    PillOptionButton(
                        text = label,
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
                    PillOptionButton(
                        text = stringResource(labelRes),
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

/** 我的 → 台标管理 */
@Composable
fun LogoManagerScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val container = remember { (context.applicationContext as IptvApplication).container }
    val logoStore = remember { container.localLogos }
    val localLogos by logoStore.logos.collectAsStateWithLifecycle()
    val folderName by logoStore.folderName.collectAsStateWithLifecycle()

    val folderPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocumentTree()
    ) { uri ->
        if (uri != null) scope.launch { logoStore.setFolder(uri) }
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
                            text = stringResource(R.string.profile_logo_desc),
                            style = IptvText.body15,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        Text(
                            text = stringResource(
                                R.string.profile_logo_status,
                                folderName ?: stringResource(R.string.profile_logo_none),
                                localLogos.size
                            ),
                            style = IptvText.caption,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    PillDialogButton(
                        text = stringResource(R.string.profile_logo_select),
                        modifier = Modifier.weight(1f),
                        onClick = { folderPicker.launch(null) }
                    )
                    if (folderName != null) {
                        PillDialogButton(
                            text = stringResource(R.string.profile_logo_rescan),
                            modifier = Modifier.weight(1f),
                            onClick = { scope.launch { logoStore.refresh() } }
                        )
                    }
                }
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
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                } else {
                    urls.forEachIndexed { index, url ->
                        WeatherApiRow(
                            url = url,
                            primary = index == 0,
                            onEdit = {
                                editorIndex = index
                                showEditor = true
                            },
                            onDelete = { viewModel.deleteWeatherApi(index) }
                        )
                    }
                }
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = stringResource(R.string.profile_weather_api_manager_hint),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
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

