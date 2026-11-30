package com.iptv.player.data.repository

import androidx.room.withTransaction
import com.iptv.player.data.local.IptvDatabase
import com.iptv.player.data.local.entity.EpgChannelEntity
import com.iptv.player.data.local.entity.EpgProgramEntity
import com.iptv.player.data.local.entity.EpgSourceEntity
import com.iptv.player.data.network.SourceDownloader
import com.iptv.player.data.parser.ParsedEpg
import com.iptv.player.data.parser.XmltvParser
import com.iptv.player.domain.model.EpgChannel
import com.iptv.player.domain.model.EpgProgram
import com.iptv.player.domain.model.EpgSource
import com.iptv.player.domain.repository.EpgRepository
import com.iptv.player.domain.repository.ImportResult
import java.io.IOException
import java.io.InputStream
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext

class EpgRepositoryImpl(
    private val db: IptvDatabase,
    private val downloader: SourceDownloader,
    private val parser: XmltvParser = XmltvParser()
) : EpgRepository {

    private val epgSourceDao get() = db.epgSourceDao()
    private val epgChannelDao get() = db.epgChannelDao()
    private val epgProgramDao get() = db.epgProgramDao()
    private val liveSourceDao get() = db.liveSourceDao()

    private companion object {
        /** 只保留最近一天到未来一周的节目，避免长期占用磁盘 */
        const val KEEP_PAST_MS = 24L * 60 * 60 * 1000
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
        readTimeoutMs: Int
    ): ImportResult = withContext(Dispatchers.IO) {
        val trimmedName = name.trim()
        val trimmedUrl = url.trim()
        if (trimmedName.isEmpty()) return@withContext ImportResult.Failure("名称不能为空")
        if (!trimmedUrl.startsWith("http", true)) return@withContext ImportResult.Failure("链接必须以 http:// 或 https:// 开头")

        val parsed = try {
            downloader.openStream(trimmedUrl, connectTimeoutMs, readTimeoutMs).use { parser.parse(it) }
        } catch (e: SourceDownloader.DownloadException) {
            val message = if (e.message == "timeout") "请求超时，请检查网络或链接" else (e.message ?: "下载失败")
            return@withContext ImportResult.Failure(message)
        } catch (e: IOException) {
            return@withContext ImportResult.Failure("下载中断：${e.message ?: "网络不稳定，请重试"}")
        } catch (e: OutOfMemoryError) {
            return@withContext ImportResult.Failure("EPG 数据过大，设备内存不足，请换用更精简的 EPG 源")
        } catch (e: Exception) {
            return@withContext ImportResult.Failure("EPG 解析失败：${e.message ?: "格式不受支持"}")
        }

        if (parsed.channels.isEmpty() && parsed.programs.isEmpty()) {
            return@withContext ImportResult.Failure("没有解析到任何频道或节目，请确认是 XMLTV 格式")
        }

        runCatching {
            db.withTransaction {
                val isFirst = epgSourceDao.findDefault() == null
                val id = epgSourceDao.insert(
                    EpgSourceEntity(
                        name = trimmedName,
                        url = trimmedUrl,
                        isDefault = isFirst
                    )
                )
                storeParsed(id, parsed)
                ImportResult.Success(id, parsed.channels.size, parsed.programs.size)
            }
        }.getOrElse { e ->
            ImportResult.Failure(e.message ?: "保存 EPG 失败")
        }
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
        val parsed: ParsedEpg = try {
            downloader.openStream(source.url, connectTimeoutMs, readTimeoutMs).use { parseStream(it) }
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

        runCatching {
            db.withTransaction {
                storeParsed(id, parsed)
                ImportResult.Success(id, parsed.channels.size, parsed.programs.size)
            }
        }.getOrElse { e -> ImportResult.Failure(e.message ?: "更新失败") }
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
