package com.iptv.player.data.repository

import android.content.Context
import androidx.room.withTransaction
import com.iptv.player.core.storage.SIPTVStorage
import com.iptv.player.data.local.IptvDatabase
import com.iptv.player.data.local.entity.ChannelEntity
import com.iptv.player.data.local.entity.ChannelGroupEntity
import com.iptv.player.data.local.entity.LiveSourceEntity
import com.iptv.player.data.network.SourceDownloader
import com.iptv.player.data.parser.M3uParser
import com.iptv.player.core.util.AutoSourceMatcher
import com.iptv.player.data.parser.ParseException
import com.iptv.player.data.parser.ParsedPlaylist
import com.iptv.player.domain.model.LiveSource
import com.iptv.player.domain.model.SourceType
import com.iptv.player.domain.repository.ImportResult
import com.iptv.player.domain.repository.SourceRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

class SourceRepositoryImpl(
    private val context: Context,
    private val db: IptvDatabase,
    private val downloader: SourceDownloader,
    private val parser: M3uParser = M3uParser()
) : SourceRepository {

    private val sourceDao get() = db.liveSourceDao()

    override suspend fun addWebChannel(name: String, url: String): Long = db.withTransaction {
        val now = System.currentTimeMillis()
        val trimmedName = name.trim().ifBlank { "网页频道" }
        val sourceId = sourceDao.insert(
            LiveSourceEntity(
                name = trimmedName,
                type = SourceType.WEB.name,
                url = null,
                content = null,
                channelCount = 1,
                createdAt = now,
                updatedAt = now
            )
        )
        channelDao.insert(
            ChannelEntity(
                sourceId = sourceId,
                name = trimmedName,
                streamUrl = url.trim(),
                orderIndex = 0
            )
        )
        sourceId
    }

    override suspend fun reorderSources(orderedIds: List<Long>) {
        // 一次事务提交全部顺序，避免 Room 逐条推送中间状态造成列表闪动
        db.withTransaction {
            orderedIds.forEachIndexed { index, id ->
                sourceDao.updateSortTime(id, index.toLong())
            }
        }
    }
    private val channelDao get() = db.channelDao()
    private val groupDao get() = db.channelGroupDao()

    override fun observeSources(): Flow<List<LiveSource>> =
        sourceDao.observeAll().map { list -> list.map { it.toDomain() } }

    override fun observeEnabledSources(): Flow<List<LiveSource>> =
        sourceDao.observeEnabled().map { list -> list.map { it.toDomain() } }

    override suspend fun getSource(id: Long): LiveSource? = sourceDao.getById(id)?.toDomain()

    override suspend fun getDefaultSource(): LiveSource? = sourceDao.findDefault()?.toDomain()

    override suspend fun importFromText(
        name: String,
        content: String,
        type: SourceType
    ): ImportResult {
        val trimmedName = name.trim()
        if (trimmedName.isEmpty()) return ImportResult.Failure("名称不能为空")
        if (content.isBlank()) return ImportResult.Failure("内容不能为空")
        if (sourceDao.findByName(trimmedName) != null || sourceDao.findByContent(content) != null) {
            return ImportResult.Duplicate
        }
        val playlist = try {
            parser.parse(content)
        } catch (e: ParseException) {
            return ImportResult.Failure(e.message ?: "解析失败")
        }
        return createSource(
            name = trimmedName,
            type = type,
            url = null,
            fileName = null,
            content = content,
            playlist = playlist
        )
    }

    override suspend fun importFromFile(
        name: String,
        fileName: String,
        content: String,
        type: SourceType
    ): ImportResult {
        val trimmedName = name.trim().ifEmpty { fileName }
        if (content.isBlank()) return ImportResult.Failure("文件内容为空")
        if (sourceDao.findByName(trimmedName) != null || sourceDao.findByContent(content) != null) {
            return ImportResult.Duplicate
        }
        val playlist = try {
            parser.parse(content)
        } catch (e: ParseException) {
            return ImportResult.Failure(e.message ?: "解析失败")
        }
        return createSource(
            name = trimmedName,
            type = type,
            url = null,
            fileName = fileName,
            content = content,
            playlist = playlist,
            // 本地文件就在用户自己的目录里，再往 SIPTV/list 抄一份只会多出一堆重复文件
            writeList = type != SourceType.LOCAL_FILE
        )
    }

    override suspend fun importFromUrl(
        name: String,
        url: String,
        connectTimeoutMs: Int,
        readTimeoutMs: Int,
        userAgent: String?,
        type: SourceType
    ): ImportResult {
        val trimmedUrl = url.trim()
        if (trimmedUrl.isEmpty()) return ImportResult.Failure("链接不能为空")
        if (!trimmedUrl.startsWith("http://", true) && !trimmedUrl.startsWith("https://", true)) {
            return ImportResult.Failure("链接必须以 http:// 或 https:// 开头")
        }
        if (sourceDao.findByUrl(trimmedUrl) != null || sourceDao.findByName(name.trim()) != null) {
            return ImportResult.Duplicate
        }

        val content = try {
            downloader.downloadText(trimmedUrl, connectTimeoutMs, readTimeoutMs, userAgent)
        } catch (e: SourceDownloader.DownloadException) {
            val message = if (e.message == "timeout") "请求超时，请检查网络或链接" else (e.message ?: "下载失败")
            return ImportResult.Failure(message)
        }

        val playlist = try {
            parser.parse(content)
        } catch (e: ParseException) {
            return ImportResult.Failure(e.message ?: "解析失败")
        }

        val displayName = name.trim().ifEmpty { trimmedUrl.substringAfterLast('/').ifBlank { "网络直播源" } }
        return createSource(
            name = displayName,
            type = type,
            url = trimmedUrl,
            fileName = null,
            content = content,
            playlist = playlist,
            userAgent = userAgent
        )
    }

    override suspend fun importFromUrlWithContent(
        name: String,
        url: String,
        content: String,
        userAgent: String?,
        type: SourceType
    ): ImportResult {
        val trimmedUrl = url.trim()
        if (trimmedUrl.isEmpty()) return ImportResult.Failure("链接不能为空")
        if (sourceDao.findByUrl(trimmedUrl) != null || sourceDao.findByName(name.trim()) != null) {
            return ImportResult.Duplicate
        }
        if (content.isBlank()) return ImportResult.Failure("内容为空")
        val playlist = try {
            parser.parse(content)
        } catch (e: ParseException) {
            return ImportResult.Failure(e.message ?: "解析失败")
        }
        val displayName = name.trim().ifEmpty { trimmedUrl.substringAfterLast('/').ifBlank { "网络直播源" } }
        return createSource(
            name = displayName,
            type = type,
            url = trimmedUrl,
            fileName = null,
            content = content,
            playlist = playlist,
            userAgent = userAgent
        )
    }

    /** 自动更新型源：重新下载列表并按频道名替换地址 */
    override suspend fun refreshAutoSource(
        id: Long,
        connectTimeoutMs: Int,
        readTimeoutMs: Int
    ): ImportResult {
        val source = sourceDao.getById(id) ?: return ImportResult.Failure("节目源不存在")
        if (source.type != SourceType.AUTO_M3U.name) {
            return ImportResult.Failure("该节目源不是自动更新类型")
        }
        val url = source.url ?: return ImportResult.Failure("该节目源没有可用链接")
        val content = try {
            downloader.downloadText(url, connectTimeoutMs, readTimeoutMs, source.userAgent)
        } catch (e: SourceDownloader.DownloadException) {
            val message = if (e.message == "timeout") "请求超时" else (e.message ?: "下载失败")
            return ImportResult.Failure(message)
        }
        if (content.isBlank()) return ImportResult.Failure("列表内容为空")
        val playlist = try {
            parser.parse(content)
        } catch (e: ParseException) {
            return ImportResult.Failure(e.message ?: "解析失败")
        }
        return runCatching {
            persistPlaylist(id, playlist, matchByName = true)
            sourceDao.update(
                source.copy(
                    content = content,
                    updatedAt = System.currentTimeMillis()
                )
            )
            ImportResult.Success(id, channelDao.countBySource(id), playlist.groups.size)
        }.getOrElse { e -> ImportResult.Failure(e.message ?: "刷新失败") }
    }

    private suspend fun createSource(
        name: String,
        type: SourceType,
        url: String?,
        fileName: String?,
        content: String,
        playlist: ParsedPlaylist,
        userAgent: String? = null,
        /** 是否把原始内容另存一份到 SIPTV/list；本地文件导入不存 */
        writeList: Boolean = true
    ): ImportResult = runCatching {
        val sourceId = db.withTransaction {
            val hasDefault = sourceDao.findDefault() != null
            val entity = LiveSourceEntity(
                name = name,
                type = type.name,
                url = url,
                fileName = fileName,
                content = content,
                channelCount = 0,
                enabled = true,
                isDefault = !hasDefault,
                userAgent = userAgent?.trim()?.takeIf { it.isNotEmpty() },
                createdAt = System.currentTimeMillis(),
                updatedAt = System.currentTimeMillis()
            )
            val id = sourceDao.insert(entity)
            persistPlaylist(id, playlist)
            id
        }
        val result = ImportResult.Success(
            sourceId = sourceId,
            channelCount = playlist.channels.size,
            groupCount = playlist.groups.size
        )
        // 原始频道列表同步落到 SIPTV/list，方便直接查看或备份；扩展名沿用来源格式
        if (writeList) {
            SIPTVStorage.writeText(
                context,
                SIPTVStorage.LIST,
                SIPTVStorage.channelListFile(
                    name,
                    SIPTVStorage.sourceExtension(url, fileName, content)
                ),
                content
            )
        }
        result
    }.getOrElse { e ->
        ImportResult.Failure(e.message ?: "保存失败")
    }

    /**
     * 把解析结果写入数据库：
     * - 首次导入时写入全部频道
     * - 刷新时按媒体地址匹配：已有频道保留收藏与 EPG 映射，只更新名称/分组；新地址新增；消失的地址删除
     */
    private suspend fun persistPlaylist(
        sourceId: Long,
        playlist: ParsedPlaylist,
        matchByName: Boolean = false
    ) {
        db.withTransaction {
            val existingGroups = groupDao.getBySource(sourceId)
            val groupByName = existingGroups.associateBy { it.name }.toMutableMap()
            val newGroupOrder = playlist.channels.mapNotNull { it.groupName }.distinct()

            // 先补建缺失的分组
            val missing = newGroupOrder.filter { groupByName[it] == null }
            if (missing.isNotEmpty()) {
                val inserted = groupDao.insertAll(
                    missing.mapIndexed { index, groupName ->
                        ChannelGroupEntity(
                            sourceId = sourceId,
                            name = groupName,
                            orderIndex = newGroupOrder.indexOf(groupName) + index
                        )
                    }
                )
                missing.forEachIndexed { index, groupName ->
                    val id = inserted.getOrNull(index) ?: return@forEachIndexed
                    groupByName[groupName] = ChannelGroupEntity(
                        id = id,
                        sourceId = sourceId,
                        name = groupName,
                        orderIndex = newGroupOrder.indexOf(groupName)
                    )
                }
            }

            val existingList = channelDao.getBySource(sourceId)
            // 自动更新源：地址会变，先按地址、再按频道名配对，保住频道 id（收藏/历史/EPG 都挂在 id 上）
            val matchedIds = AutoSourceMatcher.match(
                existing = existingList.map { AutoSourceMatcher.Candidate(it.id, it.name, it.streamUrl) },
                incoming = playlist.channels.map { AutoSourceMatcher.Candidate(-1L, it.name, it.streamUrl) },
                allowNameFallback = matchByName
            )
            val existingById = existingList.associateBy { it.id }
            val usedIds = mutableSetOf<Long>()
            val updates = mutableListOf<ChannelEntity>()
            val inserts = mutableListOf<ChannelEntity>()

            playlist.channels.forEachIndexed { index, parsed ->
                val groupId = parsed.groupName?.let { groupByName[it]?.id }
                val matched = matchedIds[index]?.let { existingById[it] }
                if (matched != null) {
                    usedIds += matched.id
                    updates += matched.copy(
                        name = parsed.name,
                        streamUrl = parsed.streamUrl,
                        logoUrl = parsed.logoUrl ?: matched.logoUrl,
                        groupId = groupId,
                        tvgId = parsed.tvgId ?: matched.tvgId,
                        tvgName = parsed.tvgName ?: matched.tvgName,
                        catchup = parsed.catchup ?: matched.catchup,
                        catchupSource = parsed.catchupSource ?: matched.catchupSource,
                        catchupDays = parsed.catchupDays ?: matched.catchupDays,
                        orderIndex = index
                    )
                } else {
                    inserts += ChannelEntity(
                        sourceId = sourceId,
                        groupId = groupId,
                        name = parsed.name,
                        tvgId = parsed.tvgId,
                        tvgName = parsed.tvgName,
                        logoUrl = parsed.logoUrl,
                        streamUrl = parsed.streamUrl,
                        catchup = parsed.catchup,
                        catchupSource = parsed.catchupSource,
                        catchupDays = parsed.catchupDays,
                        orderIndex = index
                    )
                }
            }

            val obsoleteIds = existingList
                .filter { it.id !in usedIds && playlist.channels.none { p -> p.streamUrl == it.streamUrl } }
                .map { it.id }
            if (obsoleteIds.isNotEmpty()) channelDao.deleteByIds(obsoleteIds)
            if (updates.isNotEmpty()) channelDao.updateAll(updates)
            if (inserts.isNotEmpty()) channelDao.insertAll(inserts)

            // 清理已无频道的分组，并重新统计分组内频道数
            val channels = channelDao.getBySource(sourceId)
            val usedGroupIds = channels.mapNotNull { it.groupId }.toSet()
            val emptyGroupIds = groupByName.values.map { it.id }.filter { it !in usedGroupIds }
            if (emptyGroupIds.isNotEmpty()) groupDao.deleteByIds(emptyGroupIds)
            groupByName.values.forEach { group ->
                val count = channels.count { it.groupId == group.id }
                groupDao.updateChannelCount(group.id, count)
            }

            sourceDao.updateChannelCount(
                id = sourceId,
                count = channels.size,
                time = System.currentTimeMillis()
            )
        }
    }

    override suspend fun refreshSource(
        id: Long,
        connectTimeoutMs: Int,
        readTimeoutMs: Int
    ): ImportResult {
        val source = sourceDao.getById(id) ?: return ImportResult.Failure("节目源不存在")
        val downloadable = source.type == SourceType.URL.name ||
            source.type == SourceType.AUTO_M3U.name ||
            (source.type == SourceType.RADIO.name && !source.url.isNullOrBlank())
        val content: String = if (downloadable) {
            val url = source.url ?: return ImportResult.Failure("该源没有可用链接")
            try {
                downloader.downloadText(url, connectTimeoutMs, readTimeoutMs, source.userAgent)
            } catch (e: SourceDownloader.DownloadException) {
                val message = if (e.message == "timeout") "请求超时" else (e.message ?: "下载失败")
                return ImportResult.Failure(message)
            }
        } else {
            source.content ?: return ImportResult.Failure("本地内容已丢失，请重新导入")
        }

        val playlist = try {
            parser.parse(content)
        } catch (e: ParseException) {
            return ImportResult.Failure(e.message ?: "解析失败")
        }

        return runCatching {
            persistPlaylist(id, playlist, matchByName = source.type == SourceType.AUTO_M3U.name)
            sourceDao.update(
                source.copy(
                    content = content,
                    updatedAt = System.currentTimeMillis()
                )
            )
            if (source.type != SourceType.LOCAL_FILE.name) {
                SIPTVStorage.writeText(
                    context,
                    SIPTVStorage.LIST,
                    SIPTVStorage.channelListFile(
                        source.name,
                        SIPTVStorage.sourceExtension(source.url, source.fileName, content)
                    ),
                    content
                )
            }
            val count = channelDao.countBySource(id)
            ImportResult.Success(id, count, playlist.groups.size)
        }.getOrElse { e -> ImportResult.Failure(e.message ?: "刷新失败") }
    }

    override suspend fun getSourceContent(id: Long): String? = sourceDao.getById(id)?.content

    override suspend fun updateSource(
        id: Long,
        name: String,
        url: String?,
        content: String?,
        fileName: String?
    ): ImportResult {
        val source = sourceDao.getById(id) ?: return ImportResult.Failure("节目源不存在")
        val newName = name.trim().ifEmpty { source.name }

        return when (source.type) {
            SourceType.LOCAL_FILE.name -> {
                // 没有新文件内容时只改名称；有内容说明用户替换了文件，重新解析并替换频道
                if (content == null) {
                    return runCatching {
                        sourceDao.update(source.copy(name = newName, updatedAt = System.currentTimeMillis()))
                        ImportResult.Success(id, channelDao.countBySource(id), groupDao.getBySource(id).size)
                    }.getOrElse { ImportResult.Failure(it.message ?: "保存失败") }
                }
                if (content.isBlank()) return ImportResult.Failure("文件内容为空")
                val playlist = try {
                    parser.parse(content)
                } catch (e: ParseException) {
                    return ImportResult.Failure(e.message ?: "解析失败")
                }
                runCatching {
                    persistPlaylist(id, playlist)
                    sourceDao.update(
                        source.copy(
                            name = newName,
                            fileName = fileName?.takeIf { it.isNotBlank() } ?: source.fileName,
                            content = content,
                            updatedAt = System.currentTimeMillis()
                        )
                    )
                    ImportResult.Success(id, channelDao.countBySource(id), playlist.groups.size)
                }.getOrElse { ImportResult.Failure(it.message ?: "保存失败") }
            }

            SourceType.TEXT.name -> {
                val payload = content
                if (payload != null && payload.isBlank()) return ImportResult.Failure("内容为空")
                val raw = payload ?: source.content
                if (raw.isNullOrBlank()) return ImportResult.Failure("本地内容已丢失，请重新导入")
                val playlist = try {
                    parser.parse(raw)
                } catch (e: ParseException) {
                    return ImportResult.Failure(e.message ?: "解析失败")
                }
                runCatching {
                    persistPlaylist(id, playlist)
                    sourceDao.update(
                        source.copy(
                            name = newName,
                            content = raw,
                            updatedAt = System.currentTimeMillis()
                        )
                    )
                    SIPTVStorage.writeText(
                        context,
                        SIPTVStorage.LIST,
                        SIPTVStorage.channelListFile(
                            newName,
                            SIPTVStorage.sourceExtension(null, null, raw)
                        ),
                        raw
                    )
                    ImportResult.Success(id, channelDao.countBySource(id), playlist.groups.size)
                }.getOrElse { ImportResult.Failure(it.message ?: "保存失败") }
            }

            SourceType.URL.name -> {
                val targetUrl = (url ?: source.url)?.trim().orEmpty()
                if (targetUrl.isEmpty()) return ImportResult.Failure("链接不能为空")
                if (!targetUrl.startsWith("http://", true) && !targetUrl.startsWith("https://", true)) {
                    return ImportResult.Failure("链接必须以 http:// 或 https:// 开头")
                }
                if (targetUrl != source.url && sourceDao.findByUrl(targetUrl) != null) {
                    return ImportResult.Duplicate
                }
                val raw = if (targetUrl == source.url) source.content else null
                val downloaded = raw ?: try {
                    downloader.downloadText(targetUrl, 8000, 8000, source.userAgent)
                } catch (e: SourceDownloader.DownloadException) {
                    val message = if (e.message == "timeout") "请求超时，请检查网络或链接" else (e.message ?: "下载失败")
                    return ImportResult.Failure(message)
                }
                val playlist = try {
                    parser.parse(downloaded)
                } catch (e: ParseException) {
                    return ImportResult.Failure(e.message ?: "解析失败")
                }
                runCatching {
                    persistPlaylist(id, playlist)
                    sourceDao.update(
                        source.copy(
                            name = newName,
                            url = targetUrl,
                            content = downloaded,
                            updatedAt = System.currentTimeMillis()
                        )
                    )
                    SIPTVStorage.writeText(
                        context,
                        SIPTVStorage.LIST,
                        SIPTVStorage.channelListFile(
                            newName,
                            SIPTVStorage.sourceExtension(targetUrl, null, downloaded)
                        ),
                        downloaded
                    )
                    ImportResult.Success(id, channelDao.countBySource(id), playlist.groups.size)
                }.getOrElse { ImportResult.Failure(it.message ?: "保存失败") }
            }

            else -> ImportResult.Failure("不支持的节目源类型")
        }
    }

    override suspend fun rename(id: Long, name: String) {
        if (name.isBlank()) return
        sourceDao.rename(id, name.trim())
    }

    override suspend fun delete(id: Long) {
        // Room 外键级联：删除节目源会同步删除频道、分组，以及频道关联的收藏与历史
        db.withTransaction {
            sourceDao.deleteById(id)
            if (sourceDao.findDefault() == null) {
                sourceDao.findFirstSource()?.let { sourceDao.markDefault(it.id) }
            }
        }
    }

    override suspend fun setDefault(id: Long) {
        db.withTransaction {
            sourceDao.clearDefault()
            sourceDao.markDefault(id)
        }
    }

    override suspend fun setEnabled(id: Long, enabled: Boolean) {
        sourceDao.setEnabled(id, enabled)
        if (!enabled) {
            val remainingDefault = sourceDao.findDefault()
            if (remainingDefault != null && remainingDefault.id == id) {
                sourceDao.clearDefault()
            }
        }
    }

    override suspend fun setEpgSource(sourceId: Long, epgSourceId: Long?) {
        sourceDao.setEpgSource(sourceId, epgSourceId)
    }
}
