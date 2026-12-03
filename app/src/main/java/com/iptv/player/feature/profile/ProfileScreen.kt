package com.iptv.player.feature.profile

import android.os.Build
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.text.KeyboardOptions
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
import androidx.compose.material.icons.outlined.CloudOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import kotlinx.coroutines.launch
import com.iptv.player.R
import com.iptv.player.ui.components.PillDialogButton
import com.iptv.player.ui.components.PillOptionButton
import com.iptv.player.ui.components.PillTone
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
import com.iptv.player.core.designsystem.theme.TextPrimary
import com.iptv.player.core.designsystem.theme.TextTertiary
import com.iptv.player.core.designsystem.theme.TextSecondary
import com.iptv.player.core.util.AppLanguage
import com.iptv.player.core.util.LocaleStore
import com.iptv.player.core.util.findActivity
import com.iptv.player.di.AppViewModels
import com.iptv.player.domain.model.ThemeModeOption
import com.iptv.player.ui.components.IptvCard
import com.iptv.player.ui.components.IptvTopBar
import com.iptv.player.ui.components.glassBorderColor
import com.iptv.player.ui.components.glassSurfaceColor
import com.iptv.player.ui.components.InfoPill
import com.iptv.player.ui.components.SecondaryButton
import com.iptv.player.ui.components.iptvPageGradient
import com.iptv.player.ui.components.PrimaryButton
import com.iptv.player.ui.components.cardShadow

