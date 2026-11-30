package com.iptv.player

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.iptv.player.core.designsystem.theme.IptvTheme
import com.iptv.player.core.designsystem.theme.ThemeMode
import com.iptv.player.core.util.AppLanguage
import com.iptv.player.domain.model.AppPreferences
import com.iptv.player.domain.model.ThemeModeOption
import com.iptv.player.ui.navigation.MainScreen

class MainActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)

        val container = (application as IptvApplication).container

        setContent {
            val preferences by container.settings.appPreferences
                .collectAsStateWithLifecycle(initialValue = AppPreferences())

            LaunchedEffect(preferences.appLanguage) {
                AppLanguage.apply(this@MainActivity, preferences.appLanguage)
            }

            IptvTheme(themeMode = preferences.themeMode.toThemeMode()) {
                MainScreen()
            }
        }
    }
}

fun ThemeModeOption.toThemeMode(): ThemeMode = when (this) {
    ThemeModeOption.LIGHT -> ThemeMode.LIGHT
    ThemeModeOption.DARK -> ThemeMode.DARK
    ThemeModeOption.SYSTEM -> ThemeMode.SYSTEM
}
