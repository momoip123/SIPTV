package com.iptv.player.data.repository

import androidx.room.withTransaction
import com.iptv.player.data.local.IptvDatabase
import com.iptv.player.data.local.entity.FavoriteEntity
import com.iptv.player.data.local.entity.PlaybackHistoryEntity
import com.iptv.player.domain.model.Channel
import com.iptv.player.domain.model.ChannelLine
import com.iptv.player.domain.model.ChannelGroup
import com.iptv.player.domain.model.FavoriteItem
import com.iptv.player.domain.model.PlaybackRecord
import com.iptv.player.domain.repository.ChannelRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import java.util.Locale

class ChannelRepositoryImpl(private val db: IptvDatabase) : ChannelRepository {

    private val sourceDao get() = db.liveSourceDao()
    private val channelDao get() = db.channelDao()
    private val groupDao get() = db.channelGroupDao()
    private val favoriteDao get() = db.favoriteDao()
    private val historyDao get() = db.playbackHistoryDao()

    private fun buildChannels(
        enabledSourceIds: Set<Long>,
        sourceNames: Map<Long, String>,
        groupNames: Map<Long, String>,
        channels: List<com.iptv.player.data.local.entity.ChannelEntity>
    ): List<Channel> = mergeChannels(
        channels
            .filter { it.sourceId in enabledSourceIds }
            .map { entity ->
                entity.toDomain(
                    groupName = entity.groupId?.let { groupNames[it] },
                    sourceName = sourceNames[entity.sourceId] ?: ""
                )
            }
    )


    override fun observeChannels(): Flow<List<Channel>> = combine(
        sourceDao.observeAll(),
        channelDao.observeAll(),
        groupDao.observeAll()
    ) { sources, channels, groups ->
        buildChannels(
            // 收音机源只进「收音机」页，不混进电视频道列表
            enabledSourceIds = sources
                .filter { it.enabled && it.type != com.iptv.player.domain.model.SourceType.RADIO.name }
                .map { it.id }
                .toSet(),
            sourceNames = sources.associate { it.id to it.name },
            groupNames = groups.associate { it.id to it.name },
            channels = channels
        )
    }

    override fun observeChannelsByType(
        type: com.iptv.player.domain.model.SourceType
    ): Flow<List<Channel>> = combine(
        sourceDao.observeAll(),
        channelDao.observeAll(),
        groupDao.observeAll()
    ) { sources, channels, groups ->
        buildChannels(
            enabledSourceIds = sources
                .filter { it.enabled && it.type == type.name }
                .map { it.id }
                .toSet(),
            sourceNames = sources.associate { it.id to it.name },
            groupNames = groups.associate { it.id to it.name },
            channels = channels
        )
    }

    override fun observeChannelsBySource(sourceId: Long): Flow<List<Channel>> = combine(
        channelDao.observeBySource(sourceId),
        groupDao.observeBySource(sourceId),
        sourceDao.observeAll()
    ) { channels, groups, sources ->
        val groupNames = groups.associate { it.id to it.name }
        val sourceName = sources.firstOrNull { it.id == sourceId }?.name ?: ""
        mergeChannels(
            channels.map { it.toDomain(groupNames[it.groupId], sourceName) }
        )
    }

    override fun observeGroups(): Flow<List<ChannelGroup>> = combine(
        sourceDao.observeAll(),
        groupDao.observeAll()
    ) { sources, groups ->
        val enabledSourceIds = sources.filter { it.enabled }.map { it.id }.toSet()
        groups.filter { it.sourceId in enabledSourceIds }.map { it.toDomain() }
    }

    override fun observeFavorites(): Flow<List<FavoriteItem>> = combine(
        favoriteDao.observeAll(),
        channelDao.observeAll(),
        groupDao.observeAll()
    ) { favorites, channels, groups ->
        val groupNames = groups.associate { it.id to it.name }
        val merged = mergeChannels(channels.map { it.toDomain(groupNames[it.groupId]) })
        favorites.mapNotNull { favorite ->
            val channel = merged.firstOrNull { mergedChannel ->
                mergedChannel.id == favorite.channelId ||
                    mergedChannel.lines.any { it.channelId == favorite.channelId }
            }
            channel?.let {
                FavoriteItem(
                    channelId = it.id,
                    addedAt = favorite.addedAt,
                    channel = it
                )
            }
        }.distinctBy { it.channelId }
    }

    override fun observeRecent(limit: Int): Flow<List<PlaybackRecord>> =
        historyDao.observeRecent(limit).map { list -> list.map { it.toDomain() } }

    override fun observeIsFavorite(channelId: Long): Flow<Boolean> =
        favoriteDao.observeIsFavorite(channelId).map { it > 0 }

    override fun observeChannelCount(): Flow<Int> = channelDao.observeChannelCount()

    override fun observeFavoriteCount(): Flow<Int> = favoriteDao.observeCount()

    override fun observeHistoryCount(): Flow<Int> = historyDao.observeCount()

