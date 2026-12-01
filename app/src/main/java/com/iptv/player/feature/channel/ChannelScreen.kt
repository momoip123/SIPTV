package com.iptv.player.feature.channel

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.outlined.Dns
import androidx.compose.material.icons.outlined.LiveTv
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import coil.compose.AsyncImage
import com.iptv.player.R
import com.iptv.player.core.designsystem.theme.BrandBlue
import com.iptv.player.core.designsystem.theme.BrandBlueSoft
import com.iptv.player.core.designsystem.theme.BrandBlueStart
import com.iptv.player.core.designsystem.theme.IptvRadius
import com.iptv.player.core.designsystem.theme.IptvSpacing
import com.iptv.player.core.designsystem.theme.IptvText
import com.iptv.player.core.designsystem.theme.SurfaceWhite
import com.iptv.player.core.designsystem.theme.TextPrimary
import com.iptv.player.core.designsystem.theme.TextSecondary
import com.iptv.player.di.AppViewModels
import com.iptv.player.domain.model.Channel
import com.iptv.player.domain.model.LiveSource
import com.iptv.player.ui.components.EmptyState
import com.iptv.player.ui.components.IptvCard
import com.iptv.player.ui.components.SearchInput
import com.iptv.player.ui.components.cardShadow
import com.iptv.player.ui.components.glass

/**
 * 频道列表页（极简风格）：
 * 只有「毛玻璃标题栏 + 筛选胶囊行 + 频道卡片列表」三段，
 * 不包含任何线路 / 节目源切换类 UI。
 */
@Composable
fun ChannelScreen(
    onPlayChannel: (channelId: Long, sourceId: Long?) -> Unit,
    onAddSource: () -> Unit,
    onOpenConfig: () -> Unit,
    viewModel: ChannelViewModel = viewModel(factory = AppViewModels.channel)
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    var category by remember { mutableStateOf(ChannelCategory.ALL) }

    Column(modifier = Modifier.fillMaxSize()) {
        GlassHeader(
            query = state.query,
            searchActive = state.searchActive,
            onQueryChange = viewModel::onQueryChange,
            onToggleSearch = viewModel::toggleSearch,
            onOpenConfig = onOpenConfig
        )

        if (state.searchActive) {
            SearchInput(
                value = state.query,
                onValueChange = viewModel::onQueryChange,
                placeholder = stringResource(R.string.channel_search_hint),
                modifier = Modifier.padding(
                    start = IptvSpacing.screenHorizontal,
                    end = IptvSpacing.screenHorizontal,
                    bottom = IptvSpacing.sm
                )
            )
        }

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

        if (state.sources.size > 1) {
            SourceRow(
                sources = state.sources,
                selectedId = state.selectedSource?.id,
                onSelect = viewModel::onSourceSelect
            )
        }

        FilterPillRow(
            selected = category,
            onSelect = { category = it }
        )

        val list = state.visibleChannels.filter { category.matches(it) }

        if (list.isEmpty()) {
            EmptyState(
                icon = Icons.Outlined.LiveTv,
                title = stringResource(R.string.channel_no_result),
                description = stringResource(R.string.channel_search_hint),
                modifier = Modifier.weight(1f)
            )
        } else {
            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                contentPadding = PaddingValues(
                    start = IptvSpacing.screenHorizontal,
                    end = IptvSpacing.screenHorizontal,
                    top = IptvSpacing.md,
                    bottom = IptvSpacing.contentBottomInset
                ),
                verticalArrangement = Arrangement.spacedBy(IptvSpacing.md)
            ) {
                items(list, key = { it.id }) { channel ->
                    ChannelRow(
                        channel = channel,
                        onClick = { onPlayChannel(channel.id, channel.sourceId) },
                        onToggleFavorite = { viewModel.toggleFavorite(channel.id) }
                    )
                }
            }
        }
    }
}

/** 频道分类：只用 UI 侧筛选，不改数据层 */
enum class ChannelCategory(val labelRes: Int) {
    ALL(R.string.channel_group_all),
    CENTRAL(R.string.channel_category_central),
    SATELLITE(R.string.channel_category_satellite),
    LOCAL(R.string.channel_category_local),
    MOVIE(R.string.channel_category_movie);

    fun matches(channel: Channel): Boolean {
        val name = channel.name
        val group = channel.groupName.orEmpty()
        val text = "$name $group"
        return when (this) {
            ALL -> true
            CENTRAL -> text.contains("CCTV", true) || text.contains("中央")
            SATELLITE -> text.contains("卫视")
            MOVIE -> text.contains("电影") || text.contains("影视") || text.contains("影视频道")
            LOCAL -> !(text.contains("CCTV", true) || text.contains("中央") ||
                text.contains("卫视") || text.contains("电影") || text.contains("影视"))
        }
    }
}

