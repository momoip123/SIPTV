package com.iptv.player.data.repository

import androidx.room.withTransaction
import com.iptv.player.data.local.IptvDatabase
import com.iptv.player.core.util.ChannelGroupGuesser
import com.iptv.player.data.local.entity.ChannelEntity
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
        channels: List<com.iptv.player.data.local.entity.ChannelEntity>,
        expandLines: Boolean = false
    ): List<Channel> = mergeChannels(
        channels
            .filter { it.sourceId in enabledSourceIds }
            .map { entity ->
                entity.toDomain(
                    groupName = entity.groupId?.let { groupNames[it] },
                    sourceName = sourceNames[entity.sourceId] ?: ""
                )
            },
        expandLines = expandLines
    )


    override fun observeChannels(): Flow<List<Channel>> = observeChannelsInternal()

    override fun observeChannelsUnmerged(): Flow<List<Channel>> =
        observeChannelsInternal(expandLines = true)

    private fun observeChannelsInternal(expandLines: Boolean = false): Flow<List<Channel>> = combine(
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
            channels = channels,
            expandLines = expandLines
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
        val sources = sourceDao.getAllOnce()
        val sourceNames = sources.associate { it.id to it.name }
        val enabledIds = sources.filter { it.enabled }.map { it.id }.toSet()
        val sourceName = sourceNames[entity.sourceId] ?: ""
        // 同名频道可能分散在多个源：线路列表要跨源收集，播放页才能在「线路」里
        // 切换不同源的地址；父级未启用（这里只拿启用的）先兜底全量。
        val all = channelDao.getAllOnce().filter { it.sourceId in enabledIds }.ifEmpty {
            channelDao.getBySource(entity.sourceId)
        }
        val siblings = all.filter { candidate -> isSameChannel(entity, candidate) }
        val lines = siblings.map { sibling ->
            ChannelLine(
                channelId = sibling.id,
                url = sibling.streamUrl,
                sourceId = sibling.sourceId,
                sourceName = sourceNames[sibling.sourceId] ?: "",
                catchup = sibling.catchup,
                catchupSource = sibling.catchupSource,
                catchupDays = sibling.catchupDays
            )
        }.distinctBy { it.url }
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
            val ids = siblingIds(entity)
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
            val ids = entity?.let { siblingIds(it) }.orEmpty().ifEmpty { listOf(channelId) }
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

    /** 同一频道的全部记录 id（跨源，规则同 [mergeChannels]），收藏状态要一起同步。 */
    private suspend fun siblingIds(entity: ChannelEntity): List<Long> {
        val enabledIds = sourceDao.getAllOnce().filter { it.enabled }.map { it.id }.toSet()
        val all = channelDao.getAllOnce().filter { it.sourceId in enabledIds }.ifEmpty {
            channelDao.getBySource(entity.sourceId)
        }
        return all.filter { candidate -> isSameChannel(entity, candidate) }.map { it.id }
    }

    companion object {
        const val KEY_LAST_CHANNEL = "last_watched_channel_id"
    }
}


/**
 * 把同一个频道的多条记录合并成一条列表项，地址保留在 [Channel.lines] 里供播放页切换线路。
 *
 * 合并范围不只限单个节目源：同一个频道在多个源里都有时也合并成一条，
 * 用户只需在频道列表看到一个「CCTV1」，进播放页点「线路」即可换源播放。
 *
 * 判定规则：
 * 1. 两个频道都带 tvg-id 时，以 tvg-id 相同作为同一频道；tvg-id 不同则即便同名也不合并，
 *    避免把不同电视台（例如各源都叫「综合」）错误地拼在一起；
 * 2. 任一方没有 tvg-id 时，退化为按频道名匹配（忽略大小写与多余空格）。
 */
