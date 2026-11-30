package com.iptv.player.feature.player

import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.runtime.LaunchedEffect
import com.iptv.player.core.designsystem.theme.IptvTheme
import com.iptv.player.di.AppViewModels

/**
 * 独立的播放页 Activity：
 * - 单独的生命周期，便于横竖屏切换与沉浸式全屏
 * - 播放器实例托管在 ViewModel 中，旋转时不会重建播放器
 */
class PlayerActivity : ComponentActivity() {

    companion object {
        const val EXTRA_CHANNEL_ID = "extra_channel_id"
        const val EXTRA_SOURCE_ID = "extra_source_id"
    }

    private val playerViewModel: PlayerViewModel by viewModels { AppViewModels.player }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)

        val channelId = intent.getLongExtra(EXTRA_CHANNEL_ID, -1L)

        setContent {
            IptvTheme {
                LaunchedEffect(channelId) {
                    if (channelId > 0) playerViewModel.openChannel(channelId)
                }
                PlayerScreen(
                    viewModel = playerViewModel,
                    onBack = { finish() }
                )
            }
        }
    }

    override fun onPause() {
        super.onPause()
        playerViewModel.onPauseCalled()
    }
}
