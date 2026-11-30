package com.iptv.player.domain.repository

import com.iptv.player.domain.model.Channel
import com.iptv.player.domain.model.ChannelGroup
import com.iptv.player.domain.model.EpgChannel
import com.iptv.player.domain.model.EpgProgram
import com.iptv.player.domain.model.EpgSource
import com.iptv.player.domain.model.FavoriteItem
import com.iptv.player.domain.model.LiveSource
import com.iptv.player.domain.model.PlaybackRecord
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

    suspend fun importFromText(name: String, content: String): ImportResult
    suspend fun importFromFile(name: String, fileName: String, content: String): ImportResult
    suspend fun importFromUrl(
        name: String,
        url: String,
        connectTimeoutMs: Int = 8000,
        readTimeoutMs: Int = 8000
    ): ImportResult

    /** 使用已经下载好的内容导入网络源，避免重复下载 */
    suspend fun importFromUrlWithContent(
        name: String,
        url: String,
        content: String
    ): ImportResult

    suspend fun refreshSource(
        id: Long,
        connectTimeoutMs: Int = 15_000,
        readTimeoutMs: Int = 30_000
    ): ImportResult

    suspend fun rename(id: Long, name: String)
    suspend fun delete(id: Long)
    suspend fun setDefault(id: Long)
    suspend fun setEnabled(id: Long, enabled: Boolean)
    suspend fun setEpgSource(sourceId: Long, epgSourceId: Long?)
}

interface ChannelRepository {
    /** 所有已启用节目源下的频道，已合并分组名 */
    fun observeChannels(): Flow<List<Channel>>
    fun observeChannelsBySource(sourceId: Long): Flow<List<Channel>>
    fun observeGroups(): Flow<List<ChannelGroup>>
    fun observeFavorites(): Flow<List<FavoriteItem>>
    fun observeRecent(limit: Int = 20): Flow<List<PlaybackRecord>>
    fun observeIsFavorite(channelId: Long): Flow<Boolean>
    fun observeChannelCount(): Flow<Int>
    fun observeFavoriteCount(): Flow<Int>
    fun observeHistoryCount(): Flow<Int>

    suspend fun getChannel(id: Long): Channel?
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

    suspend fun addSource(
        name: String,
        url: String,
        connectTimeoutMs: Int = 15_000,
        readTimeoutMs: Int = 30_000
    ): ImportResult

    suspend fun updateSource(id: Long, name: String, url: String)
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
}
