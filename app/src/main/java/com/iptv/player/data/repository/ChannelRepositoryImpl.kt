package com.iptv.player.data.repository

import androidx.room.withTransaction
import com.iptv.player.data.local.IptvDatabase
import com.iptv.player.data.local.entity.FavoriteEntity
import com.iptv.player.data.local.entity.PlaybackHistoryEntity
import com.iptv.player.domain.model.Channel
import com.iptv.player.domain.model.ChannelGroup
import com.iptv.player.domain.model.FavoriteItem
import com.iptv.player.domain.model.PlaybackRecord
import com.iptv.player.domain.repository.ChannelRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map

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
    ): List<Channel> = channels
        .filter { it.sourceId in enabledSourceIds }
        .map { entity ->
            entity.toDomain(
                groupName = entity.groupId?.let { groupNames[it] },
                sourceName = sourceNames[entity.sourceId] ?: ""
            )
        }

    override fun observeChannels(): Flow<List<Channel>> = combine(
        sourceDao.observeAll(),
        channelDao.observeAll(),
        groupDao.observeAll()
    ) { sources, channels, groups ->
        buildChannels(
            enabledSourceIds = sources.filter { it.enabled }.map { it.id }.toSet(),
            sourceNames = sources.associate { it.id to it.name },
            groupNames = groups.associate { it.id to it.name },
            channels = channels
        )
    }

    override fun observeChannelsBySource(sourceId: Long): Flow<List<Channel>> = combine(
        channelDao.observeBySource(sourceId),
        groupDao.observeBySource(sourceId)
    ) { channels, groups ->
        val groupNames = groups.associate { it.id to it.name }
        channels.map { it.toDomain(groupNames[it.groupId]) }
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
        channelDao.observeAll()
    ) { favorites, channels ->
        val channelMap = channels.associateBy { it.id }
        favorites.map { favorite ->
            FavoriteItem(
                channelId = favorite.channelId,
                addedAt = favorite.addedAt,
                channel = channelMap[favorite.channelId]?.toDomain(groupName = null)
            )
        }
    }

    override fun observeRecent(limit: Int): Flow<List<PlaybackRecord>> =
        historyDao.observeRecent(limit).map { list -> list.map { it.toDomain() } }

    override fun observeIsFavorite(channelId: Long): Flow<Boolean> =
        favoriteDao.observeIsFavorite(channelId).map { it > 0 }

    override fun observeChannelCount(): Flow<Int> = channelDao.observeChannelCount()

    override fun observeFavoriteCount(): Flow<Int> = favoriteDao.observeCount()

    override fun observeHistoryCount(): Flow<Int> = historyDao.observeCount()

    override suspend fun getChannel(id: Long): Channel? {
        val entity = channelDao.getById(id) ?: return null
        val groupName = entity.groupId?.let { groupDao.getById(it)?.name }
        val sourceName = sourceDao.getById(entity.sourceId)?.name ?: ""
        return entity.toDomain(groupName = groupName, sourceName = sourceName)
    }

    override suspend fun toggleFavorite(channelId: Long) {
        db.withTransaction {
            val isFavorite = favoriteDao.isFavorite(channelId) > 0
            if (isFavorite) {
                favoriteDao.deleteByChannel(channelId)
                channelDao.setFavorite(channelId, false)
            } else {
                favoriteDao.insert(FavoriteEntity(channelId = channelId))
                channelDao.setFavorite(channelId, true)
            }
        }
    }

    override suspend fun removeFavorite(channelId: Long) {
        db.withTransaction {
            favoriteDao.deleteByChannel(channelId)
            channelDao.setFavorite(channelId, false)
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
