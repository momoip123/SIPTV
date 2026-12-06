package com.iptv.player.ui.navigation

import android.content.Context
import android.content.Intent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.core.tween
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.iptv.player.R
import androidx.lifecycle.viewmodel.compose.viewModel
import com.iptv.player.di.AppViewModels
import com.iptv.player.ui.components.AddSourceTypeDialog
import com.iptv.player.feature.channel.ChannelScreen
import com.iptv.player.feature.config.ConfigScreen
import com.iptv.player.feature.player.PlayerActivity
import com.iptv.player.feature.profile.AboutScreen
import com.iptv.player.feature.profile.AiSubtitleSettingsScreen
import com.iptv.player.feature.profile.DecoderSettingsScreen
import com.iptv.player.feature.profile.LanguageSettingsScreen
import com.iptv.player.feature.profile.LogoManagerScreen
import com.iptv.player.feature.profile.ViewModeScreen
import com.iptv.player.feature.profile.WeatherApiScreen
import com.iptv.player.feature.profile.FavoritesScreen
import com.iptv.player.feature.profile.HistoryScreen
import com.iptv.player.feature.profile.ProfileScreen
import com.iptv.player.feature.radio.RadioPlayerActivity
import com.iptv.player.feature.radio.RadioScreen
import com.iptv.player.feature.profile.ProxySettingsScreen
import com.iptv.player.feature.shua.ShuaShuaScreen
import com.iptv.player.feature.source.AddSourceScreen
import com.iptv.player.feature.source.AddWebChannelScreen

