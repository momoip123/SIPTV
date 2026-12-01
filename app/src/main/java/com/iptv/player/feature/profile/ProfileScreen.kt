package com.iptv.player.feature.profile

import android.os.Build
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Info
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
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.iptv.player.R
import com.iptv.player.core.designsystem.theme.BrandBlue
import com.iptv.player.core.designsystem.theme.BrandBlueDeep
import com.iptv.player.core.designsystem.theme.BrandBlueSoft
import com.iptv.player.core.designsystem.theme.BrandBlueStart
import com.iptv.player.core.designsystem.theme.IptvRadius
import com.iptv.player.core.designsystem.theme.IptvSpacing
import com.iptv.player.core.designsystem.theme.IptvText
import com.iptv.player.core.designsystem.theme.SurfaceBlueWhiteAlt
import com.iptv.player.core.designsystem.theme.SurfaceWhite
import com.iptv.player.core.designsystem.theme.TextPrimary
import com.iptv.player.core.designsystem.theme.TextTertiary
import com.iptv.player.core.designsystem.theme.TextSecondary
import com.iptv.player.core.util.AppLanguage
import com.iptv.player.di.AppViewModels
import com.iptv.player.domain.model.ThemeModeOption
import com.iptv.player.ui.components.IptvCard
import com.iptv.player.ui.components.IptvDivider
import com.iptv.player.ui.components.IptvTopBar
import com.iptv.player.ui.components.iptvPageGradient
import com.iptv.player.ui.components.PrimaryButton
import com.iptv.player.ui.components.cardShadow

