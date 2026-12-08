package com.iptv.player.feature.channel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.iptv.player.core.util.ChannelNameOrder
import com.iptv.player.domain.model.EpgProgram
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import com.iptv.player.data.local.SettingsDataStore
import com.iptv.player.data.logo.LocalLogoStore
import com.iptv.player.data.repository.normalizeChannelName
import com.iptv.player.domain.model.Channel
import com.iptv.player.domain.model.ChannelGroupMode
import com.iptv.player.domain.model.ChannelLayout
import com.iptv.player.domain.model.ChannelSort
import com.iptv.player.domain.model.ChannelTab
import com.iptv.player.domain.model.FavoriteItem
import com.iptv.player.domain.model.LiveSource
import com.iptv.player.domain.model.PlaybackRecord
import com.iptv.player.domain.repository.ChannelRepository
import com.iptv.player.domain.repository.EpgRepository
import com.iptv.player.domain.repository.SourceRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class ChannelUiState(
    val sources: List<LiveSource> = emptyList(),
    val selectedSource: LiveSource? = null,
    val channels: List<Channel> = emptyList(),
    val visibleChannels: List<Channel> = emptyList(),
    val groups: List<String> = emptyList(),
    /** 分类 Tab：键用于过滤，标签用于显示（按源内顺序时同名分类会带源名） */
    val groupTabs: List<ChannelGroupTab> = emptyList(),
    val groupMode: ChannelGroupMode = ChannelGroupMode.MERGED,
    val favorites: List<FavoriteItem> = emptyList(),
    val recent: List<PlaybackRecord> = emptyList(),
    val query: String = "",
    val searchActive: Boolean = false,
    val tab: ChannelTab = ChannelTab.ALL,
    val selectedGroup: String? = null,
    val sort: ChannelSort = ChannelSort.DEFAULT,
    val layout: ChannelLayout = ChannelLayout.LIST,
    val isLoading: Boolean = true,
    /** 本地台标：频道名小写键 → 图片 URI，命中时优先于网络台标 */
    val localLogos: Map<String, String> = emptyMap(),
    /** 各频道当前正在播出的节目（用于列表卡片下方的实时节目单） */
    val epgNow: Map<Long, EpgProgram?> = emptyMap()
) {
    val hasSources: Boolean get() = sources.isNotEmpty()
}

/** 分类 Tab：key 用于过滤（可能带源 id），label 用于显示 */
data class ChannelGroupTab(val key: String, val label: String)

/**
 * 频道分组索引：按分类建立「分类键 → 频道列表」的桶。
 *
 * 两种分类方式：
 * - [ChannelGroupMode.MERGED]：不同源里同名的分类并成一个 Tab（历史行为）；
 * - [ChannelGroupMode.SOURCE_ORDER]：完全按频道列表本身的顺序平铺（源顺序 → 源文件内先后），
 *   不做分类归并，也没有分类 Tab。
 */
