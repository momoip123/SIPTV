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
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.outlined.Dns
import androidx.compose.material.icons.outlined.LiveTv
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.remember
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
import com.iptv.player.core.designsystem.theme.BrandBlueDeep
import com.iptv.player.core.designsystem.theme.BrandBlueSoft
import com.iptv.player.core.designsystem.theme.BrandBlueStart
import com.iptv.player.core.designsystem.theme.FavoriteRed
import com.iptv.player.core.designsystem.theme.IptvRadius
import com.iptv.player.core.designsystem.theme.IptvSpacing
import com.iptv.player.core.designsystem.theme.IptvText
import com.iptv.player.core.designsystem.theme.SurfaceMist
import com.iptv.player.core.designsystem.theme.SurfaceWhite
import com.iptv.player.core.designsystem.theme.TextPrimary
import com.iptv.player.core.designsystem.theme.TextSecondary
import com.iptv.player.core.designsystem.theme.TextTertiary
import com.iptv.player.di.AppViewModels
import com.iptv.player.domain.model.Channel
import com.iptv.player.domain.model.EpgProgram
import com.iptv.player.domain.model.LiveSource
import com.iptv.player.ui.components.EmptyState
import com.iptv.player.ui.components.cardShadow
import com.iptv.player.ui.components.glassPill
import com.iptv.player.ui.components.IptvCard
import com.iptv.player.ui.components.glassPlate
import com.iptv.player.ui.components.IptvIconButton
import com.iptv.player.ui.components.IptvPageBackground
import com.iptv.player.ui.components.IptvTopBar
import com.iptv.player.ui.components.SearchInput
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * 频道列表页：页头（IPTV Player / 直播频道 + 搜索、设置白色图标按钮）
 * + 节目源胶囊行 + 分组标签行 + 高密度频道卡片列表。
 */