@Composable
fun ProfileScreen(
    onOpenFavorites: () -> Unit,
    onOpenHistory: () -> Unit,
    onOpenAbout: () -> Unit,
    onPlayChannel: (channelId: Long, sourceId: Long?) -> Unit,
    viewModel: ProfileViewModel = viewModel(factory = AppViewModels.profile)
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val snackbarHostState = remember { SnackbarHostState() }

    var showLanguagePicker by remember { mutableStateOf(false) }
    var showThemePicker by remember { mutableStateOf(false) }
    var showFeedback by remember { mutableStateOf(false) }
    var showLoginInfo by remember { mutableStateOf(false) }
    var showUpdateInfo by remember { mutableStateOf(false) }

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
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
        ) {
            IptvTopBar(title = stringResource(R.string.profile_title))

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

            Spacer(modifier = Modifier.height(13.dp))

            IptvCard(modifier = Modifier.padding(horizontal = IptvSpacing.screenHorizontal)) {
                Column(modifier = Modifier.padding(horizontal = 15.dp, vertical = 2.dp)) {
                    MenuRow(
                        icon = Icons.Filled.Favorite,
                        title = stringResource(R.string.profile_favorites),
                        value = state.favoriteCount.toString(),
                        onClick = onOpenFavorites
                    )
                    IptvDivider()
                    MenuRow(
                        icon = Icons.Filled.History,
                        title = stringResource(R.string.profile_history),
                        value = state.historyCount.toString(),
                        onClick = onOpenHistory
                    )
                    IptvDivider()
                    MenuRow(
                        icon = Icons.Filled.PlayCircle,
                        title = stringResource(R.string.profile_records),
                        onClick = onOpenHistory
                    )
                    IptvDivider()
                    MenuRow(
                        icon = Icons.Outlined.CloudOff,
                        title = stringResource(R.string.profile_offline),
                        value = stringResource(R.string.profile_offline_desc),
                        enabled = false,
                        onClick = {}
                    )
                }
            }

            Spacer(modifier = Modifier.height(13.dp))

            IptvCard(modifier = Modifier.padding(horizontal = IptvSpacing.screenHorizontal)) {
                Column(modifier = Modifier.padding(horizontal = 15.dp, vertical = 2.dp)) {
                    MenuRow(
                        icon = Icons.Filled.Language,
                        title = stringResource(R.string.profile_language),
                        value = AppLanguage.displayName(state.preferences.appLanguage),
                        onClick = { showLanguagePicker = true }
                    )
                    IptvDivider()
                    MenuRow(
                        icon = Icons.Filled.Palette,
                        title = stringResource(R.string.profile_appearance),
                        value = stringResource(state.preferences.themeMode.labelRes()),
                        onClick = { showThemePicker = true }
                    )
                }
            }

            Spacer(modifier = Modifier.height(13.dp))

            IptvCard(modifier = Modifier.padding(horizontal = IptvSpacing.screenHorizontal)) {
                Column(modifier = Modifier.padding(horizontal = 15.dp, vertical = 2.dp)) {
                    MenuRow(
                        icon = Icons.Filled.Info,
                        title = stringResource(R.string.profile_about),
                        onClick = onOpenAbout
                    )
                    IptvDivider()
                    MenuRow(
                        icon = Icons.Filled.Send,
                        title = stringResource(R.string.profile_feedback),
                        onClick = { showFeedback = true }
                    )
                    IptvDivider()
                    MenuRow(
                        icon = Icons.Filled.SystemUpdate,
                        title = stringResource(R.string.profile_check_update),
                        onClick = viewModel::checkUpdate
                    )
                    IptvDivider()
                    MenuRow(
                        icon = Icons.Filled.Info,
                        title = stringResource(R.string.profile_version),
                        value = state.versionName,
                        onClick = onOpenAbout
                    )
                }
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
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    viewModel.setLanguage(tag)
                                    showLanguagePicker = false
                                }
                                .padding(vertical = IptvSpacing.xs),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            RadioButton(
                                selected = state.preferences.appLanguage == tag,
                                onClick = {
                                    viewModel.setLanguage(tag)
                                    showLanguagePicker = false
                                }
                            )
                            Text(label, style = MaterialTheme.typography.bodyMedium)
                        }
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
                TextButton(onClick = { showLanguagePicker = false }) {
                    Text(stringResource(R.string.action_close))
                }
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
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    viewModel.setThemeMode(mode)
                                    showThemePicker = false
                                }
                                .padding(vertical = IptvSpacing.xs),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            RadioButton(
                                selected = state.preferences.themeMode == mode,
                                onClick = {
                                    viewModel.setThemeMode(mode)
                                    showThemePicker = false
                                }
                            )
                            Text(
                                text = stringResource(mode.labelRes()),
                                style = MaterialTheme.typography.bodyMedium
                            )
                            if (mode == ThemeModeOption.DARK) {
                                Spacer(modifier = Modifier.width(IptvSpacing.sm))
                                Text(
                                    text = stringResource(R.string.profile_dark_beta),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showThemePicker = false }) {
                    Text(stringResource(R.string.action_close))
                }
            }
        )
    }

    if (showLoginInfo) {
        AlertDialog(
            onDismissRequest = { showLoginInfo = false },
            title = { Text(stringResource(R.string.profile_login)) },
            text = { Text(stringResource(R.string.profile_login_desc)) },
            confirmButton = {
                TextButton(onClick = { showLoginInfo = false }) {
                    Text(stringResource(R.string.action_ok))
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
                TextButton(onClick = { showFeedback = false }) {
                    Text(stringResource(R.string.action_close))
                }
            }
        )
    }

    if (showUpdateInfo) {
        AlertDialog(
            onDismissRequest = { showUpdateInfo = false },
            title = { Text(stringResource(R.string.profile_check_update)) },
            text = { Text(stringResource(R.string.profile_update_latest)) },
            confirmButton = {
                TextButton(onClick = { showUpdateInfo = false }) {
                    Text(stringResource(R.string.action_ok))
                }
            }
        )
    }
}