    override suspend fun findChannelByName(sourceId: Long, name: String): Channel? {
        val target = normalizeChannelName(name)
        if (target.isEmpty()) return null
        val list = channelDao.getBySource(sourceId)
        val hit = list.firstOrNull { normalizeChannelName(it.name) == target } ?: return null
        return getChannel(hit.id)
    }

    override suspend fun getChannel(id: Long): Channel? {
        val entity = channelDao.getById(id) ?: return null
        val groupName = entity.groupId?.let { groupDao.getById(it)?.name }
        val sourceName = sourceDao.getById(entity.sourceId)?.name ?: ""
        val siblings = channelDao.getBySource(entity.sourceId)
            .filter { normalizeChannelName(it.name) == normalizeChannelName(entity.name) }
        val lines = siblings.map { sibling ->
            ChannelLine(
                channelId = sibling.id,
                url = sibling.streamUrl,
                sourceId = sibling.sourceId,
                sourceName = sourceName,
                catchup = sibling.catchup,
                catchupSource = sibling.catchupSource,
                catchupDays = sibling.catchupDays
            )
        }
        return entity.toDomain(groupName = groupName, sourceName = sourceName).copy(
            isFavorite = siblings.any { it.isFavorite },
            lines = lines.ifEmpty {
                listOf(ChannelLine(entity.id, entity.streamUrl, entity.sourceId, sourceName))
            }
        )
    }

    override suspend fun toggleFavorite(channelId: Long) {
        db.withTransaction {
            val entity = channelDao.getById(channelId) ?: return@withTransaction
            val siblings = channelDao.getBySource(entity.sourceId)
                .filter { normalizeChannelName(it.name) == normalizeChannelName(entity.name) }
            val ids = siblings.map { it.id }.ifEmpty { listOf(channelId) }
            val isFavorite = ids.any { favoriteDao.isFavorite(it) > 0 }
            ids.forEach { id ->
                if (isFavorite) {
                    favoriteDao.deleteByChannel(id)
                    channelDao.setFavorite(id, false)
                } else {
                    favoriteDao.insert(FavoriteEntity(channelId = id))
                    channelDao.setFavorite(id, true)
                }
            }
        }
    }

    override suspend fun removeFavorite(channelId: Long) {
        db.withTransaction {
            val entity = channelDao.getById(channelId)
            val ids = entity?.let { target ->
                channelDao.getBySource(target.sourceId)
                    .filter { normalizeChannelName(it.name) == normalizeChannelName(target.name) }
                    .map { it.id }
            }.orEmpty().ifEmpty { listOf(channelId) }
            ids.forEach { id ->
                favoriteDao.deleteByChannel(id)
                channelDao.setFavorite(id, false)
            }
        }
    }

    override suspend fun recordPlayback(channel: Channel, watchDurationMs: Long) {
        val now = System.currentTimeMillis()
        db.withTransaction {
            val existing = historyDao.findByChannel(channel.id)
            if (existing == null) {
                historyDao.insert(
                    PlaybackHistoryEntity(
                        channelId = channel.id,
                        channelName = channel.name,
                        channelLogo = channel.logoUrl,
                        sourceId = channel.sourceId,
                        lastWatchedAt = now,
                        watchDurationMs = watchDurationMs,
                        playCount = 1
                    )
                )
            } else {
                historyDao.touch(channel.id, now, existing.watchDurationMs + watchDurationMs)
            }
            db.appSettingsDao().put(
                com.iptv.player.data.local.entity.AppSettingsEntity(
                    key = KEY_LAST_CHANNEL,
                    value = channel.id.toString()
                )
            )
        }
    }

    override suspend fun setEpgChannelId(channelId: Long, epgChannelId: String?) {
        channelDao.setEpgChannelId(channelId, epgChannelId)
    }

    override suspend fun lastWatchedChannel(): Channel? {
        val record = historyDao.findLastWatched() ?: return null
        return getChannel(record.channelId)
    }

    override suspend fun clearHistory() {
        historyDao.deleteAll()
    }

    companion object {
        const val KEY_LAST_CHANNEL = "last_watched_channel_id"
    }
}


/** 同一节目源内频道名相同的多条记录合并为一个频道，地址保留为可切换线路。 */
internal fun mergeChannels(channels: List<Channel>): List<Channel> {
    val buckets = LinkedHashMap<String, MutableList<Channel>>()
    channels.forEach { channel ->
        buckets.getOrPut(channelKey(channel)) { mutableListOf() }.add(channel)
    }
    return buckets.values.map { group ->
        val first = group.first()
        first.copy(
            isFavorite = group.any { it.isFavorite },
            lines = group.map { line ->
                ChannelLine(
                    channelId = line.id,
                    url = line.streamUrl,
                    sourceId = line.sourceId,
                    sourceName = line.sourceName,
                    catchup = line.catchup,
                    catchupSource = line.catchupSource,
                    catchupDays = line.catchupDays
                )
            }
        )
    }
}

private fun channelKey(channel: Channel): String =
    "${channel.sourceId}|${normalizeChannelName(channel.name)}"

internal fun normalizeChannelName(name: String): String =
    name.trim().replace(Regex("\\s+"), " ").lowercase(Locale.ROOT)
