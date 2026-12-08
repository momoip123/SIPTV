package com.iptv.player.domain.repository

import com.iptv.player.domain.model.Channel
import com.iptv.player.domain.model.ChannelGroup
import com.iptv.player.domain.model.EpgChannel
import com.iptv.player.domain.model.EpgProgram
import com.iptv.player.domain.model.EpgSource
import com.iptv.player.domain.model.FavoriteItem
import com.iptv.player.domain.model.LiveSource
import com.iptv.player.domain.model.PlaybackRecord
import com.iptv.player.domain.model.SourceType
import kotlinx.coroutines.flow.Flow

/** 导入结果 */
sealed interface ImportResult {
    data class Success(
        val sourceId: Long,
        val channelCount: Int,
        val groupCount: Int
    ) : ImportResult

    data object Duplicate : ImportResult

    data class Failure(val message: String) : ImportResult
}

interface SourceRepository {
    fun observeSources(): Flow<List<LiveSource>>
    fun observeEnabledSources(): Flow<List<LiveSource>>
    suspend fun getSource(id: Long): LiveSource?
    suspend fun getDefaultSource(): LiveSource?

    /** 按传入顺序持久化配置页卡片排序 */
    suspend fun reorderSources(orderedIds: List<Long>)

    suspend fun importFromText(
        name: String,
        content: String,
        type: SourceType = SourceType.TEXT
    ): ImportResult

    suspend fun importFromFile(
        name: String,
        fileName: String,
        content: String,
        type: SourceType = SourceType.LOCAL_FILE
    ): ImportResult
    suspend fun importFromUrl(
        name: String,
        url: String,
        connectTimeoutMs: Int = 8000,
        readTimeoutMs: Int = 8000,
        userAgent: String? = null,
        type: SourceType = SourceType.URL
    ): ImportResult

    /** 使用已经下载好的内容导入网络源，避免重复下载 */
    suspend fun importFromUrlWithContent(
        name: String,
        url: String,
        content: String,
        userAgent: String? = null,
        type: SourceType = SourceType.URL
    ): ImportResult

    suspend fun refreshSource(
        id: Long,
        connectTimeoutMs: Int = 15_000,
        readTimeoutMs: Int = 30_000
    ): ImportResult

    /**
     * 「自动更新 M3U」源专用刷新：重新下载列表，按频道名把地址替换成新的，
     * 频道 id 保持不变，所以收藏、历史、EPG 映射都不会丢。
     */
    suspend fun refreshAutoSource(
        id: Long,
        connectTimeoutMs: Int = 10_000,
        readTimeoutMs: Int = 15_000
    ): ImportResult

    /**
     * 编辑已导入的节目源：改名称，并按类型可改链接 / 文本内容。
     * [url] 仅对网络源生效；[content] 为 null 表示沿用原有内容。
     */
    suspend fun updateSource(
        id: Long,
        name: String,
        url: String? = null,
        content: String? = null,
        fileName: String? = null
    ): ImportResult

    /** 读取已保存的原始内容（文本导入 / 本地导入 / 网络源下载内容），用于编辑框回显 */
    suspend fun getSourceContent(id: Long): String?

    /**
     * 新增一个「网页频道」：页面地址直接作为频道地址，播放时交给 WebView 打开并接管画面。
     * 返回新建的直播源 id。
     */
    suspend fun addWebChannel(name: String, url: String): Long

    suspend fun rename(id: Long, name: String)
    suspend fun delete(id: Long)
    suspend fun setDefault(id: Long)
    suspend fun setEnabled(id: Long, enabled: Boolean)
    suspend fun setEpgSource(sourceId: Long, epgSourceId: Long?)
}

interface ChannelRepository {
    /** 所有已启用节目源下的频道，已合并分组名 */
    fun observeChannels(): Flow<List<Channel>>

    /** 不合并重复频道：同一频道在每个源里各占一条，列表页用这份数据 */
    fun observeChannelsUnmerged(): Flow<List<Channel>>
    fun observeChannelsBySource(sourceId: Long): Flow<List<Channel>>