@Composable
private fun ProfileHeader(versionName: String, onLogin: () -> Unit) {
    Box(
        modifier = Modifier
            .padding(horizontal = IptvSpacing.screenHorizontal)
            .fillMaxWidth()
            .shadow(
                elevation = 16.dp,
                shape = RoundedCornerShape(IptvRadius.hero),
                ambientColor = Color(0x521E63E6),
                spotColor = Color(0x521E63E6)
            )
            .clip(RoundedCornerShape(IptvRadius.hero))
            .background(Brush.linearGradient(listOf(BrandBlueStart, BrandBlueDeep)))
    ) {
        // 右上角装饰圆（截图里的浮光）
        Box(
            modifier = Modifier
                .align(Alignment.TopEnd)
                .offset(x = 50.dp, y = (-50).dp)
                .size(180.dp)
                .background(Color.White.copy(alpha = 0.12f), CircleShape)
        )
        Column(modifier = Modifier.padding(18.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(50.dp)
                        .clip(CircleShape)
                        .background(Color.White.copy(alpha = 0.22f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Filled.Person,
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(26.dp)
                    )
                }
                Spacer(modifier = Modifier.width(14.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.profile_guest),
                        style = IptvText.statValue.copy(fontSize = 19.sp, fontWeight = FontWeight.ExtraBold),
                        color = Color.White
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = stringResource(R.string.profile_guest_desc),
                        style = IptvText.caption,
                        color = Color.White.copy(alpha = 0.85f)
                    )
                }
            }
            Spacer(modifier = Modifier.height(14.dp))
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(44.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(Color.White)
                    .clickable(onClick = onLogin),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = stringResource(R.string.profile_login),
                    style = IptvText.statValue.copy(fontSize = 15.sp, fontWeight = FontWeight.Bold),
                    color = BrandBlue
                )
            }
            Spacer(modifier = Modifier.height(10.dp))
            Text(
                text = "IPTV Player v$versionName",
                style = IptvText.badge,
                color = Color.White.copy(alpha = 0.80f)
            )
        }
    }
}

@Composable
private fun StatsRow(sources: Int, channels: Int, favorites: Int, history: Int) {
    IptvCard(modifier = Modifier.padding(horizontal = IptvSpacing.screenHorizontal)) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 13.dp)
        ) {
            StatItem(stringResource(R.string.profile_stat_sources), sources, Modifier.weight(1f))
            StatItem(stringResource(R.string.profile_stat_channels), channels, Modifier.weight(1f))
            StatItem(stringResource(R.string.profile_stat_favorites), favorites, Modifier.weight(1f))
            StatItem(stringResource(R.string.profile_stat_history), history, Modifier.weight(1f))
        }
    }
}

@Composable
private fun StatItem(label: String, value: Int, modifier: Modifier = Modifier) {
    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = value.toString(),
            style = IptvText.statValue,
            color = BrandBlue
        )
        Spacer(modifier = Modifier.height(3.dp))
        Text(
            text = label,
            style = IptvText.statLabel,
            color = TextTertiary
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
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clickable(enabled = enabled, onClick = onClick)
            .padding(vertical = 13.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(33.dp)
                .clip(RoundedCornerShape(IptvRadius.tile))
                .background(if (enabled) BrandBlueSoft else SurfaceBlueWhiteAlt),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (enabled) BrandBlue else TextTertiary,
                modifier = Modifier.size(18.dp)
            )
        }
        Spacer(modifier = Modifier.width(12.dp))
        Text(
            text = title,
            style = IptvText.cardTitle.copy(fontWeight = FontWeight.SemiBold),
            color = if (enabled) TextPrimary else TextTertiary,
            modifier = Modifier.weight(1f)
        )
        if (value != null) {
            Text(
                text = value,
                style = IptvText.caption,
                color = TextTertiary
            )
            Spacer(modifier = Modifier.width(6.dp))
        }
        if (enabled) {
            Icon(
                imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                contentDescription = null,
                tint = TextTertiary,
                modifier = Modifier.size(18.dp)
            )
        }
    }
}

private fun ThemeModeOption.labelRes(): Int = when (this) {
    ThemeModeOption.LIGHT -> R.string.theme_light
    ThemeModeOption.DARK -> R.string.theme_dark
    ThemeModeOption.SYSTEM -> R.string.theme_system
}
