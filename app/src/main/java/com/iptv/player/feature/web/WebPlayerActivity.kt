package com.iptv.player.feature.web

import android.content.pm.ActivityInfo
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import com.iptv.player.core.designsystem.theme.IptvTheme

/**
 * 网页频道播放页。
 *
 * 有些地方台的直播只给一个 H5 播放页（如 `live_wap_650.html`），页面里带着下载引导、
 * 标题、节目单，真正的流由页面脚本再去接口取。这里用 WebView 打开这个页面，
 * 再把页面里的播放器接管成全屏自动播放，用户看到的就只是画面。
 */
class WebPlayerActivity : ComponentActivity() {

    companion object {
        const val EXTRA_URL = "extra_web_url"
        const val EXTRA_TITLE = "extra_web_title"
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)

        val url = intent.getStringExtra(EXTRA_URL).orEmpty()
        val title = intent.getStringExtra(EXTRA_TITLE).orEmpty()
        if (url.isBlank()) {
            finish()
            return
        }

        // 网页直播按横屏观看；用户自己转回竖屏也跟随传感器
        if (savedInstanceState == null) {
            requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
        }

        // 沉浸式：状态栏/导航栏不占位，视频可以铺到整屏
        WindowCompat.setDecorFitsSystemWindows(window, false)
        WindowInsetsControllerCompat(window, window.decorView).apply {
            hide(WindowInsetsCompat.Type.systemBars())
            systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        }

        setContent {
            IptvTheme {
                WebPlayerScreen(
                    url = url,
                    title = title,
                    onBack = { finish() }
                )
            }
        }
    }
}
