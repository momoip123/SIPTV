package com.iptv.player.feature.channel

import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.LiveTv
import androidx.compose.material.icons.outlined.LiveTv
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import coil.compose.AsyncImage
import com.iptv.player.R
import com.iptv.player.core.designsystem.theme.BrandBlueDeep
import com.iptv.player.core.designsystem.theme.BrandBlueStart
import com.iptv.player.core.designsystem.theme.FavoriteRed
import com.iptv.player.core.designsystem.theme.IptvRadius
import com.iptv.player.core.designsystem.theme.IptvSpacing
import com.iptv.player.core.designsystem.theme.IptvText
import com.iptv.player.di.AppViewModels
import com.iptv.player.domain.model.Channel
import com.iptv.player.domain.model.ChannelTab
import com.iptv.player.domain.model.EpgProgram
import com.iptv.player.ui.components.EmptyState
import com.iptv.player.ui.components.IptvCard
import com.iptv.player.ui.components.IptvIconButton
import com.iptv.player.ui.components.IptvPageBackground
import com.iptv.player.ui.components.glassBorderColor
import com.iptv.player.ui.components.glassSurfaceColor
import com.iptv.player.ui.components.SearchInput
import com.iptv.player.ui.components.TimeFormat
import java.util.Locale

/**
 * 频道首页：品牌区 + 常驻搜索 + 频道 / 分组浏览。
 * 视觉上采用中性浅灰底、白卡、细边框，不用大面积蓝色渐变。
 */
@Composable
fun ChannelScreen(
    onPlayChannel: (channelId: Long, sourceId: Long?) -> Unit,
    onAddSource: () -> Unit,
    scrollToTopSignal: Int = 0,
    viewModel: ChannelViewModel = viewModel(factory = AppViewModels.channel)
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val listState = rememberLazyListState()

    LaunchedEffect(scrollToTopSignal) {
        if (scrollToTopSignal > 0) listState.animateScrollToItem(0)
    }

    val lastPlayedId = state.recent.firstOrNull()?.channelId

    IptvPageBackground {
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        Column(
            modifier = Modifier
                .fillMaxHeight()
                .widthIn(max = 840.dp)
        ) {
            ChannelHero(
                sourceName = state.selectedSource?.name,
                channelCount = state.channels.size,
                onAddSource = onAddSource
            )

            if (state.sources.size > 1) {
                SourceRow(
                    sources = state.sources,
                    selectedId = state.selectedSource?.id,
                    onSelect = { sourceId -> viewModel.onSourceSelect(sourceId) }
                )
            }

            SearchInput(
                value = state.query,
                onValueChange = viewModel::onQueryChange,
                placeholder = stringResource(R.string.channel_search_hint),
                onClear = { viewModel.onQueryChange("") },
                modifier = Modifier.padding(
                    start = IptvSpacing.screenHorizontal,
                    end = IptvSpacing.screenHorizontal,
                    bottom = 12.dp
                )
            )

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

            ChannelTabRow(
                selected = state.tab,
                onSelect = viewModel::onTabChange,
                modifier = Modifier.padding(horizontal = IptvSpacing.screenHorizontal)
            )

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
                else -> LazyColumn(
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
                    verticalArrangement = Arrangement.spacedBy(9.dp)
                ) {
                    items(state.visibleChannels, key = { it.id }) { channel ->
                        ChannelRow(
                            channel = channel,
                            now = state.epgNow[channel.id],
                            localLogoUrl = state.localLogos[channel.name.trim().lowercase()],
                            isLastPlayed = channel.id == lastPlayedId,
                            onClick = { onPlayChannel(channel.id, channel.sourceId) },
                            onToggleFavorite = { viewModel.toggleFavorite(channel.id) }
                        )
                    }
                }
            }
        }
        }
    }
}

