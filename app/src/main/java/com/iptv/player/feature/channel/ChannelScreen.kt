package com.iptv.player.feature.channel

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.SwapVert
import androidx.compose.material.icons.outlined.LiveTv
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import com.iptv.player.core.designsystem.theme.IptvRadius
import com.iptv.player.core.designsystem.theme.IptvSpacing
import com.iptv.player.di.AppViewModels
import com.iptv.player.domain.model.Channel
import com.iptv.player.domain.model.ChannelSort
import com.iptv.player.domain.model.ChannelTab
import com.iptv.player.ui.components.EmptyState
import com.iptv.player.ui.components.IptvCard
import com.iptv.player.ui.components.IptvTopBar
import com.iptv.player.ui.components.InfoPill
import com.iptv.player.ui.components.SearchInput

@Composable
fun ChannelScreen(
    onPlayChannel: (channelId: Long, sourceId: Long?) -> Unit,
    onAddSource: () -> Unit,
    onOpenConfig: () -> Unit,
    viewModel: ChannelViewModel = viewModel(factory = AppViewModels.channel)
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    var showSourcePicker by remember { mutableStateOf(false) }
    var showSortPicker by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding()
    ) {
        ChannelHeader(
            query = state.query,
            searchActive = state.searchActive,
            onQueryChange = viewModel::onQueryChange,
            onToggleSearch = viewModel::toggleSearch,
            onOpenConfig = onOpenConfig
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

        if (state.searchActive) {
            SearchInput(
                value = state.query,
                onValueChange = viewModel::onQueryChange,
                placeholder = stringResource(R.string.channel_search_hint),
                modifier = Modifier.padding(horizontal = IptvSpacing.screenHorizontal)
            )
            Spacer(modifier = Modifier.height(IptvSpacing.sm))
        }

        SourceBar(
            sourceName = state.selectedSource?.name ?: stringResource(R.string.channel_group_all),
            channelCount = state.channels.size,
            onClick = { showSourcePicker = true }
        )

        TabSwitcher(
            selectedTab = state.tab,
            favoriteCount = state.favorites.size,
            recentCount = state.recent.size,
            onSelect = viewModel::onTabChange
        )

        if (state.groups.isNotEmpty() && state.tab == ChannelTab.ALL) {
            LazyRow(
                contentPadding = androidx.compose.foundation.layout.PaddingValues(
                    horizontal = IptvSpacing.screenHorizontal
                ),
                horizontalArrangement = Arrangement.spacedBy(IptvSpacing.sm)
            ) {
                item {
                    GroupChip(
                        label = stringResource(R.string.channel_group_all),
                        selected = state.selectedGroup == null,
                        onClick = { viewModel.onGroupSelect(null) }
                    )
                }
                items(state.groups, key = { it }) { group ->
                    GroupChip(
                        label = group,
                        selected = state.selectedGroup == group,
                        onClick = {
                            viewModel.onGroupSelect(if (state.selectedGroup == group) null else group)
                        }
                    )
                }
            }
            Spacer(modifier = Modifier.height(IptvSpacing.sm))
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = IptvSpacing.screenHorizontal, vertical = IptvSpacing.xs),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = stringResource(R.string.unit_channel_count, state.visibleChannels.size),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.weight(1f)
            )
            Surface(
                shape = RoundedCornerShape(IptvRadius.pill),
                color = MaterialTheme.colorScheme.surfaceVariant,
                modifier = Modifier.clickable { showSortPicker = true }
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = IptvSpacing.md, vertical = IptvSpacing.xs),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Filled.SwapVert,
                        contentDescription = stringResource(R.string.channel_sort),
                        modifier = Modifier.size(16.dp),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.width(IptvSpacing.xs))
                    Text(
                        text = sortLabel(state.sort),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        if (state.visibleChannels.isEmpty()) {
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
                contentPadding = androidx.compose.foundation.layout.PaddingValues(
                    start = IptvSpacing.screenHorizontal,
                    end = IptvSpacing.screenHorizontal,
                    top = IptvSpacing.xs,
                    bottom = IptvSpacing.xxl
                ),
                verticalArrangement = Arrangement.spacedBy(IptvSpacing.sm)
            ) {
                items(state.visibleChannels, key = { it.id }) { channel ->
                    ChannelRow(
                        channel = channel,
                        onClick = { onPlayChannel(channel.id, channel.sourceId) },
                        onToggleFavorite = { viewModel.toggleFavorite(channel.id) }
                    )
                }
            }
        }
    }

    if (showSourcePicker) {
        AlertDialog(
            onDismissRequest = { showSourcePicker = false },
            title = { Text(stringResource(R.string.channel_source_switcher)) },
            text = {
                Column {
                    state.sources.forEach { source ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    viewModel.onSourceSelect(source.id)
                                    showSourcePicker = false
                                }
                                .padding(vertical = IptvSpacing.xs),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            RadioButton(
                                selected = state.selectedSource?.id == source.id,
                                onClick = {
                                    viewModel.onSourceSelect(source.id)
                                    showSourcePicker = false
                                }
                            )
                            Column {
                                Text(source.name, style = MaterialTheme.typography.bodyMedium)
                                Text(
                                    text = stringResource(R.string.unit_channel_count, source.channelCount),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showSourcePicker = false }) {
                    Text(stringResource(R.string.action_close))
                }
            }
        )
    }

    if (showSortPicker) {
        AlertDialog(
            onDismissRequest = { showSortPicker = false },
            title = { Text(stringResource(R.string.channel_sort)) },
            text = {
                Column {
                    ChannelSort.entries.forEach { sort ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    viewModel.onSortChange(sort)
                                    showSortPicker = false
                                }
                                .padding(vertical = IptvSpacing.xs),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            RadioButton(
                                selected = state.sort == sort,
                                onClick = {
                                    viewModel.onSortChange(sort)
                                    showSortPicker = false
                                }
                            )
                            Text(sortLabel(sort), style = MaterialTheme.typography.bodyMedium)
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showSortPicker = false }) {
                    Text(stringResource(R.string.action_close))
                }
            }
        )
    }
}