data class ChannelGroupIndex(
    /** 当前源下的完整频道列表，"全部" Tab 直接使用 */
    val all: List<Channel>,
    /** 分类键 → 该分类的频道列表 */
    val byGroup: Map<String, List<Channel>>,
    /** 分类标签列表（显示用），顺序即 Tab 顺序 */
    val groups: List<String>,
    /** 分类键 + 显示标签，选中/过滤用键，避免两个源同名分类混淆 */
    val tabs: List<ChannelGroupTab> = groups.map { ChannelGroupTab(it, it) }
) {
    companion object {
        /** 频道所属分类的键：两种模式分类栏都用合并后的分类名，直接按名字过滤 */
        fun keyOf(channel: Channel, @Suppress("UNUSED_PARAMETER") mode: ChannelGroupMode): String =
            channel.groupName?.trim().orEmpty()

        fun build(
            channels: List<Channel>,
            mode: ChannelGroupMode = ChannelGroupMode.MERGED,
            sourceOrder: Map<Long, Int> = emptyMap()
        ): ChannelGroupIndex = when (mode) {
            ChannelGroupMode.MERGED -> buildMerged(channels, sourceOrder)
            ChannelGroupMode.SOURCE_ORDER -> buildBySourceOrder(channels, sourceOrder)
                .let { flat ->
                    // 列表序模式也保留分类栏：分类栏复用合并模式那套（同一份顺序），
                    // 只是「全部」按频道列表平铺，不按分类聚集
                    val tabs = buildMerged(channels, sourceOrder)
                    flat.copy(groups = tabs.groups, tabs = tabs.tabs, byGroup = tabs.byGroup)
                }
        }

        private fun buildMerged(
            channels: List<Channel>,
            sourceOrder: Map<Long, Int>
        ): ChannelGroupIndex {
            val buckets = LinkedHashMap<String, MutableList<Channel>>()
            // 分类栏的顺序照频道列表来：先按源顺序，再由每个源文件里分类出现的先后决定
            val perSourceGroups = LinkedHashMap<Long, MutableList<String>>()
            val firstIndexBySource = HashMap<Long, Int>()
            channels.forEachIndexed { index, channel ->
                firstIndexBySource.putIfAbsent(channel.sourceId, index)
                val group = channel.groupName?.trim().orEmpty()
                if (group.isEmpty()) return@forEachIndexed
                buckets.getOrPut(group) { ArrayList() }.add(channel)
                val groups = perSourceGroups.getOrPut(channel.sourceId) { ArrayList() }
                if (group !in groups) groups.add(group)
            }
            val rank = { id: Long -> sourceOrder[id] ?: (1_000 + (firstIndexBySource[id] ?: 0)) }
            val byListOrder = perSourceGroups.keys.sortedBy { rank(it) }
                .flatMap { perSourceGroups[it].orEmpty() }
                .distinct()
            // 沿用老规矩：源里真写了分组的排前面，按源名自动补出来的排后面
            val implicitGroups = byListOrder.filter { group ->
                buckets[group]?.firstOrNull()?.groupImplicit == true
            }
            val groupOrder = byListOrder.filterNot { it in implicitGroups } + implicitGroups
            // 组内按自然序排：CCTV1 / CCTV2 / CCTV10，而不是字典序
            val byGroup = buckets.mapValues { (_, list) ->
                list.sortedWith { a, b -> ChannelNameOrder.compare(a.name, b.name) }
            }
            // 「全部」也按这套分类顺序排，保证和分类栏从上到下一致，组内仍按自然序
            val groupRank = groupOrder.withIndex().associate { (i, group) -> group to i }
            val all = channels.sortedWith { a, b ->
                val ga = a.groupName?.trim().orEmpty()
                val gb = b.groupName?.trim().orEmpty()
                val ra = groupRank[ga] ?: Int.MAX_VALUE
                val rb = groupRank[gb] ?: Int.MAX_VALUE
                if (ra != rb) ra.compareTo(rb) else ChannelNameOrder.compare(a.name, b.name)
            }
            return ChannelGroupIndex(
                all = all,
                byGroup = byGroup,
                groups = groupOrder
            )
        }

        /**
         * 按频道列表顺序：不做任何分类归并，直接按「源顺序 → 源文件里频道的先后」平铺。
         */
        private fun buildBySourceOrder(
            channels: List<Channel>,
            sourceOrder: Map<Long, Int>
        ): ChannelGroupIndex {
            val position = channels.withIndex().associate { (i, c) -> c.id to i }
            val sorted = channels.sortedWith { a, b ->
                val ra = sourceOrder[a.sourceId] ?: Int.MAX_VALUE
                val rb = sourceOrder[b.sourceId] ?: Int.MAX_VALUE
                if (ra != rb) ra.compareTo(rb) else {
                    val oa = a.orderIndex
                    val ob = b.orderIndex
                    if (oa != ob) oa.compareTo(ob) else {
                        (position[a.id] ?: 0).compareTo(position[b.id] ?: 0)
                    }
                }
            }
            return ChannelGroupIndex(all = sorted, byGroup = emptyMap(), groups = emptyList())
        }
    }
}

private data class Filters(
    val query: String = "",
    val searchActive: Boolean = false,
    val tab: ChannelTab = ChannelTab.ALL,
    val group: String? = null
)