/** 顶部品牌区：独立识别块 + 页面标题 + 当前源摘要，一眼看出这是播放器而不是普通列表。 */
@Composable
private fun ChannelHero(
    sourceName: String?,
    channelCount: Int,
    onAddSource: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .windowInsetsPadding(WindowInsets.statusBars)
            .padding(start = 20.dp, end = 16.dp, top = 14.dp, bottom = 16.dp),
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
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = "SIPTV",
                style = IptvText.badge.copy(
                    fontSize = 11.sp,
                    letterSpacing = 1.6.sp,
                    fontWeight = FontWeight.SemiBold
                ),
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = stringResource(R.string.channel_title),
                style = IptvText.pageTitle,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1
            )
            Spacer(modifier = Modifier.height(3.dp))
            Text(
                text = buildString {
                    if (!sourceName.isNullOrBlank()) append(sourceName).append(" · ")
                    append(stringResource(R.string.unit_channel_count, channelCount))
                },
                style = IptvText.caption,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        IptvIconButton(
            icon = Icons.Filled.Add,
            contentDescription = stringResource(R.string.channel_empty_add),
            onClick = onAddSource
        )
    }
}

/** 多直播源切换：横向小标签，避免把源选择藏进配置页 */
@Composable
private fun SourceRow(
    sources: List<com.iptv.player.domain.model.LiveSource>,
    selectedId: Long?,
    onSelect: (Long) -> Unit
) {
    LazyRow(
        modifier = Modifier
            .fillMaxWidth()
            .padding(bottom = 10.dp),
        contentPadding = PaddingValues(horizontal = IptvSpacing.screenHorizontal),
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        items(sources, key = { it.id }) { source ->
            val selected = source.id == selectedId
            Box(
                modifier = Modifier
                    .height(30.dp)
                    .clip(RoundedCornerShape(IptvRadius.chip))
                    .background(
                        if (selected) MaterialTheme.colorScheme.primary.copy(alpha = 0.16f)
                        else glassSurfaceColor()
                    )
                    .border(
                        width = 1.dp,
                        color = if (selected) MaterialTheme.colorScheme.primary.copy(alpha = 0.28f)
                        else glassBorderColor(),
                        shape = RoundedCornerShape(IptvRadius.chip)
                    )
                    .clickable { onSelect(source.id) }
                    .padding(horizontal = 12.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = source.name,
                    style = IptvText.badge,
                    color = if (selected) MaterialTheme.colorScheme.primary
                    else MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1
                )
            }
        }
    }
}

/** 全部 / 收藏 / 最近三段切换：同尺寸分段控件，选中为白底 + 细边。 */
@Composable
private fun ChannelTabRow(
    selected: ChannelTab,
    onSelect: (ChannelTab) -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .background(glassSurfaceColor())
            .border(1.dp, glassBorderColor(), RoundedCornerShape(18.dp))
            .padding(4.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        ChannelTab.entries.forEach { tab ->
            val label = when (tab) {
                ChannelTab.ALL -> stringResource(R.string.channel_tab_all)
                ChannelTab.FAVORITE -> stringResource(R.string.channel_tab_favorite)
                ChannelTab.RECENT -> stringResource(R.string.channel_tab_recent)
            }
            Box(
                modifier = Modifier
                    .weight(1f)
                    .height(34.dp)
                    .clip(RoundedCornerShape(9.dp))
                    .background(
                        if (selected == tab) MaterialTheme.colorScheme.primary.copy(alpha = 0.16f)
                        else Color.Transparent
                    )
                    .border(
                        width = if (selected == tab) 1.dp else 0.dp,
                        color = if (selected == tab) MaterialTheme.colorScheme.primary.copy(alpha = 0.26f)
                        else Color.Transparent,
                        shape = RoundedCornerShape(9.dp)
                    )
                    .clickable { onSelect(tab) },
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = label,
                    style = IptvText.chip,
                    color = if (selected == tab) MaterialTheme.colorScheme.onSurface
                    else MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1
                )
            }
        }
    }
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
            .background(
                if (selected) MaterialTheme.colorScheme.primary.copy(alpha = 0.16f)
                else glassSurfaceColor()
            )
            .border(
                width = 1.dp,
                color = if (selected) MaterialTheme.colorScheme.primary.copy(alpha = 0.26f)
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
            color = if (selected) MaterialTheme.colorScheme.primary
            else MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1
        )
    }
}

