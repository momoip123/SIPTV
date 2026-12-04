package com.iptv.player.feature.channel

import android.content.pm.PackageManager
import android.Manifest
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items as gridItems
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.lazy.staggeredgrid.LazyStaggeredGridState
import androidx.compose.foundation.lazy.staggeredgrid.LazyVerticalStaggeredGrid
import androidx.compose.foundation.lazy.staggeredgrid.StaggeredGridCells
import androidx.compose.foundation.lazy.staggeredgrid.items as staggeredItems
import androidx.compose.foundation.lazy.staggeredgrid.rememberLazyStaggeredGridState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.outlined.LocationOn
import androidx.compose.material.icons.filled.LiveTv
import androidx.compose.material.icons.outlined.LiveTv
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import coil.compose.AsyncImage
import com.iptv.player.R
import com.iptv.player.core.designsystem.theme.BrandBlueDeep
import com.iptv.player.core.designsystem.theme.BrandBlueStart
import com.iptv.player.core.designsystem.theme.IptvRadius
import com.iptv.player.core.designsystem.theme.IptvSpacing
import com.iptv.player.core.designsystem.theme.IptvText
import com.iptv.player.di.AppViewModels
import com.iptv.player.domain.model.Channel
import com.iptv.player.domain.model.ChannelLayout
import com.iptv.player.domain.model.ChannelTab
import com.iptv.player.domain.model.EpgProgram
import com.iptv.player.ui.components.EmptyState
import com.iptv.player.ui.components.AutoFitText
import com.iptv.player.ui.components.IptvPageBackground
import com.iptv.player.ui.components.glassBorderColor
import com.iptv.player.ui.components.glassSurfaceColor
import com.iptv.player.ui.components.TimeFormat
import kotlinx.coroutines.delay

/**
 * 频道首页：品牌区 + 分组浏览。白卡浮在淡紫渐变背景上。
 */