@Composable
private fun sortLabel(sort: ChannelSort): String = stringResource(
    when (sort) {
        ChannelSort.DEFAULT -> R.string.channel_sort_default
        ChannelSort.NAME -> R.string.channel_sort_name
        ChannelSort.GROUP -> R.string.channel_sort_group
        ChannelSort.RECENT -> R.string.channel_sort_recent
    }
)

@Composable
private fun ChannelHeader(
    query: String,
    searchActive: Boolean,
    onQueryChange: (String) -> Unit,
    onToggleSearch: () -> Unit,
    onOpenConfig: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = IptvSpacing.screenHorizontal, vertical = IptvSpacing.md),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(40.dp)
                .clip(RoundedCornerShape(IptvRadius.sm))
                .background(
                    Brush.linearGradient(
                        listOf(MaterialTheme.colorScheme.primary, MaterialTheme.colorScheme.secondary)
                    )
                ),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Outlined.LiveTv,
                contentDescription = null,
                tint = Color.White,
                modifier = Modifier.size(22.dp)
            )
        }
        Spacer(modifier = Modifier.width(IptvSpacing.md))
        Column(modifier = Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = stringResource(R.string.app_brand),
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Spacer(modifier = Modifier.width(IptvSpacing.xs))
                Text(
                    text = stringResource(R.string.app_brand_subtitle),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.primary
                )
            }
            Text(
                text = stringResource(R.string.channel_title),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        IconButton(onClick = onToggleSearch) {
            Icon(
                imageVector = if (searchActive) Icons.Filled.Close else Icons.Filled.Search,
                contentDescription = stringResource(R.string.action_search),
                tint = MaterialTheme.colorScheme.onSurface
            )
        }
        IconButton(onClick = onOpenConfig) {
            Icon(
                imageVector = Icons.Outlined.Settings,
                contentDescription = stringResource(R.string.profile_appearance),
                tint = MaterialTheme.colorScheme.onSurface
            )
        }
    }
}