@Composable
private fun GlassHeader(
    query: String,
    searchActive: Boolean,
    onQueryChange: (String) -> Unit,
    onToggleSearch: () -> Unit,
    onOpenConfig: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .glass(RoundedCornerShape(bottomStart = IptvRadius.lg, bottomEnd = IptvRadius.lg))
            .padding(
                start = IptvSpacing.screenHorizontal,
                end = IptvSpacing.screenHorizontal,
                top = 14.dp,
                bottom = 12.dp
            ),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = stringResource(R.string.app_brand),
                style = IptvText.brandTitle,
                color = TextPrimary
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = stringResource(R.string.channel_title),
                style = IptvText.subtitle,
                color = TextSecondary
            )
        }
        HeaderIconButton(
            icon = if (searchActive) Icons.Filled.Close else Icons.Filled.Search,
            contentDescription = stringResource(R.string.action_search),
            onClick = onToggleSearch
        )
        Spacer(modifier = Modifier.width(IptvSpacing.sm))
        HeaderIconButton(
            icon = Icons.Outlined.Settings,
            contentDescription = stringResource(R.string.profile_appearance),
            onClick = onOpenConfig
        )
    }
}

@Composable
private fun HeaderIconButton(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    contentDescription: String,
    onClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .size(38.dp)
            .clip(CircleShape)
            .background(SurfaceWhite)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Icon(imageVector = icon, contentDescription = contentDescription, tint = TextPrimary, modifier = Modifier.size(19.dp))
    }
}

/** 筛选胶囊行：选中浅蓝底蓝字，未选中白底灰字 */
@Composable
private fun FilterPillRow(
    selected: ChannelCategory,
    onSelect: (ChannelCategory) -> Unit
) {
    LazyRow(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = IptvSpacing.md, bottom = 6.dp),
        contentPadding = PaddingValues(horizontal = IptvSpacing.screenHorizontal),
        horizontalArrangement = Arrangement.spacedBy(IptvSpacing.sm)
    ) {
        items(ChannelCategory.entries.toList(), key = { it.name }) { item ->
            val isSelected = item == selected
            Box(
                modifier = Modifier
                    .height(36.dp)
                    .clip(RoundedCornerShape(IptvRadius.pill))
                    .background(if (isSelected) BrandBlueSoft else SurfaceWhite)
                    .clickable { onSelect(item) }
                    .padding(horizontal = 16.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = stringResource(item.labelRes),
                    style = IptvText.chip,
                    color = if (isSelected) BrandBlue else TextSecondary,
                    maxLines = 1
                )
            }
        }
    }
}

/** 节目源横滑胶囊：在首页直接切换已添加的节目源，切换后列表随之刷新 */
@Composable
private fun SourceRow(
    sources: List<LiveSource>,
    selectedId: Long?,
    onSelect: (Long) -> Unit
) {
    LazyRow(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = IptvSpacing.md),
        contentPadding = PaddingValues(horizontal = IptvSpacing.screenHorizontal),
        horizontalArrangement = Arrangement.spacedBy(IptvSpacing.sm)
    ) {
        items(sources, key = { it.id }) { source ->
            val isSelected = source.id == selectedId
            Row(
                modifier = Modifier
                    .height(36.dp)
                    .clip(RoundedCornerShape(IptvRadius.pill))
                    .background(if (isSelected) BrandBlueSoft else SurfaceWhite)
                    .clickable { onSelect(source.id) }
                    .padding(horizontal = 14.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = Icons.Outlined.Dns,
                    contentDescription = null,
                    tint = if (isSelected) BrandBlue else TextSecondary,
                    modifier = Modifier.size(15.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = source.name,
                    style = IptvText.chip,
                    color = if (isSelected) BrandBlue else TextSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.widthIn(max = 140.dp)
                )
            }
        }
    }
}

@Composable
private fun ChannelRow(
    channel: Channel,
    onClick: () -> Unit,
    onToggleFavorite: () -> Unit
) {
    IptvCard(onClick = onClick) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            ChannelLogo(logoUrl = channel.logoUrl, name = channel.name, size = 56.dp)
            Spacer(modifier = Modifier.width(IptvSpacing.md))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = channel.name,
                    style = IptvText.cardTitle,
                    color = TextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(4.dp))
                val sub = channel.groupName?.takeIf { it.isNotBlank() } ?: channel.sourceName
                Text(
                    text = sub,
                    style = IptvText.caption,
                    color = TextSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Spacer(modifier = Modifier.width(IptvSpacing.xs))
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .clip(CircleShape)
                    .background(if (channel.isFavorite) com.iptv.player.core.designsystem.theme.BrandBlueSoft else androidx.compose.ui.graphics.Color(0xFFF2F3F5))
                    .clickable(onClick = onToggleFavorite),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = if (channel.isFavorite) Icons.Filled.Favorite else Icons.Filled.FavoriteBorder,
                    contentDescription = stringResource(
                        if (channel.isFavorite) R.string.channel_favorite_remove
                        else R.string.channel_favorite_add
                    ),
                    tint = if (channel.isFavorite) BrandBlue else TextSecondary,
                    modifier = Modifier.size(18.dp)
                )
            }
        }
    }
}

@Composable
fun ChannelLogo(logoUrl: String?, name: String, size: androidx.compose.ui.unit.Dp = 56.dp) {
    Box(
        modifier = Modifier
            .size(size)
            .clip(RoundedCornerShape(14.dp))
            .background(BrandBlueSoft),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = name.take(2),
            style = IptvText.chip.copy(fontWeight = FontWeight.Bold),
            color = BrandBlue
        )
        if (!logoUrl.isNullOrBlank()) {
            AsyncImage(
                model = logoUrl,
                contentDescription = name,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
        }
    }
}