@Composable
fun ChannelScreen(
    onPlayChannel: (channelId: Long, sourceId: Long?) -> Unit,
    onAddSource: () -> Unit,
    scrollToTopSignal: Int = 0,
    viewModel: ChannelViewModel = viewModel(factory = AppViewModels.channel),
    headerViewModel: HeaderInfoViewModel = viewModel(factory = AppViewModels.headerInfo)
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val headerState by headerViewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val locationPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { result ->
        val granted = result[Manifest.permission.ACCESS_FINE_LOCATION] == true ||
            result[Manifest.permission.ACCESS_COARSE_LOCATION] == true
        headerViewModel.refreshLocation(granted)
    }
    var locationAsked by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        val granted = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.ACCESS_FINE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED || ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.ACCESS_COARSE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED
        if (granted) {
            headerViewModel.refreshLocation(true)
        } else if (!locationAsked) {
            locationAsked = true
            locationPermissionLauncher.launch(
                arrayOf(
                    Manifest.permission.ACCESS_FINE_LOCATION,
                    Manifest.permission.ACCESS_COARSE_LOCATION
                )
            )
        } else {
            headerViewModel.refreshLocation(false)
        }
    }
    val listState = rememberLazyListState()
    val posterState = rememberLazyGridState()
    val logoState = rememberLazyGridState()
    val liveState = rememberLazyStaggeredGridState()

    LaunchedEffect(scrollToTopSignal, state.layout) {
        if (scrollToTopSignal > 0) {
            when (state.layout) {
                ChannelLayout.LIST -> listState.animateScrollToItem(0)
                ChannelLayout.POSTER -> posterState.animateScrollToItem(0)
                ChannelLayout.LOGO_GRID -> logoState.animateScrollToItem(0)
                ChannelLayout.LIVE_WALL -> liveState.animateScrollToItem(0)
            }
        }
    }

    IptvPageBackground {
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        Column(
            modifier = Modifier
                .fillMaxHeight()
                .widthIn(max = 840.dp)
        ) {
            ChannelHero(info = headerState)

            if (!state.hasSources && !state.isLoading) {
                EmptyState(
                    icon = Icons.Outlined.LiveTv,
                    title = stringResource(R.string.channel_empty_title),
                    description = stringResource(R.string.channel_empty_desc),
                    actionLabel = stringResource(R.string.channel_empty_add),
                    onAction = onAddSource,
                    modifier = Modifier.weight(1f)
                )
                return@Column
            }

            if (state.tab == ChannelTab.ALL) {
                GroupRow(
                    groups = state.groups,
                    selected = state.selectedGroup,
                    onSelect = { viewModel.onGroupSelect(it) }
                )
            } else {
                Spacer(modifier = Modifier.height(8.dp))
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = when (state.tab) {
                        ChannelTab.ALL -> stringResource(R.string.channel_tab_all)
                        ChannelTab.FAVORITE -> stringResource(R.string.channel_tab_favorite)
                        ChannelTab.RECENT -> stringResource(R.string.channel_tab_recent)
                    },
                    style = IptvText.caption,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.weight(1f)
                )
                Text(
                    text = stringResource(R.string.unit_channel_count, state.visibleChannels.size),
                    style = IptvText.caption,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            when {
                state.isLoading -> ChannelSkeletonList(Modifier.weight(1f))
                state.visibleChannels.isEmpty() -> EmptyState(
                    icon = Icons.Outlined.LiveTv,
                    title = stringResource(R.string.channel_no_result),
                    description = stringResource(R.string.channel_no_result_desc),
                    modifier = Modifier.weight(1f)
                )
                else -> when (state.layout) {
                    ChannelLayout.LIST -> LazyColumn(
                        state = listState,
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f),
                        contentPadding = PaddingValues(
                            start = IptvSpacing.screenHorizontal,
                            end = IptvSpacing.screenHorizontal,
                            top = 8.dp,
                            bottom = IptvSpacing.contentBottomInset
                        ),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        items(state.visibleChannels, key = { it.id }) { channel ->
                            ChannelRow(
                                channel = channel,
                                now = state.epgNow[channel.id],
                                localLogoUrl = state.localLogos[channel.name.trim().lowercase()],
                                onClick = { onPlayChannel(channel.id, channel.sourceId) },
                                onToggleFavorite = { viewModel.toggleFavorite(channel.id) }
                            )
                        }
                    }

                    ChannelLayout.POSTER -> ChannelPosterGrid(
                        channels = state.visibleChannels,
                        localLogos = state.localLogos,
                        gridState = posterState,
                        onPlay = { onPlayChannel(it.id, it.sourceId) },
                        onToggleFavorite = { viewModel.toggleFavorite(it.id) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f)
                    )

                    ChannelLayout.LOGO_GRID -> ChannelLogoGrid(
                        channels = state.visibleChannels,
                        localLogos = state.localLogos,
                        gridState = logoState,
                        onPlay = { onPlayChannel(it.id, it.sourceId) },
                        onToggleFavorite = { viewModel.toggleFavorite(it.id) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f)
                    )

                    ChannelLayout.LIVE_WALL -> ChannelLiveWall(
                        channels = state.visibleChannels,
                        epgNow = state.epgNow,
                        localLogos = state.localLogos,
                        gridState = liveState,
                        onPlay = { onPlayChannel(it.id, it.sourceId) },
                        onToggleFavorite = { viewModel.toggleFavorite(it.id) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f)
                    )
                }
            }
        }
        }
    }
}

