package com.iptv.player.ui.navigation

import android.content.Context
import android.content.Intent
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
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
import com.iptv.player.feature.channel.ChannelScreen
import com.iptv.player.feature.config.ConfigScreen
import com.iptv.player.feature.player.PlayerActivity
import com.iptv.player.feature.profile.AboutScreen
import com.iptv.player.feature.profile.FavoritesScreen
import com.iptv.player.feature.profile.HistoryScreen
import com.iptv.player.feature.profile.ProfileScreen
import com.iptv.player.feature.source.AddSourceScreen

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
                // 页面切换不做任何淡入淡出 / 位移过渡，直接瞬时切换
                enterTransition = { EnterTransition.None },
                exitTransition = { ExitTransition.None },
                popEnterTransition = { EnterTransition.None },
                popExitTransition = { ExitTransition.None }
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

                composable(Routes.ADD) {
                    AddSourceScreen(
                        onSaved = { navController.switchTab(Routes.CHANNEL) }
                    )
                }

                composable(Routes.CONFIG) {
                    ConfigScreen(
                        onNavigateAddSource = { navController.switchTab(Routes.ADD) },
                        epgAddSignal = epgAddSignal
                    )
                }

                composable(Routes.PROFILE) {
                    ProfileScreen(
                        onOpenFavorites = { navController.navigate(Routes.FAVORITES) },
                        onOpenHistory = { navController.navigate(Routes.HISTORY) },
                        onOpenAbout = { navController.navigate(Routes.ABOUT) },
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
        AddTypeDialog(
            onDismiss = { showAddMenu = false },
            onAddSource = {
                showAddMenu = false
                navController.switchTab(Routes.ADD)
            },
            onAddEpg = {
                showAddMenu = false
                epgAddSignal++
                navController.switchTab(Routes.CONFIG)
            }
        )
    }
}

/** 右下角加号：两个添加类型 */
@Composable
private fun AddTypeDialog(
    onDismiss: () -> Unit,
    onAddSource: () -> Unit,
    onAddEpg: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.nav_add)) },
        text = {
            Column {
                AddTypeRow(stringResource(R.string.config_add_source), onAddSource)
                AddTypeRow(stringResource(R.string.config_epg_add), onAddEpg)
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_close)) }
        }
    )
}

@Composable
private fun AddTypeRow(label: String, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(text = label, style = MaterialTheme.typography.bodyLarge)
    }
}

private fun NavHostController.switchTab(route: String) {
    navigate(route) {
        popUpTo(graph.findStartDestination().id) { saveState = true }
        launchSingleTop = true
        restoreState = true
    }
}

private fun Context.startPlayer(channelId: Long, sourceId: Long?) {
    val intent = Intent(this, PlayerActivity::class.java).apply {
        putExtra(PlayerActivity.EXTRA_CHANNEL_ID, channelId)
        if (sourceId != null) putExtra(PlayerActivity.EXTRA_SOURCE_ID, sourceId)
    }
    startActivity(intent)
}
