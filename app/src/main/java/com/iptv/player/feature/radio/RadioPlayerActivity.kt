package com.iptv.player.feature.radio

import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.iptv.player.IptvApplication
import com.iptv.player.core.designsystem.theme.IptvTheme

/**
 * 收音机播放页：纯音频，进来就播，退出即停。
 */
class RadioPlayerActivity : ComponentActivity() {

    companion object {
        const val EXTRA_CHANNEL_ID = "extra_radio_channel_id"
    }

    private val channelId: Long by lazy { intent.getLongExtra(EXTRA_CHANNEL_ID, 0L) }

    private val viewModel: RadioPlayerViewModel by viewModels {
        viewModelFactory {
            initializer {
                RadioPlayerViewModel((application as IptvApplication).container, channelId)
            }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)

        if (channelId == 0L) {
            finish()
            return
        }

        setContent {
            IptvTheme {
                val state by viewModel.state.collectAsStateWithLifecycle()
                RadioPlayerScreen(
                    state = state,
                    onBack = { finish() },
                    onTogglePlayPause = viewModel::togglePlayPause,
                    onRetry = viewModel::retry
                )
            }
        }
    }

    override fun onStop() {
        super.onStop()
        // 没有前台服务，退到后台就停掉，避免在后台悄悄耗流量
        viewModel.pause()
    }
}