/** 顶部品牌区：保留 App Logo 与 SIPTV，右侧显示定位、年月日时间（含时区）和天气。 */
@Composable
private fun ChannelHero(info: HeaderInfoUiState) {
    val locationText = when {
        info.location != null && info.usingIp -> "IP · ${info.location}"
        info.location != null -> info.location
        info.locating -> stringResource(R.string.home_location_locating)
        info.hasFix -> stringResource(R.string.home_location_current)
        else -> stringResource(R.string.home_location_failed)
    }
    val weather = info.weather
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .windowInsetsPadding(WindowInsets.statusBars)
            .padding(start = 20.dp, end = 16.dp, top = 14.dp, bottom = 14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(46.dp)
                .clip(RoundedCornerShape(14.dp))
                .background(MaterialTheme.colorScheme.primary),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Filled.LiveTv,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onPrimary,
                modifier = Modifier.size(24.dp)
            )
        }
        Spacer(modifier = Modifier.width(13.dp))
        Text(
            text = "SIPTV",
            modifier = Modifier.weight(1f),
            style = IptvText.badge.copy(
                fontSize = 17.sp,
                letterSpacing = 1.2.sp,
                fontWeight = FontWeight.Bold
            ),
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1
        )
        Column(
            modifier = Modifier.widthIn(max = 170.dp),
            horizontalAlignment = Alignment.End
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = Icons.Outlined.LocationOn,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(13.dp)
                )
                Spacer(modifier = Modifier.width(2.dp))
                Text(
                    text = locationText,
                    style = IptvText.caption,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.widthIn(max = 150.dp)
                )
            }
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = info.timeText,
                style = IptvText.caption.copy(fontSize = 11.sp),
                color = MaterialTheme.colorScheme.onSurface,
                fontWeight = FontWeight.Medium,
                maxLines = 1
            )
            Spacer(modifier = Modifier.height(4.dp))
            if (!info.weatherApiConfigured) {
                Text(
                    text = stringResource(R.string.home_weather_api_unconfigured),
                    style = IptvText.caption,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1
                )
            } else if (weather != null) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = buildString {
                            append(weatherSymbol(weather.code))
                            append(' ').append(weatherDescription(weather.code))
                            if (weather.temperature != null) {
                                append(' ').append(weather.temperature).append('°')
                            }
                        },
                        style = IptvText.caption,
                        color = MaterialTheme.colorScheme.onSurface,
                        fontWeight = FontWeight.Medium,
                        maxLines = 1
                    )
                    if (weather.low != null && weather.high != null) {
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "${stringResource(R.string.home_weather_today)} " +
                                "${weather.low}°~${weather.high}°",
                            style = IptvText.caption,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1
                        )
                    }
                }
            } else {
                Text(
                    text = stringResource(
                        if (info.locating) R.string.home_weather_loading
                        else R.string.home_weather_unavailable
                    ),
                    style = IptvText.caption,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1
                )
            }
        }
    }
}

private fun weatherSymbol(code: Int): String = when (code) {
    0 -> "☀"
    in 1..2 -> "⛅"
    3 -> "☁"
    45, 48 -> "🌫"
    in 51..57 -> "🌦"
    in 61..67 -> "🌧"
    in 71..77 -> "❄"
    in 80..82 -> "🌧"
    in 85..86 -> "❄"
    in 95..99 -> "⛈"
    else -> "☁"
}

/** 分组标签：横向滚动，选中为主色浅底 + 主色文字。 */
@Composable
private fun GroupRow(
    groups: List<String>,
    selected: String?,
    onSelect: (String?) -> Unit
) {
    val rowState = rememberLazyListState()
    val allLabel = stringResource(R.string.channel_group_all)
    val tabs = remember(groups, allLabel) {
        buildList<String>(groups.size + 1) {
            add(allLabel)
            addAll(groups)
        }
    }
    LaunchedEffect(selected, tabs) {
        val index = if (selected == null) 0 else tabs.indexOf(selected).takeIf { it >= 0 } ?: 0
        rowState.animateScrollToItem(index)
    }
    LazyRow(
        state = rowState,
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 10.dp, bottom = 2.dp),
        contentPadding = PaddingValues(horizontal = IptvSpacing.screenHorizontal),
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        itemsIndexed(
            items = tabs,
            key = { index, label -> if (index == 0) "__all__" else label }
        ) { index, label ->
            val isAll = index == 0
            GroupChip(
                text = label,
                selected = if (isAll) selected == null else selected == label,
                onClick = { onSelect(if (isAll) null else label) }
            )
        }
    }
}