internal fun mergeChannels(channels: List<Channel>, expandLines: Boolean = false): List<Channel> {
    class Bucket(val rep: Channel) {
        val members = mutableListOf<Channel>()
    }

    val buckets = ArrayList<Bucket>()
    val byTvg = HashMap<String, Bucket>()
    val byName = HashMap<String, Bucket>()

    for (channel in channels) {
        val tvg = normalizeTvgId(channel.tvgId)
        val name = normalizeChannelName(channel.name)

        var bucket: Bucket? = tvg?.let { byTvg[it] }
        if (bucket == null) {
            val candidate = byName[name]
            if (candidate != null) {
                val otherTvg = normalizeTvgId(candidate.rep.tvgId)
                if (tvg == null || otherTvg == null || tvg == otherTvg) bucket = candidate
            }
        }
        if (bucket == null) {
            bucket = Bucket(channel)
            buckets += bucket
            if (byName[name] == null) byName[name] = bucket
        }
        bucket.members += channel
        if (tvg != null && byTvg[tvg] == null) byTvg[tvg] = bucket
    }

    val mergedList = buckets.map { bucket ->
        val first = bucket.rep
        // 同一个频道在不同源里可能只有一部分写了分组：合并后沿用第一个有分组的名字，
        // 否则会把本来归在「央视」「卫视」里的频道降级成无分组。
        // 这条规则同时覆盖「无分组频道并入同名带分组频道」的场景——只要两边名字对得上，
        // 就会并进同一个 bucket，分组跟着带分组的那个走。
        val grouped = bucket.members.firstOrNull { !it.groupName.isNullOrBlank() }
        val merged = first.copy(
            groupName = grouped?.groupName ?: first.groupName,
            groupImplicit = grouped == null,
            isFavorite = bucket.members.any { it.isFavorite },
            // 同一个地址被多个源重复收录时只留一条，避免出现两条一模一样的线路
            lines = bucket.members
                .map { line ->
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
                .distinctBy { it.url }
        )
        // 整个源都没写分组（txt 没有 `xx,#genre#`、m3u 没有 group-title），
        // 又找不到同名带分组的频道时：直接用「频道列表名」（源名）当分类，
        // 比如列表叫「广电」，这些频道就归到「广电」下；源名也为空才退回按名字猜。
        if (merged.groupName.isNullOrBlank()) {
            val fallback = merged.sourceName.trim().takeIf { it.isNotEmpty() }
                ?: ChannelGroupGuesser.guess(merged.name)
            merged.copy(groupName = fallback, groupImplicit = true)
        } else {
            merged
        }
    }
    if (!expandLines) return mergedList
    // 展开模式：同一频道在每个源里各占一条列表项（线路不合并），但每条仍带着完整线路，
    // 播放页的「线路」照旧可以换源；分类沿用该条记录自己的分组，没写分组就按源名补。
    return buckets.flatMap { bucket ->
        val lines = mergedList.first { it.id == bucket.rep.id }.lines
        bucket.members.map { member ->
            val own = member.groupName?.trim().orEmpty()
            member.copy(
                groupName = own.ifEmpty {
                    member.sourceName.trim().takeIf { it.isNotEmpty() }
                        ?: ChannelGroupGuesser.guess(member.name)
                },
                groupImplicit = own.isEmpty(),
                lines = lines
            )
        }
    }
}

/** 跨源判断两条记录是否为同一个频道，规则与 [mergeChannels] 保持一致。 */
private fun isSameChannel(a: ChannelEntity, b: ChannelEntity): Boolean {
    if (a.id == b.id) return true
    val tvgA = normalizeTvgId(a.tvgId)
    val tvgB = normalizeTvgId(b.tvgId)
    return if (tvgA != null && tvgB != null) {
        tvgA == tvgB
    } else {
        normalizeChannelName(a.name) == normalizeChannelName(b.name)
    }
}

private fun normalizeTvgId(tvgId: String?): String? =
    tvgId?.trim()?.lowercase(Locale.ROOT)?.takeIf { it.isNotEmpty() }

internal fun normalizeChannelName(name: String): String =
    name.trim().lowercase(Locale.ROOT)
        // 清掉分隔符：CCTV-1 / CCTV_1 / CCTV·1 与 CCTV1 视为同一个名字
        .replace(Regex("[\\s\\-_.·・]+"), "")
        // 只清「同一路信号的画质标注」：CCTV1 高清 / CCTV1 HD 与 CCTV1 视为同一个频道。
        // 4K / 8K / UHD 不算标注：卫视的 4K 版是单独一路信号（节目内容、码率都可能不同），
        // 例如「辽宁卫视4K」不能并到「辽宁卫视」里。
        .replace(Regex("(高清|标清|超清|蓝光版|蓝光|hd|fhd|1080p|1080i|720p)+$"), "")
