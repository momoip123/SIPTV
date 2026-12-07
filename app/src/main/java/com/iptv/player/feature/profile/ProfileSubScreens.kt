package com.iptv.player.feature.profile

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.outlined.History
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.sp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.iptv.player.R
import com.iptv.player.core.designsystem.theme.IptvSpacing
import com.iptv.player.core.designsystem.theme.IptvRadius
import com.iptv.player.core.designsystem.theme.IptvText
import com.iptv.player.core.designsystem.theme.TextPrimary
import com.iptv.player.core.designsystem.theme.TextTertiary
import com.iptv.player.di.AppViewModels
import com.iptv.player.domain.model.EpgProgram
import com.iptv.player.domain.model.FavoriteItem
import com.iptv.player.domain.model.PlaybackRecord
import com.iptv.player.feature.channel.ChannelLogo
import com.iptv.player.ui.components.EmptyState
import com.iptv.player.ui.components.AutoFitText
import com.iptv.player.ui.components.IptvCard
import com.iptv.player.ui.components.IptvTopBar
import com.iptv.player.ui.components.iptvPageGradient
import com.iptv.player.ui.components.TimeFormat
import androidx.compose.ui.platform.LocalContext

@Composable
fun FavoritesScreen(
    onBack: (() -> Unit)? = null,
    onPlayChannel: (channelId: Long, sourceId: Long?) -> Unit,
    viewModel: ProfileViewModel = viewModel(factory = AppViewModels.profile)
) {
    val favorites by viewModel.favorites.collectAsStateWithLifecycle()
    val favoriteNow by viewModel.favoriteNow.collectAsStateWithLifecycle()
    val localLogos by viewModel.localLogoMap.collectAsStateWithLifecycle()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .iptvPageGradient()
    ) {
        IptvTopBar(
            title = stringResource(R.string.profile_favorites),
            subtitle = stringResource(R.string.unit_channel_count, favorites.size),
            onBack = onBack
        )

        if (favorites.isEmpty()) {
            EmptyState(
                icon = Icons.Filled.Favorite,
                title = stringResource(R.string.profile_favorites_empty),
                description = stringResource(R.string.profile_favorites_empty_desc),
                modifier = Modifier.weight(1f)
            )
        } else {
            LazyColumn(
                contentPadding = androidx.compose.foundation.layout.PaddingValues(
                    start = IptvSpacing.screenHorizontal,
                    end = IptvSpacing.screenHorizontal,
                    top = IptvSpacing.md,
                    bottom = IptvSpacing.contentBottomInset
                ),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                items(favorites, key = { it.channelId }) { item ->
                    FavoriteRow(
                        item = item,
                        now = item.channel?.let { favoriteNow[it.id] },
                        localLogoUrl = item.channel
                            ?.let { channel -> localLogos[channel.name.trim().lowercase()] },
                        onClick = {
                            item.channel?.let { channel -> onPlayChannel(channel.id, channel.sourceId) }
                        },
                        onRemove = { viewModel.toggleFavorite(item.channelId) }
                    )
                }
            }
        }
    }
}

/**
 * 收藏频道卡片：尺寸、台标位、字号与节目单行都和频道首页的 ChannelRow 保持一致
 * （52dp 高、40dp 台标、15sp 粗体频道名 + 12sp 时刻与「正在播出」）。
 */
@Composable
private fun FavoriteRow(
    item: FavoriteItem,
    now: EpgProgram?,
    localLogoUrl: String?,
    onClick: () -> Unit,
    onRemove: () -> Unit
) {
    val channel = item.channel ?: return
    val context = LocalContext.current
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(52.dp)
            .clip(RoundedCornerShape(IptvRadius.card))
            .background(Color.White.copy(alpha = 0.045f))
            .border(
                1.dp,
                Color.White.copy(alpha = 0.10f),
                RoundedCornerShape(IptvRadius.card)
            )
            .clickable(onClick = onClick)
    ) {
        Row(
            modifier = Modifier.fillMaxSize().padding(horizontal = 14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            val logo = localLogoUrl ?: channel.logoUrl
            // 台标位固定占宽，没有台标也留空，保证所有频道名从同一列开始
            Box(modifier = Modifier.size(40.dp)) {
                if (!logo.isNullOrBlank()) {
                    ChannelLogo(logoUrl = logo, name = channel.name, size = 40.dp)
                }
            }
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                AutoFitText(
                    text = channel.name,
                    style = IptvText.cardTitle.copy(fontSize = 15.sp, fontWeight = FontWeight.Bold),
                    color = Color.White,
                    maxLines = 1
                )
                if (now != null) {
                    Spacer(modifier = Modifier.height(2.dp))
                    AutoFitText(
                        text = TimeFormat.time(context, now.startTime) + "–" +
                            TimeFormat.time(context, now.endTime) + "  " + now.title,
                        style = IptvText.caption.copy(fontSize = 12.sp),
                        color = Color(0xFFB6C2D2),
                        maxLines = 1
                    )
                }
            }
            Spacer(modifier = Modifier.width(8.dp))
            Box(
                modifier = Modifier
                    .size(30.dp)
                    .clip(CircleShape)
                    .clickable(onClick = onRemove),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Filled.Favorite,
                    contentDescription = stringResource(R.string.channel_favorite_remove),
                    tint = Color(0xFF9BB3FF),
                    modifier = Modifier.size(16.dp)
                )
            }
        }
    }
}