@Composable
private fun GroupChip(text: String, selected: Boolean, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .height(34.dp)
            .clip(RoundedCornerShape(IptvRadius.chip))
            .background(if (selected) Color.White.copy(alpha = 0.14f) else Color.White.copy(alpha = 0.06f))
            .border(
                width = 1.dp,
                color = if (selected) Color.White.copy(alpha = 0.24f)
                else glassBorderColor(),
                shape = RoundedCornerShape(IptvRadius.chip)
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = text,
            style = IptvText.chip,
            color = if (selected) Color.White
            else MaterialTheme.colorScheme.onSurfaceVariant,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
            maxLines = 1
        )
    }
}

/** 频道卡片：白卡 + 大圆角 + 淡紫投影，左侧圆角台标、右侧浅紫圆形收藏键。 */
@Composable
private fun ChannelRow(
    channel: Channel,
    now: EpgProgram?,
    localLogoUrl: String?,
    onClick: () -> Unit,
    onToggleFavorite: () -> Unit
) {
    val context = androidx.compose.ui.platform.LocalContext.current
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(52.dp)
            .clip(RoundedCornerShape(IptvRadius.card))
            // 透明玻璃底板：只加极低透明度的白膜和细边，背景渐变仍然透出来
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
            // 台标位固定占宽：有台标时显示图片，没有台标时留空，保证所有频道名称从同一列开始
            Box(modifier = Modifier.size(40.dp)) {
                if (!logo.isNullOrBlank()) {
                    ChannelLogo(
                        logoUrl = logo,
                        name = channel.name,
                        size = 40.dp
                    )
                }
            }
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                AutoFitText(
                    text = channel.name,
                    style = IptvText.cardTitle.copy(
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold
                    ),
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
                    .clickable(onClick = onToggleFavorite),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = if (channel.isFavorite) Icons.Filled.Favorite
                    else Icons.Filled.FavoriteBorder,
                    contentDescription = stringResource(
                        if (channel.isFavorite) R.string.channel_favorite_remove
                        else R.string.channel_favorite_add
                    ),
                    tint = if (channel.isFavorite) Color(0xFF9BB3FF)
                    else Color.White.copy(alpha = 0.55f),
                    modifier = Modifier.size(16.dp)
                )
            }
        }
    }
}

/** 双列大图视图：16:9 画面卡片 + 频道名，突出“频道墙”的浏览方式。 */
@Composable
private fun ChannelPosterGrid(
    channels: List<Channel>,
    localLogos: Map<String, String>,
    gridState: LazyGridState,
    onPlay: (Channel) -> Unit,
    onToggleFavorite: (Channel) -> Unit,
    modifier: Modifier = Modifier
) {
    LazyVerticalGrid(
        columns = GridCells.Fixed(2),
        state = gridState,
        modifier = modifier,
        contentPadding = PaddingValues(
            start = IptvSpacing.screenHorizontal,
            end = IptvSpacing.screenHorizontal,
            top = 8.dp,
            bottom = IptvSpacing.contentBottomInset
        ),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        gridItems(channels, key = { it.id }) { channel ->
            ChannelPosterCard(
                channel = channel,
                localLogoUrl = localLogos[channel.name.trim().lowercase()],
                onClick = { onPlay(channel) },
                onToggleFavorite = { onToggleFavorite(channel) }
            )
        }
    }
}