    /** 只看某一类节目源下的频道（收音机页用） */
    fun observeChannelsByType(type: SourceType): Flow<List<Channel>>
    fun observeGroups(): Flow<List<ChannelGroup>>
    fun observeFavorites(): Flow<List<FavoriteItem>>
    fun observeRecent(limit: Int = 20): Flow<List<PlaybackRecord>>
    fun observeIsFavorite(channelId: Long): Flow<Boolean>
    fun observeChannelCount(): Flow<Int>
    fun observeFavoriteCount(): Flow<Int>
    fun observeHistoryCount(): Flow<Int>

    suspend fun getChannel(id: Long): Channel?

    /** 在同一节目源里按频道名找回最新的一条（自动更新 M3U 自愈用） */
    suspend fun findChannelByName(sourceId: Long, name: String): Channel?
    suspend fun toggleFavorite(channelId: Long)
    suspend fun removeFavorite(channelId: Long)
    suspend fun recordPlayback(channel: Channel, watchDurationMs: Long)
    suspend fun setEpgChannelId(channelId: Long, epgChannelId: String?)
    suspend fun lastWatchedChannel(): Channel?
    suspend fun clearHistory()
}

interface EpgRepository {
    fun observeSources(): Flow<List<EpgSource>>
    fun observePrograms(epgSourceId: Long, channelId: String, fromTime: Long = 0L): Flow<List<EpgProgram>>
    fun observeEpgChannels(epgSourceId: Long): Flow<List<EpgChannel>>

    /**
     * 新增 EPG 源。
     *
     * 源会先落库（配置页立即显示这张卡片），随后下载解析；
     * [onProgress] 回传 (源 id, 进度百分比 0..100)，用于行内展示“加载到多少”。
     */
    suspend fun addSource(
        name: String,
        url: String,
        connectTimeoutMs: Int = 15_000,
        readTimeoutMs: Int = 30_000,
        onProgress: (sourceId: Long, percent: Int) -> Unit = { _, _ -> }
    ): ImportResult

    suspend fun updateSource(id: Long, name: String, url: String)

    /** 按传入顺序持久化配置页节目单卡片排序 */
    suspend fun reorderSources(orderedIds: List<Long>)
    suspend fun deleteSource(id: Long)
    suspend fun setDefault(id: Long)
    suspend fun setEnabled(id: Long, enabled: Boolean)
    suspend fun refreshSource(
        id: Long,
        connectTimeoutMs: Int = 15_000,
        readTimeoutMs: Int = 30_000
    ): ImportResult

    suspend fun programsForChannel(
        epgSourceId: Long,
        channelId: String,
        fromTime: Long,
        limit: Int = 30
    ): List<EpgProgram>

    /** 找到频道当前使用的 EPG 源：节目源配置的 EPG 源优先，否则使用默认 EPG 源 */
    suspend fun resolveEpgSourceId(sourceId: Long): Long?

    /**
     * 这个直播源可用的全部 EPG 源，按优先级排好：
     * 绑定了某个 EPG 源就只用它；没绑定则返回所有启用中的 EPG 源，
     * 由调用方逐个尝试，哪个有节目就用哪个（多个节目单源可以同时生效）。
     */
    suspend fun resolveEpgSourceIds(sourceId: Long): List<Long>

    /** 在指定的 EPG 源里为频道匹配节目单频道 id（不跨源），返回命中的 channelId */
    suspend fun ensureMappedFor(
        epgSourceId: Long,
        channelId: Long,
        name: String,
        tvgId: String?,
        tvgName: String?,
        epgChannelId: String?
    ): String?

    /**
     * 为某个直播源下所有尚未映射的频道自动匹配 EPG 频道。
     * 只填充 `epg_channel_id` 为空的频道，不会覆盖用户手动指定的映射。
     * @return 本次新增映射的频道数量
     */
    suspend fun autoMapChannels(sourceId: Long): Int

    /**
     * 播放前兜底：确保该频道能拿到一个确实有节目数据的 EPG 频道 ID。
     * 已有映射但对应频道没有任何节目时，会重新按名称匹配；匹配成功则写回数据库。
     * 都失败时返回原映射（可能仍无节目）或 null。
     */
    suspend fun ensureMapped(
        sourceId: Long,
        channelId: Long,
        name: String,
        tvgId: String?,
        tvgName: String?,
        epgChannelId: String?
    ): String?
}
