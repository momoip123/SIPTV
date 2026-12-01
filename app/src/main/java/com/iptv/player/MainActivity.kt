package com.iptv.player

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.iptv.player.core.designsystem.theme.IptvTheme
import com.iptv.player.core.designsystem.theme.ThemeMode
import com.iptv.player.core.util.AppLanguage
import com.iptv.player.domain.model.AppPreferences
import com.iptv.player.domain.model.ThemeModeOption
import com.iptv.player.ui.navigation.MainScreen

class MainActivity : ComponentActivity() {

    companion object {
        /** 从播放页跳回主界面时指定要打开的一级 tab，例如 "config" */
        const val EXTRA_OPEN_TAB = "extra_open_tab"
    }

    private val requestedTab = mutableStateOf<String?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        requestedTab.value = intent?.getStringExtra(EXTRA_OPEN_TAB)
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        // 设计规范：不显示手机状态栏。隐藏状态栏并让内容从顶部开始，页面内不再额外留白。
        WindowCompat.setDecorFitsSystemWindows(window, true)
        WindowInsetsControllerCompat(window, window.decorView).apply {
            hide(WindowInsetsCompat.Type.statusBars())
            systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        }

        val container = (application as IptvApplication).container

        setContent {
            val preferences by container.settings.appPreferences
                .collectAsStateWithLifecycle(initialValue = AppPreferences())

            LaunchedEffect(preferences.appLanguage) {
                AppLanguage.apply(this@MainActivity, preferences.appLanguage)
            }

            IptvTheme(themeMode = preferences.themeMode.toThemeMode()) {
                MainScreen(
                    requestedTab = requestedTab.value,
                    onTabConsumed = { requestedTab.value = null }
                )
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        requestedTab.value = intent.getStringExtra(EXTRA_OPEN_TAB)
    }
}

fun ThemeModeOption.toThemeMode(): ThemeMode = when (this) {
    ThemeModeOption.LIGHT -> ThemeMode.LIGHT
    ThemeModeOption.DARK -> ThemeMode.DARK
    ThemeModeOption.SYSTEM -> ThemeMode.SYSTEM
}