@Composable
fun HistoryScreen(
    onBack: () -> Unit,
    onPlayChannel: (channelId: Long, sourceId: Long?) -> Unit,
    viewModel: ProfileViewModel = viewModel(factory = AppViewModels.profile)
) {
    val history by viewModel.history.collectAsStateWithLifecycle()
    val context = LocalContext.current

    Column(
        modifier = Modifier
            .fillMaxSize()
            .iptvPageGradient()
    ) {
        IptvTopBar(
            title = stringResource(R.string.profile_history),
            subtitle = stringResource(R.string.unit_channel_count, history.size),
            onBack = onBack,
            actions = {
                if (history.isNotEmpty()) {
                    com.iptv.player.ui.components.IptvIconButton(
                        icon = Icons.Filled.DeleteSweep,
                        contentDescription = stringResource(R.string.profile_clear_history),
                        onClick = viewModel::clearHistory
                    )
                }
            }
        )

        if (history.isEmpty()) {
            EmptyState(
                icon = Icons.Outlined.History,
                title = stringResource(R.string.profile_history_empty),
                description = stringResource(R.string.channel_empty_desc),
                modifier = Modifier.weight(1f)
            )
        } else {
            LazyColumn(
                contentPadding = androidx.compose.foundation.layout.PaddingValues(
                    start = IptvSpacing.screenHorizontal,
                    end = IptvSpacing.screenHorizontal,
                    top = IptvSpacing.md,
                    bottom = IptvSpacing.contentBottomInset
                ),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                items(history, key = { it.id }) { record ->
                    HistoryRow(
                        record = record,
                        lastWatchedLabel = TimeFormat.dateTime(context, record.lastWatchedAt),
                        onClick = { onPlayChannel(record.channelId, record.sourceId) }
                    )
                }
            }
        }
    }
}

@Composable
private fun HistoryRow(record: PlaybackRecord, lastWatchedLabel: String, onClick: () -> Unit) {
    IptvCard(modifier = Modifier.height(68.dp), onClick = onClick) {
        Row(
            modifier = Modifier.fillMaxHeight().padding(horizontal = 16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            ChannelLogo(
                logoUrl = record.channelLogo,
                name = record.channelName,
                size = 48.dp
            )
            Spacer(modifier = Modifier.width(14.dp))
            Column(modifier = Modifier.weight(1f)) {
                AutoFitText(
                    text = record.channelName,
                    style = IptvText.cardTitle.copy(fontSize = 17.sp, fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1
                )
                Spacer(modifier = Modifier.height(4.dp))
                AutoFitText(
                    text = lastWatchedLabel,
                    style = IptvText.caption,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1
                )
            }
            Spacer(modifier = Modifier.width(10.dp))
            Box(
                modifier = Modifier
                    .size(38.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.12f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Filled.PlayArrow,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(20.dp)
                )
            }
        }
    }
}

@Composable
fun AboutScreen(onBack: () -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .iptvPageGradient()
    ) {
        IptvTopBar(
            title = stringResource(R.string.profile_about),
            onBack = onBack
        )
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = IptvSpacing.screenHorizontal)
        ) {
            IptvCard {
                Column(modifier = Modifier.padding(IptvSpacing.lg)) {
                    Text(
                        text = "IPTV Player",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Spacer(modifier = Modifier.height(IptvSpacing.sm))
                    Text(
                        text = stringResource(R.string.profile_about_desc),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.height(IptvSpacing.md))
                    Text(
                        text = "Android 原生 · Kotlin · Jetpack Compose",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "Media3 ExoPlayer · Room · DataStore · MVVM",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
            }

            Spacer(modifier = Modifier.height(IptvSpacing.lg))

            IptvCard {
                Column(modifier = Modifier.padding(IptvSpacing.lg)) {
                    Text(
                        text = "开源地址",
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Spacer(modifier = Modifier.height(IptvSpacing.xs))
                    Text(
                        text = "https://github.com/momoip123/SIPTV",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
            }

            Spacer(modifier = Modifier.height(IptvSpacing.lg))

            IptvCard {
                Column(modifier = Modifier.padding(IptvSpacing.lg)) {
                    Text(
                        text = "说明",
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Spacer(modifier = Modifier.height(IptvSpacing.xs))
                    Text(
                        text = "本应用为播放器空壳：不内嵌、不推荐、不分发任何直播源与节目单。用户导入的播放列表内容仅保存在本机数据库中，请确保你拥有相关内容的合法使用权。",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Spacer(modifier = Modifier.height(IptvSpacing.xxxl))
        }
    }
}