class ChannelViewModel(
    private val channelRepository: ChannelRepository,
    private val sourceRepository: SourceRepository,
    private val settings: SettingsDataStore,
    private val epgRepository: EpgRepository,
    private val localLogos: LocalLogoStore
) : ViewModel() {

    private val filters = MutableStateFlow(Filters())

    /**
     * 列表用哪份数据：合并分类模式同一频道只留一条（线路在播放页切换），
     * 频道列表序模式按源原样展开，重复频道各占一条。
     */
    private val displayChannels = combine(
        channelRepository.observeChannels(),
        channelRepository.observeChannelsUnmerged(),
        settings.appPreferences
    ) { merged, unmerged, prefs ->
        if (prefs.channelGroupMode == ChannelGroupMode.MERGED) merged else unmerged
    }

    private val rawData = combine(
        sourceRepository.observeSources(),
        displayChannels,
        settings.selectedSourceId,
        settings.appPreferences,
        localLogos.logos
    ) { sources, channels, selectedId, prefs, logos ->
        // 「当前源」以「默认源」为唯一准绳：配置页点星标即改 isDefault，
        // 这里优先读它，避免历史遗留的 selectedSourceId 把列表钉在旧源上。
        val selected = sources.firstOrNull { it.isDefault && it.enabled }
            ?: sources.firstOrNull { it.isDefault }
            ?: sources.firstOrNull { it.id == selectedId }
            ?: sources.firstOrNull { it.enabled }
            ?: sources.firstOrNull()
        // 多个节目源可以同时启用：启用中的源下的频道全部合并展示，
        // 没勾「启用」的源只是暂不显示，数据仍保留
        val enabledIds = sources.filter { it.enabled }.map { it.id }.toSet()
        val sourceChannels = channels.filter { channel -> channel.sourceId in enabledIds }
        RawData(
            sources = sources,
            channels = channels,
            selectedSource = selected,
            sort = prefs.channelSort,
            layout = prefs.channelLayout,
            groupMode = prefs.channelGroupMode,
            groupIndex = ChannelGroupIndex.build(
                channels = sourceChannels,
                mode = prefs.channelGroupMode,
                sourceOrder = sources.filter { it.enabled }
                    .mapIndexed { index, source -> source.id to index }
                    .toMap()
            ),
            localLogos = logos
        )
    }

    private val favorites = channelRepository.observeFavorites()
    private val recent = channelRepository.observeRecent(30)

    private val epgProgramsByChannel = MutableStateFlow<Map<Long, List<EpgProgram>>>(emptyMap())
    private val nowTick = MutableStateFlow(System.currentTimeMillis())
    private var epgJob: Job? = null
    private var lastEpgKey: String? = null

    init {
        // 每分钟刷新一次“正在播出”，跨过整点/半点时卡片会自动切换节目
        viewModelScope.launch {
            while (true) {
                delay(60_000L)
                nowTick.value = System.currentTimeMillis()
            }
        }
        // 恢复上次选中的分组（进入 App 即定位到该分组，无需手动滑到 Tab 末尾）
        viewModelScope.launch {
            settings.selectedChannelGroup.collect { group ->
                if (filters.value.group != group) {
                    filters.value = filters.value.copy(group = group)
                }
            }
        }
        viewModelScope.launch {
            rawData.collect { raw ->
                val list = raw.channels
                val key = list.joinToString(",") { it.id.toString() }
                if (key == lastEpgKey) return@collect
                lastEpgKey = key
                loadEpg(list)
            }
        }
    }

    /** 拉取当前源下每个频道的节目单（跨源缓存 EPG 源 id，避免重复查库） */
    private fun loadEpg(channels: List<Channel>) {
        epgJob?.cancel()
        epgJob = viewModelScope.launch {
            val map = withContext(Dispatchers.IO) {
                val now = System.currentTimeMillis()
                val sourceCache = HashMap<Long, List<Long>>()
                val result = HashMap<Long, List<EpgProgram>>()
                channels.forEach { channel ->
                    val epgSourceIds = if (sourceCache.containsKey(channel.sourceId)) {
                        @Suppress("UNCHECKED_CAST")
                        sourceCache[channel.sourceId] as? List<Long> ?: emptyList()
                    } else {
                        // 库或配置异常时不能让它冒到协程外，否则首页一加载频道就闪退
                        runCatching { epgRepository.resolveEpgSourceIds(channel.sourceId) }
                            .getOrDefault(emptyList())
                            .also { sourceCache[channel.sourceId] = it }
                    }
                    // 多个节目单源都参与：哪个源真能给出节目就用哪个
                    for (epgSourceId in epgSourceIds) {
                        val epgChannelId = channel.epgChannelId?.takeIf { it.isNotBlank() }
                            ?: runCatching {
                                epgRepository.ensureMappedFor(
                                    epgSourceId = epgSourceId,
                                    channelId = channel.id,
                                    name = channel.name,
                                    tvgId = channel.tvgId,
                                    tvgName = channel.tvgName,
                                    epgChannelId = channel.epgChannelId
                                )
                            }.getOrNull() ?: continue
                        val programs = runCatching {
                            epgRepository.programsForChannel(epgSourceId, epgChannelId, now, 8)
                        }.getOrNull()
                        if (!programs.isNullOrEmpty()) {
                            result[channel.id] = programs
                            break
                        }
                    }
                }
                result
            }
            epgProgramsByChannel.value = map
        }
    }

    private val epgState = combine(epgProgramsByChannel, nowTick) { programs, now -> programs to now }

    val uiState: StateFlow<ChannelUiState> = combine(
        rawData, filters, favorites, recent, epgState
    ) { raw, filter, favoriteList, recentList, epg ->
        val sourceChannels = raw.groupIndex.all
        val groups = raw.groupIndex.groups
        val groupTabs = raw.groupIndex.tabs

        // 分组可能因换源而不复存在：此时回退到「全部」，避免进来是空列表
        val activeGroup = filter.group?.takeIf { raw.groupIndex.byGroup.containsKey(it) }

        // 选中具体分组时直接取该分组的桶；"全部"（group == null）取完整列表
        val bucket = activeGroup?.let { raw.groupIndex.byGroup[it] } ?: sourceChannels

        val needScan = filter.query.isNotBlank() || filter.tab != ChannelTab.ALL
        val filtered = if (!needScan) {
            bucket
        } else bucket.filter { channel ->
                val matchesTab = when (filter.tab) {
                    ChannelTab.FAVORITE -> channel.isFavorite
                    ChannelTab.RECENT -> recentList.any { record ->
                        record.channelId == channel.id ||
                            record.channelId in channel.lines.map { it.channelId } ||
                            // 同名合并后代表 id 可能来自另一个源，按名称兜底匹配
                            normalizeChannelName(record.channelName) ==
                            normalizeChannelName(channel.name)
                    }
                    ChannelTab.ALL -> true
                }
                val matchesGroup = activeGroup == null ||
                    ChannelGroupIndex.keyOf(channel, raw.groupMode) == activeGroup
                val matchesQuery = filter.query.isBlank() ||
                    channel.name.contains(filter.query, ignoreCase = true) ||
                    (channel.groupName?.contains(filter.query, ignoreCase = true) == true)
                matchesTab && matchesGroup && matchesQuery
            }

        val sorted = when (raw.sort) {
            ChannelSort.NAME -> filtered.sortedWith { a, b -> ChannelNameOrder.compare(a.name, b.name) }
            ChannelSort.GROUP -> filtered.sortedWith { a, b ->
                val ga = a.groupName.orEmpty()
                val gb = b.groupName.orEmpty()
                if (ga != gb) ga.compareTo(gb) else ChannelNameOrder.compare(a.name, b.name)
            }
            ChannelSort.RECENT -> filtered.sortedByDescending { channel ->
                recentList.firstOrNull { it.channelId == channel.id }?.lastWatchedAt ?: 0L
            }
            ChannelSort.DEFAULT -> filtered
        }

        val now = epg.second
        val epgNow = epg.first.mapValues { (_, programs) ->
            programs.firstOrNull { it.startTime <= now && it.endTime > now }
        }

        ChannelUiState(
            sources = raw.sources,
            selectedSource = raw.selectedSource,
            channels = sourceChannels,
            visibleChannels = sorted,
            groups = groups,
            groupTabs = groupTabs,
            groupMode = raw.groupMode,
            favorites = favoriteList,
            recent = recentList,
            query = filter.query,
            searchActive = filter.searchActive,
            tab = filter.tab,
            selectedGroup = activeGroup,
            sort = raw.sort,
            layout = raw.layout,
            isLoading = false,
            epgNow = epgNow,
            localLogos = raw.localLogos
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = ChannelUiState()
    )

    fun onQueryChange(value: String) {
        filters.value = filters.value.copy(query = value)
    }

    fun toggleSearch() {
        val current = filters.value
        filters.value = current.copy(
            searchActive = !current.searchActive,
            query = if (current.searchActive) "" else current.query
        )
    }

    fun onTabChange(tab: ChannelTab) {
        filters.value = filters.value.copy(tab = tab, group = null)
    }

    /**
     * 分组 Tab 点击："全部" 传 null（渲染完整列表），具体分组传分组名。
     * 选中结果同时写入 DataStore，下次进入 App 自动定位到该分组。
     */
    /** 频道页顶部切换分类方式：合并同名分类 / 按源内分类顺序 */
    fun setGroupMode(mode: ChannelGroupMode) {
        if (filters.value.group != null) filters.value = filters.value.copy(group = null)
        viewModelScope.launch { settings.setChannelGroupMode(mode) }
    }

    fun onGroupSelect(group: String?) {
        filters.value = filters.value.copy(group = group)
        viewModelScope.launch { settings.setSelectedChannelGroup(group) }
    }

    fun onSortChange(sort: ChannelSort) {
        viewModelScope.launch { settings.setChannelSort(sort) }
    }

    fun onSourceSelect(sourceId: Long) {
        viewModelScope.launch { settings.setSelectedSourceId(sourceId) }
    }

    fun toggleFavorite(channelId: Long) {
        viewModelScope.launch { channelRepository.toggleFavorite(channelId) }
    }

    fun onChannelOpened(channel: Channel) {
        viewModelScope.launch {
            channelRepository.recordPlayback(channel, 0)
            // 记录频道使用的 EPG 源，播放器页可直接使用
            epgRepository.resolveEpgSourceId(channel.sourceId)
        }
    }

    private data class RawData(
        val sources: List<LiveSource>,
        val channels: List<Channel>,
        val selectedSource: LiveSource?,
        val sort: ChannelSort,
        val layout: ChannelLayout,
        val groupMode: ChannelGroupMode,
        val groupIndex: ChannelGroupIndex,
        val localLogos: Map<String, String>
    )
}