@Composable
private fun ChannelPosterCard(
    channel: Channel,
    localLogoUrl: String?,
    onClick: () -> Unit,
    onToggleFavorite: () -> Unit
) {
    val shape = RoundedCornerShape(14.dp)
    val logo = localLogoUrl ?: channel.logoUrl
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(Color.Black.copy(alpha = 0.55f))
            .border(1.dp, Color.White.copy(alpha = 0.10f), shape)
            .clickable(onClick = onClick)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(16f / 9f)
                .background(
                    Brush.verticalGradient(
                        listOf(Color(0xFF242831), Color(0xFF111318))
                    )
                ),
            contentAlignment = Alignment.Center
        ) {
            if (!logo.isNullOrBlank()) {
                Box(modifier = Modifier.size(58.dp)) {
                    ChannelLogo(logoUrl = logo, name = channel.name, size = 58.dp)
                }
            } else {
                Text(
                    text = channel.name.trim().take(1).ifEmpty { "?" },
                    color = Color.White.copy(alpha = 0.28f),
                    fontSize = 34.sp,
                    fontWeight = FontWeight.Black
                )
            }

            Row(
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(8.dp)
                    .clip(RoundedCornerShape(6.dp))
                    .background(Color.Black.copy(alpha = 0.48f))
                    .padding(horizontal = 6.dp, vertical = 3.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(5.dp)
                        .clip(CircleShape)
                        .background(Color(0xFFFF5B6A))
                )
                Spacer(modifier = Modifier.width(4.dp))
                Text(
                    text = stringResource(R.string.channel_live_status),
                    color = Color.White,
                    fontSize = 9.sp,
                    fontWeight = FontWeight.SemiBold
                )
            }

            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(6.dp)
                    .size(28.dp)
                    .clip(CircleShape)
                    .background(Color.Black.copy(alpha = 0.40f))
                    .clickable(onClick = onToggleFavorite),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = if (channel.isFavorite) Icons.Filled.Favorite
                    else Icons.Filled.FavoriteBorder,
                    contentDescription = stringResource(
                        if (channel.isFavorite) R.string.channel_favorite_remove
                        else R.string.channel_favorite_add
                    ),
                    tint = if (channel.isFavorite) Color(0xFFFF8B98)
                    else Color.White.copy(alpha = 0.78f),
                    modifier = Modifier.size(15.dp)
                )
            }
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(38.dp)
                .padding(start = 10.dp, end = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            AutoFitText(
                text = channel.name,
                style = IptvText.cardTitle.copy(fontSize = 14.sp, fontWeight = FontWeight.Bold),
                color = Color.White,
                maxLines = 1,
                modifier = Modifier.weight(1f)
            )
            if (!logo.isNullOrBlank()) {
                Spacer(modifier = Modifier.width(6.dp))
                Box(modifier = Modifier.size(22.dp)) {
                    ChannelLogo(logoUrl = logo, name = channel.name, size = 22.dp)
                }
            }
        }
    }
}

/** 四列台标宫格：浅色磁贴 + 居中台标 + 底部频道名。 */
@Composable
private fun ChannelLogoGrid(
    channels: List<Channel>,
    localLogos: Map<String, String>,
    gridState: LazyGridState,
    onPlay: (Channel) -> Unit,
    onToggleFavorite: (Channel) -> Unit,
    modifier: Modifier = Modifier
) {
    LazyVerticalGrid(
        columns = GridCells.Fixed(4),
        state = gridState,
        modifier = modifier,
        contentPadding = PaddingValues(
            start = 16.dp,
            end = 16.dp,
            top = 8.dp,
            bottom = IptvSpacing.contentBottomInset
        ),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        gridItems(channels, key = { it.id }) { channel ->
            ChannelLogoTile(
                channel = channel,
                localLogoUrl = localLogos[channel.name.trim().lowercase()],
                onClick = { onPlay(channel) },
                onToggleFavorite = { onToggleFavorite(channel) }
            )
        }
    }
}

@Composable
private fun ChannelLogoTile(
    channel: Channel,
    localLogoUrl: String?,
    onClick: () -> Unit,
    onToggleFavorite: () -> Unit
) {
    val shape = RoundedCornerShape(16.dp)
    val logo = localLogoUrl ?: channel.logoUrl
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .aspectRatio(0.80f)
            .clip(shape)
            .background(Color(0xFFF2F2F3))
            .clickable(onClick = onClick)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .padding(horizontal = 8.dp, vertical = 10.dp),
            contentAlignment = Alignment.Center
        ) {
            if (!logo.isNullOrBlank()) {
                Box(modifier = Modifier.size(46.dp)) {
                    ChannelLogo(logoUrl = logo, name = channel.name, size = 46.dp)
                }
            } else {
                Text(
                    text = channel.name.trim().take(1).ifEmpty { "?" },
                    color = Color(0xFF25262B),
                    fontSize = 24.sp,
                    fontWeight = FontWeight.Black
                )
            }

            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .size(26.dp)
                    .clip(CircleShape)
                    .clickable(onClick = onToggleFavorite),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = if (channel.isFavorite) Icons.Filled.Favorite
                    else Icons.Filled.FavoriteBorder,
                    contentDescription = stringResource(
                        if (channel.isFavorite) R.string.channel_favorite_remove
                        else R.string.channel_favorite_add
                    ),
                    tint = if (channel.isFavorite) Color(0xFFE04B5D)
                    else Color(0xFF8A8B91).copy(alpha = 0.55f),
                    modifier = Modifier.size(14.dp)
                )
            }
        }
        Text(
            text = channel.name,
            color = Color(0xFF1A1B1F),
            fontSize = 11.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Start,
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 10.dp, end = 8.dp, bottom = 10.dp)
        )
    }
}