@Composable
fun ChannelScreen(
    onPlayChannel: (channelId: Long, sourceId: Long?) -> Unit,
    onAddSource: () -> Unit,
    onAddEpg: () -> Unit,
    /** 双击底栏频道 Tab 时递增，用于回到列表顶部 */
    scrollToTopSignal: Int = 0,
    viewModel: ChannelViewModel = viewModel(factory = AppViewModels.channel)
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val listState = rememberLazyListState()
    var showAddMenu by remember { mutableStateOf(false) }

    // 双击底栏「频道」Tab：列表回到顶部
    LaunchedEffect(scrollToTopSignal) {
        if (scrollToTopSignal > 0) listState.animateScrollToItem(0)
    }

    IptvPageBackground {
        Column(modifier = Modifier.fillMaxSize()) {
            IptvTopBar(
                title = stringResource(R.string.app_brand),
                subtitle = stringResource(R.string.channel_title),
                actions = {
                    IptvIconButton(
                        icon = if (state.searchActive) Icons.Filled.Close else Icons.Filled.Search,
                        contentDescription = stringResource(R.string.action_search),
                        onClick = viewModel::toggleSearch
                    )
                    IptvIconButton(
                        icon = Icons.Filled.Add,
                        contentDescription = stringResource(R.string.nav_add),
                        onClick = { showAddMenu = true }
                    )
                }
            )

            if (state.searchActive) {
                SearchInput(
                    value = state.query,
                    onValueChange = viewModel::onQueryChange,
                    placeholder = stringResource(R.string.channel_search_hint),
                    modifier = Modifier.padding(
                        start = IptvSpacing.screenHorizontal,
                        end = IptvSpacing.screenHorizontal,
                        bottom = 10.dp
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

            if (state.sources.isNotEmpty()) {
                SourceRow(
                    sources = state.sources,
                    selectedId = state.selectedSource?.id,
                    onSelect = { id ->
                        viewModel.onGroupSelect(null)
                        viewModel.onSourceSelect(id)
                    }
                )
            }

            GroupRow(
                groups = state.groups,
                selected = state.selectedGroup,
                onSelect = { viewModel.onGroupSelect(it) }
            )

            val list = state.visibleChannels

            if (list.isEmpty()) {
                EmptyState(
                    icon = Icons.Outlined.LiveTv,
                    title = stringResource(R.string.channel_no_result),
                    description = stringResource(R.string.channel_search_hint),
                    modifier = Modifier.weight(1f)
                )
            } else {
                LazyColumn(
                    state = listState,
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                    contentPadding = PaddingValues(
                        start = IptvSpacing.screenHorizontal,
                        end = IptvSpacing.screenHorizontal,
                        top = 2.dp,
                        bottom = IptvSpacing.contentBottomInset
                    ),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    items(list, key = { it.id }) { channel ->
                        ChannelRow(
                            channel = channel,
                            epgNow = state.epgNow[channel.id],
                            onClick = { onPlayChannel(channel.id, channel.sourceId) },
                            onToggleFavorite = { viewModel.toggleFavorite(channel.id) }
                        )
                    }
                }
            }
        }
    }

    if (showAddMenu) {
        ChannelAddMenu(
            onDismiss = { showAddMenu = false },
            onAddSource = {
                showAddMenu = false
                onAddSource()
            },
            onAddEpg = {
                showAddMenu = false
                onAddEpg()
            }
        )
    }
}

/** 节目源胶囊：选中为蓝色渐变白字，未选中为白色卡片 */
@Composable
private fun SourceRow(
    sources: List<LiveSource>,
    selectedId: Long?,
    onSelect: (Long) -> Unit
) {
    LazyRow(
        modifier = Modifier
            .fillMaxWidth()
            .padding(bottom = 10.dp),
        contentPadding = PaddingValues(horizontal = IptvSpacing.screenHorizontal),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        items(sources, key = { it.id }) { source ->
            val isSelected = source.id == selectedId
            val chipShape = RoundedCornerShape(IptvRadius.chip)
            val shadow = if (isSelected) Modifier else Modifier.glassPill(chipShape)
            Row(
                modifier = Modifier
                    .height(38.dp)
                    .then(shadow)
                    .clip(chipShape)
                    .background(
                        if (isSelected) {
                            Brush.linearGradient(listOf(BrandBlueStart, BrandBlueDeep))
                        } else {
                            Brush.linearGradient(
                                listOf(Color.Transparent, Color.Transparent)
                            )
                        }
                    )
                    .clickable { onSelect(source.id) }
                    .padding(horizontal = 14.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = Icons.Outlined.Dns,
                    contentDescription = null,
                    tint = if (isSelected) Color.White else TextTertiary,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = source.name,
                    style = IptvText.chip,
                    color = if (isSelected) Color.White else TextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.widthIn(max = 150.dp)
                )
            }
        }
    }
}

/** 频道页加号：选择添加频道源或 EPG 源 */
@Composable
private fun ChannelAddMenu(
    onDismiss: () -> Unit,
    onAddSource: () -> Unit,
    onAddEpg: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.nav_add)) },
        text = {
            Column {
                AddMenuRow(stringResource(R.string.config_add_source), onAddSource)
                AddMenuRow(stringResource(R.string.config_epg_add), onAddEpg)
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.action_close))
            }
        }
    )
}

@Composable
private fun AddMenuRow(label: String, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(text = label, style = MaterialTheme.typography.bodyLarge, color = TextPrimary)
    }
}

