package com.iptv.player.feature.epg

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
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoFixHigh
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.iptv.player.R
import com.iptv.player.core.designsystem.theme.IptvRadius
import com.iptv.player.core.designsystem.theme.IptvSpacing
import com.iptv.player.di.AppViewModels
import com.iptv.player.domain.model.Channel
import com.iptv.player.domain.model.EpgChannel
import com.iptv.player.ui.components.EmptyState
import com.iptv.player.ui.components.IptvCard
import com.iptv.player.ui.components.IptvTopBar
import com.iptv.player.ui.components.SearchInput
import com.iptv.player.ui.components.SecondaryButton
import androidx.compose.material.icons.outlined.LiveTv

@Composable
fun EpgMappingScreen(
    sourceId: Long?,
    onBack: () -> Unit,
    viewModel: EpgMappingViewModel = viewModel(factory = AppViewModels.epgMapping)
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    var pickTarget by remember { mutableStateOf<Channel?>(null) }

    LaunchedEffect(sourceId) {
        if (sourceId != null) viewModel.setSource(sourceId)
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding()
    ) {
        IptvTopBar(
            title = stringResource(R.string.config_epg_mapping_title),
            subtitle = stringResource(R.string.config_epg_mapping_desc),
            onBack = onBack
        )

        if (state.epgSources.isNotEmpty()) {
            LazyRow(
                contentPadding = androidx.compose.foundation.layout.PaddingValues(
                    horizontal = IptvSpacing.screenHorizontal
                ),
                horizontalArrangement = Arrangement.spacedBy(IptvSpacing.sm)
            ) {
                items(state.epgSources, key = { it.id }) { epg ->
                    EpgChip(
                        label = epg.name,
                        selected = state.selectedEpgSourceId == epg.id,
                        onClick = { viewModel.selectEpgSource(epg.id) }
                    )
                }
            }
            Spacer(modifier = Modifier.height(IptvSpacing.md))
        }

        Row(
            modifier = Modifier.padding(horizontal = IptvSpacing.screenHorizontal),
            verticalAlignment = Alignment.CenterVertically
        ) {
            SearchInput(
                value = state.query,
                onValueChange = viewModel::onQueryChange,
                placeholder = stringResource(R.string.channel_search_hint),
                modifier = Modifier.weight(1f)
            )
            Spacer(modifier = Modifier.width(IptvSpacing.sm))
            SecondaryButton(
                text = stringResource(R.string.config_epg_auto_map),
                onClick = viewModel::autoMap,
                modifier = Modifier.width(96.dp)
            )
        }

        Spacer(modifier = Modifier.height(IptvSpacing.md))

        if (state.channels.isEmpty()) {
            EmptyState(
                icon = Icons.Outlined.LiveTv,
                title = stringResource(R.string.channel_empty_title),
                description = stringResource(R.string.channel_empty_desc),
                modifier = Modifier.weight(1f)
            )
        } else if (state.epgChannels.isEmpty()) {
            EmptyState(
                icon = Icons.Outlined.LiveTv,
                title = stringResource(R.string.config_epg_no_channel),
                description = stringResource(R.string.config_epg_mapping_desc),
                modifier = Modifier.weight(1f)
            )
        } else {
            LazyColumn(
                modifier = Modifier.weight(1f),
                contentPadding = androidx.compose.foundation.layout.PaddingValues(
                    start = IptvSpacing.screenHorizontal,
                    end = IptvSpacing.screenHorizontal,
                    top = IptvSpacing.xs,
                    bottom = IptvSpacing.xxl
                ),
                verticalArrangement = Arrangement.spacedBy(IptvSpacing.sm)
            ) {
                items(state.visibleChannels, key = { it.id }) { channel ->
                    val mapped = state.mappings[channel.id]
                    IptvCard(onClick = { pickTarget = channel }) {
                        Row(
                            modifier = Modifier.padding(IptvSpacing.lg),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = channel.name,
                                    style = MaterialTheme.typography.bodyLarge,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = mapped ?: stringResource(R.string.config_epg_not_selected),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = if (mapped != null) MaterialTheme.colorScheme.primary
                                    else MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Icon(
                                imageVector = Icons.Filled.AutoFixHigh,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }
    }

    pickTarget?.let { channel ->
        EpgChannelPicker(
            channel = channel,
            channels = state.epgChannels,
            current = state.mappings[channel.id],
            onDismiss = { pickTarget = null },
            onPick = { epgChannelId ->
                viewModel.mapChannel(channel.id, epgChannelId)
                pickTarget = null
            }
        )
    }
}

@Composable
private fun EpgChip(label: String, selected: Boolean, onClick: () -> Unit) {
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
            color = if (selected) androidx.compose.ui.graphics.Color.White
            else MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = IptvSpacing.md, vertical = IptvSpacing.sm)
        )
    }
}

@Composable
private fun EpgChannelPicker(
    channel: Channel,
    channels: List<EpgChannel>,
    current: String?,
    onDismiss: () -> Unit,
    onPick: (String?) -> Unit
) {
    var query by remember { mutableStateOf("") }
    val filtered = channels.filter {
        query.isBlank() || it.displayName.contains(query, ignoreCase = true) ||
            it.channelId.contains(query, ignoreCase = true)
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(channel.name, maxLines = 1, overflow = TextOverflow.Ellipsis) },
        text = {
            Column(modifier = Modifier.height(420.dp)) {
                SearchInput(
                    value = query,
                    onValueChange = { query = it },
                    placeholder = stringResource(R.string.channel_search_hint)
                )
                Spacer(modifier = Modifier.height(IptvSpacing.sm))
                LazyColumn(modifier = Modifier.fillMaxWidth()) {
                    item {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onPick(null) }
                                .padding(vertical = IptvSpacing.md),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = stringResource(R.string.config_epg_not_selected),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    items(filtered, key = { it.id }) { epgChannel ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onPick(epgChannel.channelId) }
                                .padding(vertical = IptvSpacing.md),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = epgChannel.displayName,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = if (current == epgChannel.channelId) MaterialTheme.colorScheme.primary
                                    else MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = epgChannel.channelId,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            if (current == epgChannel.channelId) {
                                Text(
                                    text = "✓",
                                    style = MaterialTheme.typography.bodyLarge,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_close)) }
        }
    )
}
