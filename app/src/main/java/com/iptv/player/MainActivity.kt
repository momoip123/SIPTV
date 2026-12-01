package com.iptv.player

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.core.view.WindowCompat
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.iptv.player.core.designsystem.theme.IptvTheme
import com.iptv.player.core.designsystem.theme.ThemeMode
import com.iptv.player.core.util.LocaleStore
import com.iptv.player.core.util.wrapLocale
import com.iptv.player.domain.model.AppPreferences
import com.iptv.player.domain.model.ThemeModeOption
import com.iptv.player.ui.navigation.MainScreen

class MainActivity : ComponentActivity() {

    companion object {
        /** 从播放页跳回主界面时指定要打开的一级 tab，例如 "config" */
        const val EXTRA_OPEN_TAB = "extra_open_tab"
    }

    private val requestedTab = mutableStateOf<String?>(null)

    override fun attachBaseContext(newBase: android.content.Context) {
        val tag = LocaleStore.read(newBase)
        super.attachBaseContext(newBase.wrapLocale(tag))
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        requestedTab.value = intent?.getStringExtra(EXTRA_OPEN_TAB)
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        // 页面内容延伸到屏幕边缘，顶栏内部用状态栏高度的内边距让标题落在状态栏下方，
        // 避免标题被状态栏遮挡。
        WindowCompat.setDecorFitsSystemWindows(window, false)

        val container = (application as IptvApplication).container

        setContent {
            val preferences by container.settings.appPreferences
                .collectAsStateWithLifecycle(initialValue = AppPreferences())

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
