package com.iptv.player.feature.web

import android.content.pm.ActivityInfo
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import com.iptv.player.core.designsystem.theme.IptvTheme

/**
 * 网页频道播放页。
 *
 * 有些地方台的直播只给一个 H5 播放页（如 `live_wap_650.html`），页面里带着下载引导、
 * 标题、节目单，真正的流由页面脚本再去接口取。这里用 WebView 打开这个页面，
 * 再把页面里的播放器接管成铺满窗口的画面。
 *
 * 进入时和普通播放页一致：跟随系统方向、状态栏正常显示，需要沉浸式再手动点全屏。
 */
class WebPlayerActivity : ComponentActivity() {

    companion object {
        const val EXTRA_URL = "extra_web_url"
        const val EXTRA_TITLE = "extra_web_title"
    }

    /** 是否处于手动全屏（横屏 + 隐藏系统栏） */
    private var fullscreen by mutableStateOf(false)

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

        // 不再强制横屏：进来就是普通播放页的样子，跟随系统方向，系统栏照常显示
        setContent {
            IptvTheme {
                WebPlayerScreen(
                    url = url,
                    title = title,
                    isFullscreen = fullscreen,
                    onToggleFullscreen = { setWebFullscreen(!fullscreen) },
                    onBack = { finish() }
                )
            }
        }
    }

    /** 手动切换全屏：和普通播放页的全屏按钮同一个行为 */
    private fun setWebFullscreen(value: Boolean) {
        fullscreen = value
        val controller = WindowInsetsControllerCompat(window, window.decorView)
        if (value) {
            requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
            controller.hide(WindowInsetsCompat.Type.systemBars())
            controller.systemBarsBehavior =
                WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        } else {
            requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
            controller.show(WindowInsetsCompat.Type.systemBars())
            controller.systemBarsBehavior =
                WindowInsetsControllerCompat.BEHAVIOR_DEFAULT
        }
    }
}