/** 双列瀑布卡片：可见频道从直播流抓帧，每 30 秒刷新一次。 */
@Composable
private fun ChannelLiveWall(
    channels: List<Channel>,
    epgNow: Map<Long, EpgProgram?>,
    localLogos: Map<String, String>,
    gridState: LazyStaggeredGridState,
    onPlay: (Channel) -> Unit,
    onToggleFavorite: (Channel) -> Unit,
    modifier: Modifier = Modifier
) {
    val thumbnailStore = remember { LiveThumbnailStore() }
    DisposableEffect(thumbnailStore) {
        onDispose { thumbnailStore.close() }
    }
    val frames by thumbnailStore.frames.collectAsStateWithLifecycle()
    val channelsById = remember(channels) { channels.associateBy { it.id } }
    val visibleIds by remember(gridState) {
        derivedStateOf {
            gridState.layoutInfo.visibleItemsInfo.mapNotNull { it.key as? Long }
        }
    }

    LaunchedEffect(channelsById, visibleIds) {
        if (visibleIds.isEmpty()) return@LaunchedEffect
        while (true) {
            val visibleChannels = visibleIds.mapNotNull(channelsById::get)
            if (visibleChannels.isNotEmpty()) {
                thumbnailStore.request(visibleChannels)
            }
            delay(LiveThumbnailStore.REFRESH_INTERVAL_MS)
        }
    }

    LazyVerticalStaggeredGrid(
        columns = StaggeredGridCells.Fixed(2),
        state = gridState,
        modifier = modifier,
        contentPadding = PaddingValues(
            start = IptvSpacing.screenHorizontal,
            end = IptvSpacing.screenHorizontal,
            top = 8.dp,
            bottom = IptvSpacing.contentBottomInset
        ),
        verticalItemSpacing = 10.dp,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        staggeredItems(channels, key = { it.id }) { channel ->
            ChannelLiveCard(
                channel = channel,
                frame = frames[channel.id],
                now = epgNow[channel.id],
                localLogoUrl = localLogos[channel.name.trim().lowercase()],
                onClick = { onPlay(channel) },
                onToggleFavorite = { onToggleFavorite(channel) }
            )
        }
    }
}

