package com.iptv.player.ui.navigation

import android.content.Context
import android.content.Intent
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.iptv.player.feature.channel.ChannelScreen
import com.iptv.player.feature.config.ConfigScreen
import com.iptv.player.feature.epg.EpgMappingScreen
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

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        bottomBar = {
            if (showBottomBar) {
                IptvBottomBar(
                    currentRoute = currentRoute,
                    onSelect = { route -> navController.switchTab(route) }
                )
            }
        }
    ) { padding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
        ) {
            NavHost(
                navController = navController,
                startDestination = requestedTab?.takeIf { it in Routes.topLevel } ?: Routes.CHANNEL,
                modifier = Modifier.fillMaxSize()
            ) {
                composable(Routes.CHANNEL) {
                    ChannelScreen(
                        onPlayChannel = { channelId, sourceId ->
                            context.startPlayer(channelId, sourceId)
                        },
                        onAddSource = { navController.switchTab(Routes.ADD) },
                        onOpenConfig = { navController.switchTab(Routes.CONFIG) }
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
                        onOpenEpgMapping = { sourceId ->
                            navController.navigate(Routes.epgMapping(sourceId))
                        }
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
                        onBack = { navController.popBackStack() },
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

                composable(
                    route = Routes.EPG_MAPPING,
                    arguments = listOf(
                        navArgument("sourceId") {
                            type = NavType.LongType
                            defaultValue = -1L
                        }
                    )
                ) { entry ->
                    val sourceId = entry.arguments?.getLong("sourceId") ?: -1L
                    EpgMappingScreen(
                        sourceId = sourceId.takeIf { it > 0 },
                        onBack = { navController.popBackStack() }
                    )
                }
            }
        }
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
