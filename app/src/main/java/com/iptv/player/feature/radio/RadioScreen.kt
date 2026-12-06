package com.iptv.player.feature.radio

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Radio
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import coil.compose.AsyncImage
import com.iptv.player.R
import com.iptv.player.core.designsystem.theme.IptvSpacing
import com.iptv.player.core.designsystem.theme.IptvText
import com.iptv.player.di.AppViewModels
import com.iptv.player.domain.model.Channel
import com.iptv.player.ui.components.AutoFitText
import com.iptv.player.ui.components.IptvCard
import com.iptv.player.ui.components.IptvIconButton
import com.iptv.player.ui.components.IptvTopBar
import com.iptv.player.ui.components.PrimaryButton
import com.iptv.player.ui.components.iptvPageGradient

/**
 * 收音机页：只展示「收音机」类型节目源里的电台，点一下进纯音频播放页。
 * 视觉沿用频道页的玻璃卡片 + 深色渐变底。
 */
@Composable
fun RadioScreen(
    onPlayRadio: (Long) -> Unit,
    onAddSource: () -> Unit,
    viewModel: RadioViewModel = viewModel(factory = AppViewModels.radio)
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()

    Box(
        modifier = Modifier
            .fillMaxSize()
            .iptvPageGradient()
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.statusBars)
        ) {
            IptvTopBar(
                title = stringResource(R.string.radio_title),
                subtitle = stringResource(R.string.radio_count, state.channels.size),
                actions = {
                    IptvIconButton(
                        icon = Icons.Filled.Add,
                        contentDescription = stringResource(R.string.config_add_radio),
                        onClick = onAddSource
                    )
                }
            )

            when {
                state.loading -> Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                    contentAlignment = Alignment.Center
                ) {
                    CircularProgressIndicator(
                        color = MaterialTheme.colorScheme.primary,
                        strokeWidth = 2.dp,
                        modifier = Modifier.size(28.dp)
                    )
                }

                state.channels.isEmpty() -> RadioEmptyState(
                    onAddSource = onAddSource,
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                )

                else -> LazyVerticalGrid(
                    columns = GridCells.Fixed(2),
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                    contentPadding = PaddingValues(
                        start = IptvSpacing.screenHorizontal,
                        end = IptvSpacing.screenHorizontal,
                        top = 8.dp,
                        bottom = IptvSpacing.contentBottomInset
                    ),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    items(state.channels, key = { it.id }) { channel ->
                        RadioStationCard(
                            channel = channel,
                            onClick = { onPlayRadio(channel.id) }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun RadioStationCard(
    channel: Channel,
    onClick: () -> Unit
) {
    IptvCard(
        modifier = Modifier.fillMaxWidth(),
        onClick = onClick,
        shape = RoundedCornerShape(16.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 14.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            StationLogo(
                name = channel.name,
                logoUrl = channel.logoUrl,
                size = 56.dp
            )
            Spacer(modifier = Modifier.height(10.dp))
            AutoFitText(
                text = channel.name,
                style = IptvText.body15.copy(fontWeight = FontWeight.Medium),
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(modifier = Modifier.height(3.dp))
            Text(
                text = channel.groupName ?: channel.sourceName,
                style = IptvText.caption.copy(fontSize = 11.sp),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}

@Composable
private fun RadioEmptyState(
    onAddSource: () -> Unit,
    modifier: Modifier = Modifier
) {
    Box(modifier = modifier, contentAlignment = Alignment.Center) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 40.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Box(
                modifier = Modifier
                    .size(72.dp)
                    .clip(CircleShape)
                    .background(Color.White.copy(alpha = 0.06f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Filled.Radio,
                    contentDescription = null,
                    tint = Color(0xFF9BB3FF),
                    modifier = Modifier.size(30.dp)
                )
            }
            Spacer(modifier = Modifier.height(18.dp))
            Text(
                text = stringResource(R.string.radio_empty_title),
                style = IptvText.body15,
                color = MaterialTheme.colorScheme.onSurface
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = stringResource(R.string.radio_empty_desc),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )
            Spacer(modifier = Modifier.height(22.dp))
            PrimaryButton(
                text = stringResource(R.string.config_add_radio),
                onClick = onAddSource,
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}

/**
 * 电台台标：有 logo 用 logo，没有（或加载失败）就落回首字圆形底。
 */
@Composable
internal fun StationLogo(
    name: String,
    logoUrl: String?,
    size: androidx.compose.ui.unit.Dp,
    modifier: Modifier = Modifier
) {
    val shape = CircleShape
    Box(
        modifier = modifier
            .size(size)
            .clip(shape)
            .background(
                Brush.verticalGradient(
                    listOf(Color(0xFF2A3140), Color(0xFF171A21))
                )
            ),
        contentAlignment = Alignment.Center
    ) {
        if (!logoUrl.isNullOrBlank()) {
            AsyncImage(
                model = logoUrl,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxSize()
                    .clip(shape)
            )
        } else {
            Text(
                text = name.trim().take(1).ifBlank { "FM" },
                style = IptvText.body15.copy(
                    fontSize = (size.value / 2.6f).sp,
                    fontWeight = FontWeight.SemiBold
                ),
                color = Color(0xFFC9D6F5)
            )
        }
    }
}