@Composable
fun MainScreen(
    navController: NavHostController = rememberNavController(),
    /** 播放页「去配置 EPG」等入口带过来的目标 tab */
    requestedTab: String? = null,
    onTabConsumed: () -> Unit = {}
) {
    val context = LocalContext.current
    // 双击底栏「频道」→ 列表回顶；频道页加号选择 EPG → 跳配置页并直接开添加框
    var channelScrollSignal by remember { mutableIntStateOf(0) }
    var epgAddSignal by remember { mutableIntStateOf(0) }
    var showAddMenu by remember { mutableStateOf(false) }
    // 从配置页进的「添加源」：保存后要回到配置页，而不是跳去频道页
    var addSourceReturnTo by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(requestedTab) {
        val target = requestedTab?.takeIf { it in Routes.topLevel } ?: return@LaunchedEffect
        if (navController.currentDestination?.route?.substringBefore('?') == target) {
            onTabConsumed()
            return@LaunchedEffect
        }
        navController.navigate(target) {
            popUpTo(navController.graph.findStartDestination().id) { inclusive = false }
            launchSingleTop = true
        }
        onTabConsumed()
    }
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route?.substringBefore('?')
    val showBottomBar = currentRoute in Routes.topLevel

    // 底部导航改为悬浮胶囊：不占 Scaffold 的 bottomBar 空间，直接浮在内容之上，
    // 内容区靠 110dp 的 contentBottomInset 保证最后一条卡片能完整滑出。
    Box(modifier = Modifier.fillMaxSize()) {
        Box(
            modifier = Modifier
                .fillMaxSize()
        ) {
            NavHost(
                navController = navController,
                startDestination = requestedTab?.takeIf { it in Routes.topLevel } ?: Routes.CHANNEL,
                modifier = Modifier.fillMaxSize(),
                // 页面切换只做很轻的淡入 + 8% 横向位移，保持干脆、不拖沓
                enterTransition = {
                    fadeIn(tween(220)) + slideInHorizontally(tween(240)) { it / 12 }
                },
                exitTransition = { fadeOut(tween(160)) },
                popEnterTransition = { fadeIn(tween(200)) },
                popExitTransition = { fadeOut(tween(140)) }
            ) {
                composable(Routes.CHANNEL) {
                    ChannelScreen(
                        onPlayChannel = { channelId, sourceId ->
                            context.startPlayer(channelId, sourceId)
                        },
                        onAddSource = { navController.switchTab(Routes.ADD) },
                        scrollToTopSignal = channelScrollSignal
                    )
                }

                composable(Routes.RADIO) {
                    RadioScreen(
                        onPlayRadio = { channelId -> context.startRadio(channelId) },
                        onAddSource = { navController.navigate(Routes.ADD_RADIO) }
                    )
                }

                composable(Routes.ADD_RADIO) {
                    AddSourceScreen(
                        onSaved = {
                            if (!navController.popBackStack()) {
                                navController.switchTab(Routes.RADIO)
                            }
                        },
                        radio = true,
                        viewModel = viewModel(factory = AppViewModels.addRadioSource)
                    )
                }

                composable(Routes.ADD) {
                    AddSourceScreen(
                        onSaved = {
                            val target = addSourceReturnTo ?: Routes.CHANNEL
                            addSourceReturnTo = null
                            navController.switchTab(target)
                        }
                    )
                }

                composable(Routes.ADD_AUTO) {
                    AddSourceScreen(
                        onSaved = {
                            if (!navController.popBackStack()) {
                                navController.switchTab(Routes.CONFIG)
                            }
                        },
                        autoRefresh = true,
                        viewModel = viewModel(factory = AppViewModels.addAutoSource)
                    )
                }

                composable(Routes.ADD_WEB) {
                    AddWebChannelScreen(
                        onBack = { navController.popBackStack() },
                        onSaved = { navController.switchTab(Routes.CHANNEL) }
                    )
                }

                composable(Routes.CONFIG) {
                    ConfigScreen(
                        onNavigateAddSource = {
                            addSourceReturnTo = Routes.CONFIG
                            navController.switchTab(Routes.ADD)
                        },
                        onNavigateAddWeb = { navController.navigate(Routes.ADD_WEB) },
                        onNavigateAddAuto = { navController.navigate(Routes.ADD_AUTO) },
                        onNavigateAddRadio = { navController.navigate(Routes.ADD_RADIO) },
                        epgAddSignal = epgAddSignal,
                        onEpgAddConsumed = { epgAddSignal = 0 }
                    )
                }

                composable(Routes.PROFILE) {
                    ProfileScreen(
                        onOpenProxy = { navController.navigate(Routes.PROXY) },
                        onOpenView = { navController.navigate(Routes.PROFILE_VIEW) },
                        onOpenLanguage = { navController.navigate(Routes.PROFILE_LANGUAGE) },
                        onOpenDecoder = { navController.navigate(Routes.PROFILE_DECODER) },
                        onOpenLogo = { navController.navigate(Routes.PROFILE_LOGO) },
                        onOpenWeather = { navController.navigate(Routes.PROFILE_WEATHER) },
                        onOpenAiSubtitle = { navController.navigate(Routes.PROFILE_AI_SUBTITLE) },
                        onPlayChannel = { channelId, sourceId ->
                            context.startPlayer(channelId, sourceId)
                        }
                    )
                }

                composable(Routes.FAVORITES) {
                    FavoritesScreen(
                        onBack = null,
                        onPlayChannel = { channelId, sourceId ->
                            context.startPlayer(channelId, sourceId)
                        }
                    )
                }

                composable(Routes.SHUA) {
                    ShuaShuaScreen(
                        isActive = currentRoute == Routes.SHUA,
                        onPlayFullscreen = { channelId, sourceId ->
                            context.startPlayer(channelId, sourceId, fullscreen = true)
                        },
                        onOpenConfig = { navController.switchTab(Routes.CONFIG) }
                    )
                }

                composable(Routes.HISTORY) {
                    HistoryScreen(
                        onBack = { navController.popBackStack() },
                        onPlayChannel = { channelId, sourceId ->
                            context.startPlayer(channelId, sourceId)
                        }
                    )
                }

                composable(Routes.ABOUT) {
                    AboutScreen(onBack = { navController.popBackStack() })
                }

                composable(Routes.PROXY) {
                    ProxySettingsScreen(onBack = { navController.popBackStack() })
                }

                composable(Routes.PROFILE_VIEW) {
                    ViewModeScreen(onBack = { navController.popBackStack() })
                }

                composable(Routes.PROFILE_LANGUAGE) {
                    LanguageSettingsScreen(onBack = { navController.popBackStack() })
                }

                composable(Routes.PROFILE_DECODER) {
                    DecoderSettingsScreen(onBack = { navController.popBackStack() })
                }

                composable(Routes.PROFILE_LOGO) {
                    LogoManagerScreen(onBack = { navController.popBackStack() })
                }

                composable(Routes.PROFILE_WEATHER) {
                    WeatherApiScreen(onBack = { navController.popBackStack() })
                }

                composable(Routes.PROFILE_AI_SUBTITLE) {
                    AiSubtitleSettingsScreen(onBack = { navController.popBackStack() })
                }
            }
        }

        if (showBottomBar) {
            IptvBottomBar(
                currentRoute = currentRoute,
                onSelect = { route -> navController.switchTab(route) },
                onDoubleTap = { route ->
                    if (route == Routes.CHANNEL && currentRoute == Routes.CHANNEL) {
                        channelScrollSignal++
                    }
                },
                onAddClick = { showAddMenu = true },
                modifier = Modifier.align(Alignment.BottomCenter)
            )
        }
    }

    if (showAddMenu) {
        AddSourceTypeDialog(
            onDismiss = { showAddMenu = false },
            onAddSource = {
                showAddMenu = false
                addSourceReturnTo = null
                navController.switchTab(Routes.ADD)
            },
            onAddEpg = {
                showAddMenu = false
                epgAddSignal++
                navController.switchTab(Routes.CONFIG)
            },
            onAddWeb = {
                showAddMenu = false
                navController.navigate(Routes.ADD_WEB)
            },
            onAddAuto = {
                showAddMenu = false
                navController.navigate(Routes.ADD_AUTO)
            },
            onAddRadio = {
                showAddMenu = false
                navController.navigate(Routes.ADD_RADIO)
            }
        )
    }
}

private fun NavHostController.switchTab(route: String) {
    navigate(route) {
        popUpTo(graph.findStartDestination().id) { saveState = true }
        launchSingleTop = true
        restoreState = true
    }
}

private fun Context.startRadio(channelId: Long) {
    startActivity(
        Intent(this, RadioPlayerActivity::class.java)
            .putExtra(RadioPlayerActivity.EXTRA_CHANNEL_ID, channelId)
    )
}

private fun Context.startPlayer(
    channelId: Long,
    sourceId: Long?,
    fullscreen: Boolean = false
) {
    val intent = Intent(this, PlayerActivity::class.java).apply {
        putExtra(PlayerActivity.EXTRA_CHANNEL_ID, channelId)
        if (sourceId != null) putExtra(PlayerActivity.EXTRA_SOURCE_ID, sourceId)
        if (fullscreen) putExtra(PlayerActivity.EXTRA_START_FULLSCREEN, true)
    }
    startActivity(intent)
}