@Composable
private fun SourceBar(
    sourceName: String,
    channelCount: Int,
    onClick: () -> Unit
) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = IptvSpacing.screenHorizontal)
            .clip(RoundedCornerShape(IptvRadius.sm))
            .clickable(onClick = onClick),
        color = MaterialTheme.colorScheme.surfaceVariant,
        shape = RoundedCornerShape(IptvRadius.sm)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = IptvSpacing.md, vertical = IptvSpacing.sm),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = Icons.Outlined.LiveTv,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(18.dp)
            )
            Spacer(modifier = Modifier.width(IptvSpacing.sm))
            Text(
                text = sourceName,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            InfoPill(text = stringResource(R.string.unit_channel_count, channelCount))
            Spacer(modifier = Modifier.width(IptvSpacing.xs))
            Text(
                text = stringResource(R.string.channel_source_switcher),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.primary
            )
        }
    }
}

@Composable
private fun TabSwitcher(
    selectedTab: ChannelTab,
    favoriteCount: Int,
    recentCount: Int,
    onSelect: (ChannelTab) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = IptvSpacing.screenHorizontal, vertical = IptvSpacing.sm),
        horizontalArrangement = Arrangement.spacedBy(IptvSpacing.sm)
    ) {
        TabPill(
            label = stringResource(R.string.channel_tab_all),
            selected = selectedTab == ChannelTab.ALL,
            onClick = { onSelect(ChannelTab.ALL) },
            modifier = Modifier.weight(1f)
        )
        TabPill(
            label = "${stringResource(R.string.channel_tab_favorite)} $favoriteCount",
            selected = selectedTab == ChannelTab.FAVORITE,
            onClick = { onSelect(ChannelTab.FAVORITE) },
            modifier = Modifier.weight(1f)
        )
        TabPill(
            label = "${stringResource(R.string.channel_tab_recent)} $recentCount",
            selected = selectedTab == ChannelTab.RECENT,
            onClick = { onSelect(ChannelTab.RECENT) },
            modifier = Modifier.weight(1f)
        )
    }
}

@Composable
private fun TabPill(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier
            .height(36.dp)
            .clip(RoundedCornerShape(IptvRadius.pill))
            .clickable(onClick = onClick),
        color = if (selected) MaterialTheme.colorScheme.primary.copy(alpha = 0.12f)
        else MaterialTheme.colorScheme.surfaceVariant,
        shape = RoundedCornerShape(IptvRadius.pill)
    ) {
        Box(contentAlignment = Alignment.Center) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = if (selected) MaterialTheme.colorScheme.primary
                else MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun GroupChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit
) {
    Surface(
        modifier = Modifier
            .clip(RoundedCornerShape(IptvRadius.pill))
            .clickable(onClick = onClick),
        color = if (selected) MaterialTheme.colorScheme.primary
        else MaterialTheme.colorScheme.surfaceVariant,
        shape = RoundedCornerShape(IptvRadius.pill)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = if (selected) Color.White else MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = IptvSpacing.md, vertical = IptvSpacing.sm)
        )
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
            modifier = Modifier.padding(horizontal = IptvSpacing.lg, vertical = IptvSpacing.md),
            verticalAlignment = Alignment.CenterVertically
        ) {
            ChannelLogo(logoUrl = channel.logoUrl, name = channel.name)
            Spacer(modifier = Modifier.width(IptvSpacing.md))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = channel.name,
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(IptvSpacing.xxs))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    val group = channel.groupName ?: channel.sourceName
                    if (group.isNotBlank()) {
                        Text(
                            text = group,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
            IconButton(onClick = onToggleFavorite) {
                Icon(
                    imageVector = if (channel.isFavorite) Icons.Filled.Favorite
                    else Icons.Filled.FavoriteBorder,
                    contentDescription = stringResource(
                        if (channel.isFavorite) R.string.channel_favorite_remove
                        else R.string.channel_favorite_add
                    ),
                    tint = if (channel.isFavorite) MaterialTheme.colorScheme.primary
                    else MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
fun ChannelLogo(logoUrl: String?, name: String, size: androidx.compose.ui.unit.Dp = 48.dp) {
    Box(
        modifier = Modifier
            .size(size)
            .clip(RoundedCornerShape(IptvRadius.sm))
            .background(MaterialTheme.colorScheme.secondaryContainer),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = name.take(2),
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSecondaryContainer.copy(alpha = 0.7f)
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