/** 频道卡片：统一 54dp 台标、频道编号、当前节目、播放状态和收藏入口。 */
@Composable
private fun ChannelRow(
    channel: Channel,
    now: EpgProgram?,
    localLogoUrl: String?,
    isLastPlayed: Boolean,
    onClick: () -> Unit,
    onToggleFavorite: () -> Unit
) {
    val context = androidx.compose.ui.platform.LocalContext.current
    IptvCard(onClick = onClick) {
        Row(
            modifier = Modifier.padding(start = 12.dp, end = 10.dp, top = 10.dp, bottom = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (isLastPlayed) {
                Box(
                    modifier = Modifier
                        .width(3.dp)
                        .height(52.dp)
                        .clip(RoundedCornerShape(2.dp))
                        .background(MaterialTheme.colorScheme.primary)
                )
                Spacer(modifier = Modifier.width(9.dp))
            }
            ChannelLogo(
                logoUrl = localLogoUrl ?: channel.logoUrl,
                name = channel.name,
                size = 54.dp,
                withPlate = true
            )
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = channel.name,
                        style = IptvText.cardTitle,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = String.format(Locale.US, "%03d", channel.orderIndex + 1),
                        style = IptvText.badge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Spacer(modifier = Modifier.height(4.dp))
                val subtitle = when {
                    now != null -> TimeFormat.time(context, now.startTime) + "–" +
                        TimeFormat.time(context, now.endTime) + "  " + now.title
                    !channel.groupName.isNullOrBlank() -> channel.groupName
                    else -> channel.sourceName
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (isLastPlayed) {
                        Box(
                            modifier = Modifier
                                .size(6.dp)
                                .clip(RoundedCornerShape(3.dp))
                                .background(MaterialTheme.colorScheme.primary)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                    }
                    Text(
                        text = subtitle.orEmpty(),
                        style = IptvText.caption,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            Spacer(modifier = Modifier.width(6.dp))
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .clip(RoundedCornerShape(10.dp))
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
                    tint = if (channel.isFavorite) FavoriteRed
                    else MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(20.dp)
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
        verticalArrangement = Arrangement.spacedBy(9.dp)
    ) {
        repeat(6) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(76.dp)
                    .alpha(alpha)
                    .clip(RoundedCornerShape(IptvRadius.card))
                    .background(MaterialTheme.colorScheme.surfaceVariant)
            )
        }
    }
}

/** 频道 logo：有图时深色底板 + Fit；无图时品牌渐变缩写块。 */
private val LogoGradients = listOf(
    listOf(Color(0xFF5B76FF), Color(0xFF3B4EDB)),
    listOf(Color(0xFF6A5BFF), Color(0xFF4B3FE0)),
    listOf(Color(0xFF16B6E0), Color(0xFF0A8FC0)),
    listOf(Color(0xFF7B3FE4), Color(0xFF5A22C4)),
    listOf(Color(0xFFA03BF0), Color(0xFF7018C0))
)

@Composable
fun ChannelLogo(
    logoUrl: String?,
    name: String,
    size: androidx.compose.ui.unit.Dp = 46.dp,
    withPlate: Boolean = true
) {
    Box(
        modifier = Modifier.size(size),
        contentAlignment = Alignment.Center
    ) {
        if (!logoUrl.isNullOrBlank()) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .clip(RoundedCornerShape(IptvRadius.logo))
                    .then(
                        if (withPlate) Modifier.background(
                            Brush.linearGradient(
                                listOf(Color(0xFF2A3240), Color(0xFF3B4556))
                            )
                        ) else Modifier
                    ),
                contentAlignment = Alignment.Center
            ) {
                AsyncImage(
                    model = logoUrl,
                    contentDescription = name,
                    contentScale = ContentScale.Fit,
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(5.dp)
                )
            }
        } else {
            val colors = LogoGradients[(name.hashCode().let { if (it < 0) -it else it }) % LogoGradients.size]
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .clip(RoundedCornerShape(IptvRadius.logo))
                    .background(Brush.linearGradient(colors)),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = name.take(2),
                    style = IptvText.chip.copy(fontWeight = FontWeight.Bold),
                    color = Color.White
                )
            }
        }
    }
}