@Composable
private fun ChannelLiveCard(
    channel: Channel,
    frame: ImageBitmap?,
    now: EpgProgram?,
    localLogoUrl: String?,
    onClick: () -> Unit,
    onToggleFavorite: () -> Unit
) {
    val shape = RoundedCornerShape(14.dp)
    val logo = localLogoUrl ?: channel.logoUrl
    // 画面比例跟随抓到的帧（4:3 / 16:9 等），瀑布流因此有自然的高低差
    val imageRatio = frame
        ?.let { it.width.toFloat() / it.height }
        ?.coerceIn(0.72f, 2.0f)
        ?: (16f / 9f)

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(Color.Black.copy(alpha = 0.55f))
            .border(1.dp, Color.White.copy(alpha = 0.10f), shape)
            .clickable(onClick = onClick)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(imageRatio)
                .background(
                    Brush.verticalGradient(
                        listOf(Color(0xFF242831), Color(0xFF111318))
                    )
                ),
            contentAlignment = Alignment.Center
        ) {
            if (frame != null) {
                Image(
                    bitmap = frame,
                    contentDescription = channel.name,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            } else if (!logo.isNullOrBlank()) {
                Box(modifier = Modifier.size(58.dp)) {
                    ChannelLogo(logoUrl = logo, name = channel.name, size = 58.dp)
                }
            } else {
                Text(
                    text = channel.name.trim().take(1).ifEmpty { "?" },
                    color = Color.White.copy(alpha = 0.28f),
                    fontSize = 34.sp,
                    fontWeight = FontWeight.Black
                )
            }

            Row(
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(8.dp)
                    .clip(RoundedCornerShape(6.dp))
                    .background(Color.Black.copy(alpha = 0.48f))
                    .padding(horizontal = 6.dp, vertical = 3.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(5.dp)
                        .clip(CircleShape)
                        .background(Color(0xFFFF5B6A))
                )
                Spacer(modifier = Modifier.width(4.dp))
                Text(
                    text = stringResource(R.string.channel_live_status),
                    color = Color.White,
                    fontSize = 9.sp,
                    fontWeight = FontWeight.SemiBold
                )
            }

            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(6.dp)
                    .size(28.dp)
                    .clip(CircleShape)
                    .background(Color.Black.copy(alpha = 0.40f))
                    .clickable(onClick = onToggleFavorite),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = if (channel.isFavorite) Icons.Filled.Favorite
                    else Icons.Filled.FavoriteBorder,
                    contentDescription = stringResource(
                        if (channel.isFavorite) R.string.channel_favorite_remove
                        else R.string.channel_favorite_add
                    ),
                    tint = if (channel.isFavorite) Color(0xFFFF8B98)
                    else Color.White.copy(alpha = 0.78f),
                    modifier = Modifier.size(15.dp)
                )
            }
        }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 9.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                AutoFitText(
                    text = channel.name,
                    style = IptvText.cardTitle.copy(
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold
                    ),
                    color = Color.White,
                    maxLines = 1,
                    modifier = Modifier.weight(1f)
                )
                if (!logo.isNullOrBlank()) {
                    Spacer(modifier = Modifier.width(6.dp))
                    Box(modifier = Modifier.size(21.dp)) {
                        ChannelLogo(logoUrl = logo, name = channel.name, size = 21.dp)
                    }
                }
            }
            if (now != null) {
                Spacer(modifier = Modifier.height(3.dp))
                Text(
                    text = now.title,
                    color = Color(0xFFB6C2D2),
                    fontSize = 11.sp,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

/** 首屏骨架屏：只是占位，不阻塞数据加载。 */
@Composable
private fun ChannelSkeletonList(modifier: Modifier = Modifier) {
    val transition = rememberInfiniteTransition(label = "channelSkeleton")
    val alpha by transition.animateFloat(
        initialValue = 0.35f,
        targetValue = 0.75f,
        animationSpec = infiniteRepeatable(
            animation = tween(900),
            repeatMode = RepeatMode.Reverse
        ),
        label = "skeletonAlpha"
    )
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = IptvSpacing.screenHorizontal, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        repeat(6) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
                    .alpha(alpha)
                    .clip(RoundedCornerShape(IptvRadius.card))
                    .background(MaterialTheme.colorScheme.surfaceVariant)
            )
        }
    }
}

@Composable
fun ChannelLogo(
    logoUrl: String?,
    name: String,
    size: androidx.compose.ui.unit.Dp = 46.dp
) {
    var failed by remember(logoUrl) { mutableStateOf(false) }
    if (!logoUrl.isNullOrBlank() && !failed) {
        Box(
            modifier = Modifier.size(size),
            contentAlignment = Alignment.Center
        ) {
            AsyncImage(
                model = logoUrl,
                contentDescription = name,
                contentScale = ContentScale.Fit,
                alignment = Alignment.Center,
                filterQuality = FilterQuality.High,
                onError = { failed = true },
                modifier = Modifier
                    .fillMaxSize()
                    .padding(1.dp)
            )
        }
    }
}
