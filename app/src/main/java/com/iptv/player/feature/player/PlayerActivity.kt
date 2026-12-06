package com.iptv.player.feature.player

import android.content.Intent
import android.content.pm.ActivityInfo
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import com.iptv.player.MainActivity
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import com.iptv.player.core.designsystem.theme.IptvTheme
import com.iptv.player.di.AppViewModels
import com.iptv.player.feature.web.WebPlayerActivity

/**
 * 独立的播放页 Activity：
 * - 单独的生命周期，便于横竖屏切换与沉浸式全屏
 * - 播放器实例托管在 ViewModel 中，旋转时不会重建播放器
 */
class PlayerActivity : ComponentActivity() {

    companion object {
        const val EXTRA_CHANNEL_ID = "extra_channel_id"
        const val EXTRA_SOURCE_ID = "extra_source_id"
        const val EXTRA_START_FULLSCREEN = "extra_start_fullscreen"
    }

    private val playerViewModel: PlayerViewModel by viewModels { AppViewModels.player }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)

        val channelId = intent.getLongExtra(EXTRA_CHANNEL_ID, -1L)
        if (savedInstanceState == null && intent.getBooleanExtra(EXTRA_START_FULLSCREEN, false)) {
            requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
        }
        intent.removeExtra(EXTRA_START_FULLSCREEN)

        setContent {
            IptvTheme {
                LaunchedEffect(channelId) {
                    if (channelId > 0) playerViewModel.openChannel(channelId)
                }
                // 频道是 H5 直播页时，转交给网页播放页，避免 ExoPlayer 去解析页面地址
                val webPage by playerViewModel.webPage.collectAsState()
                LaunchedEffect(webPage) {
                    val target = webPage ?: return@LaunchedEffect
                    val opened = runCatching {
                        startActivity(
                            Intent(this@PlayerActivity, WebPlayerActivity::class.java).apply {
                                putExtra(WebPlayerActivity.EXTRA_URL, target.url)
                                putExtra(WebPlayerActivity.EXTRA_TITLE, target.name)
                            }
                        )
                    }.isSuccess
                    playerViewModel.consumeWebPage()
                    if (opened) {
                        finish()
                    } else {
                        // 打不开网页播放页时退回到播放页的错误提示，而不是直接把 App 带走
                        playerViewModel.reportExternalError("网页播放页启动失败")
                    }
                }
                PlayerScreen(
                    viewModel = playerViewModel,
                    onBack = { finish() },
                    onOpenConfig = {
                        startActivity(
                            Intent(this@PlayerActivity, MainActivity::class.java).apply {
                                putExtra(MainActivity.EXTRA_OPEN_TAB, com.iptv.player.ui.navigation.Routes.CONFIG)
                                addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP)
                            }
                        )
                        finish()
                    }
                )
            }
        }
    }

    override fun onPause() {
        super.onPause()
        playerViewModel.onPauseCalled()
    }
}
