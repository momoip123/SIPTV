package com.iptv.player.feature.radio

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.core.content.ContextCompat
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

    /** Android 13+ 要用户允许后才能显示播放通知 */
    private val notificationPermission =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) { }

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

        askNotificationPermission()

        setContent {
            IptvTheme {
                val state by viewModel.state.collectAsStateWithLifecycle()
                RadioPlayerScreen(
                    state = state,
                    onBack = { finish() },
                    onTogglePlayPause = viewModel::togglePlayPause,
                    onRetry = viewModel::retry,
                    onStop = {
                        viewModel.stopPlayback()
                        finish()
                    }
                )
            }
        }
    }

    private fun askNotificationPermission() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return
        val granted = ContextCompat.checkSelfPermission(
            this,
            Manifest.permission.POST_NOTIFICATIONS
        ) == PackageManager.PERMISSION_GRANTED
        if (!granted) {
            notificationPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }
}
