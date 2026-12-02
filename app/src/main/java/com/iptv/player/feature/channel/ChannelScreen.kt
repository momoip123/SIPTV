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
import androidx.compose.ui.platform.LocalContext
import com.iptv.player.ui.components.EmptyState
import com.iptv.player.ui.components.TimeFormat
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
    /** 双击底栏频道 Tab 时递增，用于回到列表顶部 */
    scrollToTopSignal: Int = 0,
    viewModel: ChannelViewModel = viewModel(factory = AppViewModels.channel)
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val listState = rememberLazyListState()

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
                            now = state.epgNow[channel.id],
                            localLogoUrl = state.localLogos[channel.name.trim().lowercase()],
                            onClick = { onPlayChannel(channel.id, channel.sourceId) },
                            onToggleFavorite = { viewModel.toggleFavorite(channel.id) }
                        )
                    }
                }
            }
        }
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
    now: EpgProgram?,
    localLogoUrl: String?,
    onClick: () -> Unit,
    onToggleFavorite: () -> Unit
) {
    val context = LocalContext.current
    IptvCard(onClick = onClick, container = SurfaceMist) {
        Row(
            modifier = Modifier.padding(start = 12.dp, end = 12.dp, top = 10.dp, bottom = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // 台标直接铺在卡片上，不加底板；尺寸跟随卡片放大，一眼能看清
            ChannelLogo(
                logoUrl = localLogoUrl ?: channel.logoUrl,
                name = channel.name,
                size = 56.dp,
                withPlate = false
            )
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = channel.name,
                    style = IptvText.cardTitle,
                    color = TextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (now != null) {
                    Spacer(modifier = Modifier.height(3.dp))
                    Text(
                        text = TimeFormat.time(context, now.startTime) + "-" +
                            TimeFormat.time(context, now.endTime) + " · " + now.title,
                        style = IptvText.badge,
                        color = TextSecondary,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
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
    // 有图时统一垫深色底板：不少台标是纯白字透明底，浅色卡片上会糊成一片；
    // 深灰蓝底板能同时托住白字、彩色和深色台标。无图时仍用渐变缩写块，不加底板。
    Box(
        modifier = Modifier.size(size),
        contentAlignment = Alignment.Center
    ) {
        if (!logoUrl.isNullOrBlank()) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .clip(RoundedCornerShape(IptvRadius.logo))
                    .background(
                        Brush.linearGradient(
                            listOf(Color(0xFF2B3442), Color(0xFF3C4859))
                        )
                    ),
                contentAlignment = Alignment.Center
            ) {
                AsyncImage(
                    model = logoUrl,
                    contentDescription = name,
                    contentScale = ContentScale.Fit,
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(4.dp)
                )
            }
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
