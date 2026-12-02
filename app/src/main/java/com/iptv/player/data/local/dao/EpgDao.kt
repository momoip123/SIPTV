package com.iptv.player.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.iptv.player.data.local.entity.EpgChannelEntity
import com.iptv.player.data.local.entity.EpgProgramEntity
import com.iptv.player.data.local.entity.EpgSourceEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface EpgSourceDao {

    @Query("SELECT * FROM epg_source ORDER BY created_at ASC")
    fun observeAll(): Flow<List<EpgSourceEntity>>

    @Query("SELECT * FROM epg_source WHERE id = :id")
    suspend fun getById(id: Long): EpgSourceEntity?

    @Query("SELECT * FROM epg_source WHERE is_default = 1 LIMIT 1")
    suspend fun findDefault(): EpgSourceEntity?

    @Query("SELECT * FROM epg_source WHERE enabled = 1")
    suspend fun getEnabled(): List<EpgSourceEntity>

    @Query("SELECT * FROM epg_source ORDER BY created_at ASC")
    suspend fun getAllOnce(): List<EpgSourceEntity>

    @Insert
    suspend fun insert(source: EpgSourceEntity): Long

    @Query("UPDATE epg_source SET name = :name, url = :url WHERE id = :id")
    suspend fun updateInfo(id: Long, name: String, url: String)

    @Query("UPDATE epg_source SET channel_count = :channels, program_count = :programs, updated_at = :time WHERE id = :id")
    suspend fun updateStats(id: Long, channels: Int, programs: Int, time: Long)

    @Query("UPDATE epg_source SET is_default = 0")
    suspend fun clearDefault()

    @Query("UPDATE epg_source SET is_default = 1 WHERE id = :id")
    suspend fun markDefault(id: Long)

    @Query("UPDATE epg_source SET enabled = :enabled WHERE id = :id")
    suspend fun setEnabled(id: Long, enabled: Boolean)

    @Query("UPDATE epg_source SET created_at = :time WHERE id = :id")
    suspend fun updateSortTime(id: Long, time: Long)

    @Query("DELETE FROM epg_source WHERE id = :id")
    suspend fun deleteById(id: Long)
}

@Dao
interface EpgChannelDao {

    @Query("SELECT * FROM epg_channel WHERE epg_source_id = :epgSourceId ORDER BY display_name ASC")
    fun observeBySource(epgSourceId: Long): Flow<List<EpgChannelEntity>>

    @Query("SELECT * FROM epg_channel WHERE epg_source_id = :epgSourceId ORDER BY display_name ASC")
    suspend fun getBySource(epgSourceId: Long): List<EpgChannelEntity>

    @Query("SELECT * FROM epg_channel WHERE epg_source_id = :epgSourceId AND channel_id = :channelId LIMIT 1")
    suspend fun findByChannelId(epgSourceId: Long, channelId: String): EpgChannelEntity?

    @Query("SELECT channel_id FROM epg_channel WHERE epg_source_id = :epgSourceId")
    suspend fun getChannelIds(epgSourceId: Long): List<String>

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertAll(channels: List<EpgChannelEntity>): List<Long>

    @Query("DELETE FROM epg_channel WHERE epg_source_id = :epgSourceId")
    suspend fun deleteBySource(epgSourceId: Long)

    @Query("SELECT COUNT(*) FROM epg_channel WHERE epg_source_id = :epgSourceId")
    suspend fun countBySource(epgSourceId: Long): Int
}

@Dao
interface EpgProgramDao {

    @Query(
        "SELECT * FROM epg_program WHERE epg_source_id = :epgSourceId AND channel_id = :channelId " +
            "AND end_time >= :fromTime ORDER BY start_time ASC"
    )
    fun observeFrom(
        epgSourceId: Long,
        channelId: String,
        fromTime: Long
    ): Flow<List<EpgProgramEntity>>

    @Query(
        "SELECT * FROM epg_program WHERE epg_source_id = :epgSourceId AND channel_id = :channelId " +
            "AND end_time >= :fromTime ORDER BY start_time ASC LIMIT :limit"
    )
    suspend fun getFrom(
        epgSourceId: Long,
        channelId: String,
        fromTime: Long,
        limit: Int
    ): List<EpgProgramEntity>

    @Query(
        "SELECT * FROM epg_program WHERE channel_id = :channelId AND start_time <= :now " +
            "AND end_time >= :now ORDER BY start_time ASC LIMIT 1"
    )
    suspend fun findCurrent(channelId: String, now: Long): EpgProgramEntity?

    @Query("SELECT * FROM epg_program WHERE id = :id")
    suspend fun getById(id: Long): EpgProgramEntity?

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertAll(programs: List<EpgProgramEntity>)

    @Query("DELETE FROM epg_program WHERE epg_source_id = :epgSourceId")
    suspend fun deleteBySource(epgSourceId: Long)

    @Query("DELETE FROM epg_program WHERE epg_source_id = :epgSourceId AND end_time < :before")
    suspend fun deleteOld(epgSourceId: Long, before: Long)

    @Query("SELECT COUNT(*) FROM epg_program WHERE epg_source_id = :epgSourceId")
    suspend fun countBySource(epgSourceId: Long): Int

    @Query("SELECT DISTINCT channel_id FROM epg_program WHERE epg_source_id = :epgSourceId")
    suspend fun distinctChannelIds(epgSourceId: Long): List<String>

    @Query(
        "SELECT COUNT(*) FROM epg_program WHERE epg_source_id = :epgSourceId " +
            "AND channel_id = :channelId AND end_time >= :fromTime"
    )
    suspend fun countForChannel(epgSourceId: Long, channelId: String, fromTime: Long): Int
}
