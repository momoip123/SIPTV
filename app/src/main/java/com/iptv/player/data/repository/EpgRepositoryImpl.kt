package com.iptv.player.data.repository

import android.content.Context
import androidx.room.withTransaction
import com.iptv.player.core.storage.SIPTVStorage
import com.iptv.player.data.local.IptvDatabase
import com.iptv.player.data.local.entity.EpgChannelEntity
import com.iptv.player.data.local.entity.EpgProgramEntity
import com.iptv.player.data.local.entity.EpgSourceEntity
import com.iptv.player.data.matcher.EpgChannelMatcher
import com.iptv.player.data.network.SourceDownloader
import com.iptv.player.data.parser.ParsedEpg
import com.iptv.player.data.parser.XmltvParser
import com.iptv.player.domain.model.EpgChannel
import com.iptv.player.domain.model.EpgProgram
import com.iptv.player.domain.model.EpgSource
import com.iptv.player.domain.repository.EpgRepository
import com.iptv.player.domain.repository.ImportResult
import java.io.File
import java.io.FilterInputStream
import java.io.IOException
import java.io.InputStream
import java.io.OutputStream
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext

class EpgRepositoryImpl(
    private val context: Context,
    private val db: IptvDatabase,
    private val downloader: SourceDownloader,
    private val parser: XmltvParser = XmltvParser()
) : EpgRepository {

    private val epgSourceDao get() = db.epgSourceDao()

    override suspend fun reorderSources(orderedIds: List<Long>) {
        // 一次事务提交全部顺序，避免 Room 逐条推送中间状态造成列表闪动
        db.withTransaction {
            orderedIds.forEachIndexed { index, id ->
                epgSourceDao.updateSortTime(id, index.toLong())
            }
        }
    }
    private val epgChannelDao get() = db.epgChannelDao()
    private val epgProgramDao get() = db.epgProgramDao()
    private val liveSourceDao get() = db.liveSourceDao()

    private companion object {
        /** 保留最近一周（覆盖默认 7 天回看窗口）到未来一周的节目，避免长期占用磁盘 */
        const val KEEP_PAST_MS = 7L * 24 * 60 * 60 * 1000
        const val KEEP_FUTURE_MS = 7L * 60 * 60 * 24 * 1000
        const val INSERT_CHUNK = 1500
    }

    override fun observeSources(): Flow<List<EpgSource>> =
        epgSourceDao.observeAll().map { list -> list.map { it.toDomain() } }

    override fun observePrograms(
        epgSourceId: Long,
        channelId: String,
        fromTime: Long
    ): Flow<List<EpgProgram>> =
        epgProgramDao.observeFrom(epgSourceId, channelId, fromTime)
            .map { list -> list.map { it.toDomain() } }

    override fun observeEpgChannels(epgSourceId: Long): Flow<List<EpgChannel>> =
        epgChannelDao.observeBySource(epgSourceId).map { list -> list.map { it.toDomain() } }

    override suspend fun addSource(
        name: String,
        url: String,
        connectTimeoutMs: Int,
        readTimeoutMs: Int,
        onProgress: (sourceId: Long, percent: Int) -> Unit
    ): ImportResult = withContext(Dispatchers.IO) {
        val trimmedName = name.trim()
        val trimmedUrl = url.trim()
        if (trimmedName.isEmpty()) return@withContext ImportResult.Failure("名称不能为空")
        if (!trimmedUrl.startsWith("http", true)) return@withContext ImportResult.Failure("链接必须以 http:// 或 https:// 开头")

        // 先落一条空源：配置页立即出现这张卡片，随后按下载字节回报百分比，
        // 而不是等整份节目单下完、解析完才突然出现。
        val sourceId = epgSourceDao.insert(
            EpgSourceEntity(
                name = trimmedName,
                url = trimmedUrl,
                isDefault = epgSourceDao.findDefault() == null
            )
        )
        onProgress(sourceId, 0)

        val epgFile = File(
            SIPTVStorage.dir(context, SIPTVStorage.EPG),
            SIPTVStorage.epgFile(trimmedName)
        )
        var downloaded = 0L
        var lastPercent = 0
        val parsed = try {
            val (input, contentLength) =
                downloader.openStreamWithLength(trimmedUrl, connectTimeoutMs, readTimeoutMs)
            input.use { rawInput ->
                val progressInput = object : FilterInputStream(rawInput) {
                    override fun read(): Int {
                        val b = super.read()
                        if (b >= 0) report(1L)
                        return b
                    }

                    override fun read(b: ByteArray, off: Int, len: Int): Int {
                        val read = super.read(b, off, len)
                        if (read > 0) report(read.toLong())
                        return read
                    }

                    private fun report(count: Long) {
                        downloaded += count
                        if (contentLength > 0) {
                            // 解压后字节可能超过压缩长度，下载阶段最多报到 99%
                            val percent = ((downloaded * 100) / contentLength)
                                .toInt()
                                .coerceIn(0, 99)
                            if (percent > lastPercent) {
                                lastPercent = percent
                                onProgress(sourceId, percent)
                            }
                        }
                    }
                }
                val output = runCatching { epgFile.outputStream() }.getOrNull()
                try {
                    if (output != null) {
                        parser.parse(TeeInputStream(progressInput, output))
                    } else {
                        parser.parse(progressInput)
                    }
                } finally {
                    output?.close()
                }
            }
        } catch (e: SourceDownloader.DownloadException) {
            val message = if (e.message == "timeout") "请求超时，请检查网络或链接" else (e.message ?: "下载失败")
            return@withContext failAndRemove(sourceId, message)
        } catch (e: IOException) {
            return@withContext failAndRemove(sourceId, "下载中断：${e.message ?: "网络不稳定，请重试"}")
        } catch (e: OutOfMemoryError) {
            return@withContext failAndRemove(sourceId, "EPG 数据过大，设备内存不足，请换用更精简的 EPG 源")
        } catch (e: Exception) {
            return@withContext failAndRemove(sourceId, "EPG 解析失败：${e.message ?: "格式不受支持"}")
        }

        if (parsed.channels.isEmpty() && parsed.programs.isEmpty()) {
            return@withContext failAndRemove(sourceId, "没有解析到任何频道或节目，请确认是 XMLTV 格式")
        }

        val outcome = runCatching {
            db.withTransaction {
                storeParsed(sourceId, parsed)
                ImportResult.Success(sourceId, parsed.channels.size, parsed.programs.size)
            }
        }
        val result = outcome.getOrElse { e ->
            failAndRemove(sourceId, e.message ?: "保存 EPG 失败")
        }
        if (result is ImportResult.Success) {
            onProgress(sourceId, 100)
            autoMapAllChannels()
        }
        result
    }

    /** 导入失败：删掉预先插入的空源，避免配置页留下一条空卡片 */
    private suspend fun failAndRemove(sourceId: Long, message: String): ImportResult {
        runCatching { epgSourceDao.deleteById(sourceId) }
        return ImportResult.Failure(message)
    }

    override suspend fun updateSource(id: Long, name: String, url: String) {
        epgSourceDao.updateInfo(id, name.trim(), url.trim())
    }

    override suspend fun deleteSource(id: Long) {
        db.withTransaction {
            epgSourceDao.deleteById(id)
            if (epgSourceDao.findDefault() == null) {
                epgSourceDao.getAllOnce().firstOrNull()?.let { epgSourceDao.markDefault(it.id) }
            }
        }
    }

    override suspend fun setDefault(id: Long) {
        db.withTransaction {
            epgSourceDao.clearDefault()
            epgSourceDao.markDefault(id)
        }
    }

    override suspend fun setEnabled(id: Long, enabled: Boolean) {
        epgSourceDao.setEnabled(id, enabled)
    }

    override suspend fun refreshSource(
        id: Long,
        connectTimeoutMs: Int,
        readTimeoutMs: Int
    ): ImportResult = withContext(Dispatchers.IO) {
        val source = epgSourceDao.getById(id) ?: return@withContext ImportResult.Failure("EPG 源不存在")
        val epgFile = File(
            SIPTVStorage.dir(context, SIPTVStorage.EPG),
            SIPTVStorage.epgFile(source.name)
        )
        val parsed: ParsedEpg = try {
            downloader.openStream(source.url, connectTimeoutMs, readTimeoutMs).use { input ->
                val output = runCatching { epgFile.outputStream() }.getOrNull()
                try {
                    if (output != null) {
                        parser.parse(TeeInputStream(input, output))
                    } else {
                        parseStream(input)
                    }
                } finally {
                    output?.close()
                }
            }
        } catch (e: SourceDownloader.DownloadException) {
            val message = if (e.message == "timeout") "请求超时" else (e.message ?: "下载失败")
            return@withContext ImportResult.Failure(message)
        } catch (e: IOException) {
            return@withContext ImportResult.Failure("下载中断：${e.message ?: "网络不稳定，请重试"}")
        } catch (e: OutOfMemoryError) {
            return@withContext ImportResult.Failure("EPG 数据过大，设备内存不足，请换用更精简的 EPG 源")
        } catch (e: Exception) {
            return@withContext ImportResult.Failure("EPG 解析失败：${e.message ?: "格式不受支持"}")
        }

        val outcome = runCatching {
            db.withTransaction {
                storeParsed(id, parsed)
                ImportResult.Success(id, parsed.channels.size, parsed.programs.size)
            }
        }
        val result = outcome.getOrElse { e -> ImportResult.Failure(e.message ?: "更新失败") }
        if (result is ImportResult.Success) autoMapAllChannels()
        result
    }

    private fun parseStream(input: InputStream): ParsedEpg = parser.parse(input)

    /** 事务内写入：覆盖旧数据，只保留合理时间窗口内的节目 */
    private suspend fun storeParsed(epgSourceId: Long, parsed: ParsedEpg) {
        val now = System.currentTimeMillis()
        val lowerBound = now - KEEP_PAST_MS
        val upperBound = now + KEEP_FUTURE_MS

        epgChannelDao.deleteBySource(epgSourceId)
        epgProgramDao.deleteBySource(epgSourceId)

        if (parsed.channels.isNotEmpty()) {
            epgChannelDao.insertAll(
                parsed.channels.map { channel ->
                    EpgChannelEntity(
                        epgSourceId = epgSourceId,
                        channelId = channel.channelId,
                        displayName = channel.displayName,
                        iconUrl = channel.iconUrl
                    )
                }
            )
        }

        // 逐块生成实体并写入：避免为全部节目再复制一份 Entity 列表（大 EPG 下的主要内存开销）
        var storedPrograms = 0
        parsed.programs.asSequence()
            .filter { it.endTime >= lowerBound && it.startTime <= upperBound }
            .chunked(INSERT_CHUNK)
            .forEach { chunk ->
                val entities = chunk.map { program ->
                    EpgProgramEntity(
                        epgSourceId = epgSourceId,
                        channelId = program.channelId,
                        channelName = program.channelName,
                        title = program.title,
                        description = program.description,
                        startTime = program.startTime,
                        endTime = program.endTime,
                        category = program.category
                    )
                }
                epgProgramDao.insertAll(entities)
                storedPrograms += entities.size
            }

        epgSourceDao.updateStats(
            id = epgSourceId,
            channels = parsed.channels.size,
            programs = storedPrograms,
            time = now
        )
    }

    /** 对全部直播源做一次自动映射（导入/刷新 EPG 后调用，避免用户还要手动去映射页点一遍） */
    private suspend fun autoMapAllChannels() {
        liveSourceDao.getAllOnce().forEach { source ->
            runCatching { autoMapChannels(source.id) }
        }
    }

    override suspend fun autoMapChannels(sourceId: Long): Int = withContext(Dispatchers.IO) {
        val epgSourceId = resolveEpgSourceId(sourceId) ?: return@withContext 0
        val candidates = epgCandidates(epgSourceId)
        if (candidates.isEmpty()) return@withContext 0
        val channels = db.channelDao().getBySource(sourceId)
        var mapped = 0
        channels.forEach { channel ->
            if (!channel.epgChannelId.isNullOrBlank()) return@forEach
            val match = EpgChannelMatcher.bestMatch(candidates, channel.name, channel.tvgId, channel.tvgName)
                ?: return@forEach
            db.channelDao().setEpgChannelId(channel.id, match)
            mapped++
        }
        mapped
    }

    override suspend fun ensureMapped(
        sourceId: Long,
        channelId: Long,
        name: String,
        tvgId: String?,
        tvgName: String?,
        epgChannelId: String?
    ): String? {
        // 没绑定具体 EPG 源时，所有启用的节目单源都参与匹配
        for (epgSourceId in resolveEpgSourceIds(sourceId)) {
            val hit = ensureMappedFor(epgSourceId, channelId, name, tvgId, tvgName, epgChannelId)
            if (hit != null) return hit
        }
        return epgChannelId
    }

    override suspend fun resolveEpgSourceIds(sourceId: Long): List<Long> = withContext(Dispatchers.IO) {
        val bound = liveSourceDao.getById(sourceId)?.epgSourceId?.let { configured ->
            epgSourceDao.getById(configured)?.takeIf { it.enabled }?.id
        }
        if (bound != null) return@withContext listOf(bound)
        epgSourceDao.getEnabled().map { it.id }
    }

    override suspend fun ensureMappedFor(
        epgSourceId: Long,
        channelId: Long,
        name: String,
        tvgId: String?,
        tvgName: String?,
        epgChannelId: String?
    ): String? = withContext(Dispatchers.IO) {
        val from = System.currentTimeMillis() - KEEP_PAST_MS
        val current = epgChannelId?.takeIf { it.isNotBlank() }
        // 已映射且确实有节目 -> 直接用
        if (current != null && epgProgramDao.countForChannel(epgSourceId, current, from) > 0) {
            return@withContext current
        }
        val candidates = epgCandidates(epgSourceId)
        val match = EpgChannelMatcher.bestMatch(candidates, name, tvgId, tvgName)
        if (match != null) {
            if (match != current) db.channelDao().setEpgChannelId(channelId, match)
            return@withContext match
        }
        // 匹配不到时保留用户原有映射，交给 UI 去做提示
        current
    }

    /**
     * 候选池：优先只保留真的有节目的 EPG 频道，避免映射到一个空壳频道；
     * 若整个节目单一条节目都没有（比如只导入了频道列表），则退回全部频道。
     */
    private suspend fun epgCandidates(epgSourceId: Long): List<EpgChannelMatcher.EpgChannelKey> {
        val all = epgChannelDao.getBySource(epgSourceId)
        if (all.isEmpty()) return emptyList()
        val withPrograms = epgProgramDao.distinctChannelIds(epgSourceId).toSet()
        val pool = if (withPrograms.isEmpty()) all else all.filter { it.channelId in withPrograms }
        return pool.map { EpgChannelMatcher.EpgChannelKey(it.channelId, it.displayName) }
    }

    override suspend fun programsForChannel(
        epgSourceId: Long,
        channelId: String,
        fromTime: Long,
        limit: Int
    ): List<EpgProgram> {
        // 节目时间以 UTC 存储，这里用本地“现在”往前推 1 小时，保证正在播出的节目能取到
        val from = fromTime - 60L * 60 * 1000
        return epgProgramDao.getFrom(epgSourceId, channelId, from, limit).map { it.toDomain() }
    }

    override suspend fun resolveEpgSourceId(sourceId: Long): Long? {
        val source = liveSourceDao.getById(sourceId) ?: return null
        source.epgSourceId?.let { configured ->
            epgSourceDao.getById(configured)?.let { if (it.enabled) return it.id }
        }
        val default = epgSourceDao.findDefault()
        if (default != null && default.enabled) return default.id
        return epgSourceDao.getEnabled().firstOrNull()?.id
    }
}


/** 边解析边把原始 EPG 下载内容写入 SIPTV/epg，避免二次下载。 */
private class TeeInputStream(
    private val input: InputStream,
    private val sink: OutputStream
) : FilterInputStream(input) {
    override fun read(): Int {
        val value = input.read()
        if (value >= 0) sink.write(value)
        return value
    }

    override fun read(b: ByteArray, off: Int, len: Int): Int {
        val count = input.read(b, off, len)
        if (count > 0) sink.write(b, off, count)
        return count
    }
}
