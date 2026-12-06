package com.iptv.player.feature.radio

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.iptv.player.R
import com.iptv.player.core.designsystem.theme.IptvText
import com.iptv.player.ui.components.IptvIconButton
import com.iptv.player.ui.components.iptvPageGradient

/**
 * 收音机播放页：大台标 + 台名 + 播放/暂停，深色渐变底，风格与播放页一致。
 */
@Composable
fun RadioPlayerScreen(
    state: RadioPlayerState,
    onBack: () -> Unit,
    onTogglePlayPause: () -> Unit,
    onRetry: () -> Unit,
    onStop: () -> Unit
) {
    val failed = state.error != null

    Box(
        modifier = Modifier
            .fillMaxSize()
            .iptvPageGradient()
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.statusBars)
                .windowInsetsPadding(WindowInsets.navigationBars)
                .padding(horizontal = 24.dp)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(56.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IptvIconButton(
                    icon = Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = stringResource(R.string.radio_back),
                    onClick = onBack
                )
                Spacer(modifier = Modifier.size(12.dp))
                Text(
                    text = stringResource(R.string.radio_title),
                    style = IptvText.body16,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.weight(1f))
                // 退出页面不会停止播音，这里给一个显式的「停止」入口
                IptvIconButton(
                    icon = Icons.Filled.Stop,
                    contentDescription = stringResource(R.string.radio_stop),
                    onClick = onStop
                )
            }

            Spacer(modifier = Modifier.weight(1f))

            StationLogo(
                name = state.name,
                logoUrl = state.logoUrl,
                size = 172.dp,
                modifier = Modifier.align(Alignment.CenterHorizontally)
            )
            Spacer(modifier = Modifier.height(26.dp))
            Text(
                text = state.name.ifBlank { stringResource(R.string.radio_title) },
                style = IptvText.pageTitle.copy(fontSize = 24.sp),
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = when (state.phase) {
                    RadioPlaybackPhase.ERROR -> stringResource(R.string.radio_error)
                    RadioPlaybackPhase.BUFFERING -> stringResource(R.string.radio_buffering)
                    RadioPlaybackPhase.PLAYING -> stringResource(R.string.radio_playing)
                    RadioPlaybackPhase.PAUSED -> stringResource(R.string.radio_paused)
                    RadioPlaybackPhase.IDLE -> stringResource(R.string.radio_connecting)
                },
                style = IptvText.caption,
                color = if (failed) Color(0xFFFF8A80)
                else MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
                modifier = Modifier
                    .fillMaxWidth()
                    .then(if (failed) Modifier.clickable(onClick = onRetry) else Modifier)
            )

            Spacer(modifier = Modifier.weight(1f))

            Box(
                modifier = Modifier
                    .align(Alignment.CenterHorizontally)
                    .size(76.dp)
                    .clip(CircleShape)
                    .background(
                        if (failed) Color(0x1FFFFFFF)
                        else MaterialTheme.colorScheme.primary
                    )
                    .clickable(onClick = if (failed) onRetry else onTogglePlayPause),
                contentAlignment = Alignment.Center
            ) {
                val busy = state.phase == RadioPlaybackPhase.BUFFERING ||
                    state.phase == RadioPlaybackPhase.IDLE
                if (busy && !failed) {
                    CircularProgressIndicator(
                        color = Color.White,
                        strokeWidth = 2.5.dp,
                        modifier = Modifier.size(26.dp)
                    )
                } else {
                    Icon(
                        imageVector = if (state.isPlaying) Icons.Filled.Pause
                        else Icons.Filled.PlayArrow,
                        contentDescription = stringResource(
                            if (state.isPlaying) R.string.radio_pause else R.string.radio_play
                        ),
                        tint = Color.White,
                        modifier = Modifier.size(34.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(56.dp))
        }
    }
}