/** 分组标签行：无底色胶囊，选中为浅蓝底 + 主色字 */
@Composable
private fun GroupRow(
    groups: List<String>,
    selected: String?,
    onSelect: (String?) -> Unit
) {
    val rowState = rememberLazyListState()
    val allLabel = stringResource(R.string.channel_group_all)
    // 索引 0 固定插入「全部」，其余为源文件中解析出的分组
    val tabs = remember(groups, allLabel) {
        buildList<String>(groups.size + 1) {
            add(allLabel)
            addAll(groups)
        }
    }
    // 已选分组可能在很靠右：进来直接滚到它，无需手动滑
    LaunchedEffect(selected, tabs) {
        val index = if (selected == null) 0 else tabs.indexOf(selected).takeIf { it >= 0 } ?: 0
        rowState.animateScrollToItem(index)
    }
    LazyRow(
        state = rowState,
        modifier = Modifier
            .fillMaxWidth()
            .padding(bottom = 14.dp),
        contentPadding = PaddingValues(horizontal = IptvSpacing.screenHorizontal),
        horizontalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        itemsIndexed(
            items = tabs,
            key = { index, label -> if (index == 0) "__all__" else label }
        ) { index, label ->
            // 索引 0 是「全部」：传 null，ViewModel 渲染完整列表；其余按分组名过滤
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
            .background(if (selected) BrandBlueSoft else Color.Transparent)
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = text,
            style = IptvText.chip,
            color = if (selected) BrandBlue else TextSecondary,
            maxLines = 1
        )
    }
}

/** 频道卡片：44dp logo 方块 + 名称 15sp 加粗 + 分组 12sp 浅灰 + 34dp 收藏按钮 */
@Composable
private fun ChannelRow(
    channel: Channel,
    epgNow: EpgProgram?,
    onClick: () -> Unit,
    onToggleFavorite: () -> Unit
) {
    IptvCard(onClick = onClick, container = SurfaceMist) {
        Row(
            modifier = Modifier.padding(start = 12.dp, end = 12.dp, top = 9.dp, bottom = 9.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            ChannelLogo(logoUrl = channel.logoUrl, name = channel.name, size = 44.dp)
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = channel.name,
                    style = IptvText.cardTitle,
                    color = TextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(2.dp))
                if (epgNow != null) {
                    val formatter = remember { SimpleDateFormat("HH:mm", Locale.getDefault()) }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = "${formatter.format(Date(epgNow.startTime))}-${formatter.format(Date(epgNow.endTime))}",
                            style = IptvText.caption,
                            color = BrandBlue,
                            maxLines = 1
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = epgNow.title,
                            style = IptvText.caption,
                            color = TextSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
            Spacer(modifier = Modifier.width(8.dp))
            Box(
                modifier = Modifier
                    .size(34.dp)
                    .glassPlate(RoundedCornerShape(IptvRadius.tile))
                    .clickable(onClick = onToggleFavorite),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = if (channel.isFavorite) Icons.Filled.Favorite else Icons.Filled.FavoriteBorder,
                    contentDescription = stringResource(
                        if (channel.isFavorite) R.string.channel_favorite_remove
                        else R.string.channel_favorite_add
                    ),
                    tint = if (channel.isFavorite) FavoriteRed else TextTertiary,
                    modifier = Modifier.size(19.dp)
                )
            }
        }
    }
}

/** 频道 logo：44dp 圆角 13dp 渐变色块 + 白色两字缩写，有 logo 图时覆盖 */
private val LogoGradients = listOf(
    listOf(Color(0xFF3D8DFF), Color(0xFF1E63E6)),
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
    // 统一放在半透明磨砂玻璃底板上：白/彩色/深色台标都能保留自身边界
    Box(
        modifier = Modifier
            .size(size)
            .then(if (withPlate) Modifier.glassPlate(RoundedCornerShape(IptvRadius.logo)) else Modifier),
        contentAlignment = Alignment.Center
    ) {
        if (!logoUrl.isNullOrBlank()) {
            AsyncImage(
                model = logoUrl,
                contentDescription = name,
                contentScale = ContentScale.Fit,
                modifier = Modifier
                    .fillMaxSize()
                    .padding(5.dp)
            )
        } else {
            val colors = LogoGradients[(name.hashCode().let { if (it < 0) -it else it }) % LogoGradients.size]
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(4.dp)
                    .clip(RoundedCornerShape(IptvRadius.tile))
                    .background(Brush.linearGradient(colors)),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = name.take(2),
                    style = IptvText.chip.copy(fontWeight = FontWeight.ExtraBold),
                    color = Color.White
                )
            }
        }
    }
}