@Composable
fun ProfileScreen(
    onOpenProxy: () -> Unit,
    onOpenAbout: () -> Unit,
    onPlayChannel: (channelId: Long, sourceId: Long?) -> Unit,
    viewModel: ProfileViewModel = viewModel(factory = AppViewModels.profile)
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()

    var showLanguagePicker by remember { mutableStateOf(false) }
    var showThemePicker by remember { mutableStateOf(false) }
    var showFeedback by remember { mutableStateOf(false) }
    var showLoginInfo by remember { mutableStateOf(false) }
    var showUpdateInfo by remember { mutableStateOf(false) }
    var showLogoManager by remember { mutableStateOf(false) }
    var showWeatherApi by remember { mutableStateOf(false) }
    var weatherApiDraft by remember { mutableStateOf("") }

    val weatherApiValue = if (state.preferences.weatherApiUrl.isBlank()) {
        stringResource(R.string.profile_weather_api_not_configured)
    } else {
        apiHost(state.preferences.weatherApiUrl)
            ?: stringResource(R.string.profile_weather_api_configured)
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
        Column(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .fillMaxHeight()
                .widthIn(max = 800.dp)
                .verticalScroll(rememberScrollState())
        ) {
            IptvTopBar(
                title = stringResource(R.string.profile_title),
                subtitle = "SIPTV · v${state.versionName}"
            )

            ProfileHeader(
                versionName = state.versionName,
                onLogin = { showLoginInfo = true }
            )

            Spacer(modifier = Modifier.height(14.dp))

            StatsRow(
                sources = state.sourceCount,
                channels = state.channelCount,
                favorites = state.favoriteCount,
                history = state.historyCount
            )

            Spacer(modifier = Modifier.height(20.dp))

            ProfileSection {
                MenuRow(
                    icon = Icons.Filled.Language,
                    title = stringResource(R.string.profile_language),
                    value = AppLanguage.displayName(state.preferences.appLanguage),
                    onClick = { showLanguagePicker = true }
                )
                MenuRow(
                    icon = Icons.Filled.Palette,
                    title = stringResource(R.string.profile_appearance),
                    value = stringResource(state.preferences.themeMode.labelRes()),
                    onClick = { showThemePicker = true }
                )
            }

            Spacer(modifier = Modifier.height(16.dp))

            ProfileSection {
                MenuRow(
                    icon = Icons.Filled.VpnLock,
                    title = stringResource(R.string.profile_proxy),
                    onClick = onOpenProxy
                )
                MenuRow(
                    icon = Icons.Filled.Image,
                    title = stringResource(R.string.profile_logo_manager),
                    value = logoFolderName ?: stringResource(R.string.profile_logo_none),
                    onClick = { showLogoManager = true }
                )
                MenuRow(
                    icon = Icons.Filled.Cloud,
                    title = stringResource(R.string.profile_weather_api),
                    value = weatherApiValue,
                    onClick = {
                        weatherApiDraft = state.preferences.weatherApiUrl
                        showWeatherApi = true
                    }
                )
            }

            Spacer(modifier = Modifier.height(16.dp))

            ProfileSection {
                MenuRow(
                    icon = Icons.Filled.Info,
                    title = stringResource(R.string.profile_about),
                    onClick = onOpenAbout
                )
                MenuRow(
                    icon = Icons.Filled.Send,
                    title = stringResource(R.string.profile_feedback),
                    onClick = { showFeedback = true }
                )
                MenuRow(
                    icon = Icons.Filled.SystemUpdate,
                    title = stringResource(R.string.profile_check_update),
                    onClick = viewModel::checkUpdate
                )
                MenuRow(
                    icon = Icons.Filled.Info,
                    title = stringResource(R.string.profile_version),
                    value = state.versionName,
                    onClick = onOpenAbout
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

    if (showLanguagePicker) {
        AlertDialog(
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

    if (showThemePicker) {
        AlertDialog(
            onDismissRequest = { showThemePicker = false },
            title = { Text(stringResource(R.string.profile_appearance)) },
            text = {
                Column {
                    ThemeModeOption.entries.forEach { mode ->
                        PillOptionButton(
                            text = stringResource(mode.labelRes()),
                            selected = state.preferences.themeMode == mode,
                            onClick = {
                                viewModel.setThemeMode(mode)
                                showThemePicker = false
                            }
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                    }
                }
            },
            confirmButton = {
                PillDialogButton(
                    text = stringResource(R.string.action_close),
                    onClick = { showThemePicker = false }
                )
            }
        )
    }

    if (showLoginInfo) {
        AlertDialog(
            onDismissRequest = { showLoginInfo = false },
            title = { Text(stringResource(R.string.profile_login)) },
            text = { Text(stringResource(R.string.profile_login_desc)) },
            confirmButton = {
                PillDialogButton(
                    text = stringResource(R.string.action_ok),
                    onClick = { showLoginInfo = false }
                )
            }
        )
    }

    if (showLogoManager) {
        AlertDialog(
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

    if (showWeatherApi) {
        val invalidUrl = weatherApiDraft.isNotBlank() && !isHttpUrl(weatherApiDraft)
        AlertDialog(
            onDismissRequest = { showWeatherApi = false },
            title = { Text(stringResource(R.string.profile_weather_api)) },
            text = {
                Column {
                    OutlinedTextField(
                        value = weatherApiDraft,
                        onValueChange = { weatherApiDraft = it },
                        modifier = Modifier.fillMaxWidth(),
                        label = { Text(stringResource(R.string.profile_weather_api_url)) },
                        placeholder = { Text("https://.../{lat}/{lon}") },
                        singleLine = false,
                        maxLines = 4,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri),
                        isError = invalidUrl,
                        shape = RoundedCornerShape(14.dp)
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    Text(
                        text = stringResource(
                            if (invalidUrl) R.string.profile_weather_api_invalid
                            else R.string.profile_weather_api_hint
                        ),
                        style = MaterialTheme.typography.bodySmall,
                        color = if (invalidUrl) MaterialTheme.colorScheme.error
                        else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            },
            confirmButton = {
                PillDialogButton(
                    text = stringResource(R.string.action_save),
                    enabled = !invalidUrl,
                    onClick = {
                        viewModel.setWeatherApiUrl(weatherApiDraft.trim())
                        showWeatherApi = false
                    }
                )
            },
            dismissButton = {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (state.preferences.weatherApiUrl.isNotBlank()) {
                        PillDialogButton(
                            text = stringResource(R.string.action_clear),
                            tone = PillTone.DANGER,
                            onClick = {
                                viewModel.setWeatherApiUrl("")
                                showWeatherApi = false
                            }
                        )
                    }
                    PillDialogButton(
                        text = stringResource(R.string.action_cancel),
                        onClick = { showWeatherApi = false }
                    )
                }
            }
        )
    }

    if (showFeedback) {
        AlertDialog(
            onDismissRequest = { showFeedback = false },
            title = { Text(stringResource(R.string.profile_feedback)) },
            text = {
                Text(
                    text = stringResource(
                        R.string.profile_feedback_desc,
                        "https://github.com/momoip123/SIPTV/issues"
                    )
                )
            },
            confirmButton = {
                PillDialogButton(
                    text = stringResource(R.string.action_close),
                    onClick = { showFeedback = false }
                )
            }
        )
    }

    if (showUpdateInfo) {
        AlertDialog(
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
private fun ProfileHeader(versionName: String, onLogin: () -> Unit) {
    IptvCard(
        modifier = Modifier.padding(horizontal = IptvSpacing.screenHorizontal),
        shape = RoundedCornerShape(IptvRadius.hero)
    ) {
        Column(modifier = Modifier.padding(18.dp)) {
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
                    Text(
                        text = stringResource(R.string.profile_guest),
                        style = IptvText.statValue.copy(fontSize = 20.sp, fontWeight = FontWeight.SemiBold),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Spacer(modifier = Modifier.height(3.dp))
                    Text(
                        text = stringResource(R.string.profile_guest_desc),
                        style = IptvText.caption,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                InfoPill(text = "v$versionName")
            }
            Spacer(modifier = Modifier.height(16.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(modifier = Modifier.weight(1f)) {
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
                Spacer(modifier = Modifier.width(12.dp))
                SecondaryButton(
                    text = stringResource(R.string.profile_login),
                    onClick = onLogin,
                    modifier = Modifier.width(112.dp)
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
    IptvCard(modifier = Modifier.padding(horizontal = IptvSpacing.screenHorizontal)) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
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
        Text(
            text = value.toString(),
            style = IptvText.statValue,
            color = if (highlight) MaterialTheme.colorScheme.primary
            else MaterialTheme.colorScheme.onSurface
        )
        Spacer(modifier = Modifier.height(3.dp))
        Text(
            text = label,
            style = IptvText.statLabel,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun MenuRow(
    icon: ImageVector,
    title: String,
    modifier: Modifier = Modifier,
    value: String? = null,
    enabled: Boolean = true,
    onClick: () -> Unit
) {
    IptvCard(
        modifier = modifier,
        onClick = if (enabled) onClick else null
    ) {
        Row(
            modifier = Modifier
                .height(52.dp)
                .padding(horizontal = 14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(38.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(
                        if (enabled) MaterialTheme.colorScheme.primary.copy(alpha = 0.12f)
                        else glassSurfaceColor()
                    ),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = if (enabled) MaterialTheme.colorScheme.primary
                    else MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(17.dp)
                )
            }
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = IptvText.body16.copy(
                        fontSize = 15.sp,
                        fontWeight = FontWeight.SemiBold
                    ),
                    color = if (enabled) MaterialTheme.colorScheme.onSurface
                    else MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1
                )
                if (value != null) {
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = value,
                        style = IptvText.caption.copy(fontSize = 12.sp),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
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
                        .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.10f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }
        }
    }
}

private fun isHttpUrl(value: String): Boolean {
    val trimmed = value.trim()
    val scheme = trimmed.substringBefore("://", "")
    return (scheme.equals("http", true) || scheme.equals("https", true)) &&
        trimmed.substringAfter("://", "").isNotBlank()
}

private fun apiHost(url: String): String? {
    val trimmed = url.trim()
    val schemeEnd = trimmed.indexOf("://")
    val start = if (schemeEnd >= 0) schemeEnd + 3 else 0
    val end = trimmed.indexOfAny(charArrayOf('/', '?', '#'), start)
        .let { if (it == -1) trimmed.length else it }
    return trimmed.substring(start, end).takeIf { it.isNotBlank() }
}

private fun ThemeModeOption.labelRes(): Int = when (this) {
    ThemeModeOption.LIGHT -> R.string.theme_light
    ThemeModeOption.DARK -> R.string.theme_dark
    ThemeModeOption.SYSTEM -> R.string.theme_system
}
