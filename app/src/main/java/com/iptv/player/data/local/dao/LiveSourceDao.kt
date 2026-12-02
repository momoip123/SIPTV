package com.iptv.player.data.local.dao

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Update
import com.iptv.player.data.local.entity.LiveSourceEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface LiveSourceDao {

    @Query("SELECT * FROM live_source ORDER BY created_at ASC")
    fun observeAll(): Flow<List<LiveSourceEntity>>

    @Query("SELECT * FROM live_source WHERE enabled = 1 ORDER BY created_at ASC")
    fun observeEnabled(): Flow<List<LiveSourceEntity>>

    @Query("SELECT * FROM live_source WHERE id = :id")
    suspend fun getById(id: Long): LiveSourceEntity?

    @Query("SELECT * FROM live_source ORDER BY created_at ASC")
    suspend fun getAllOnce(): List<LiveSourceEntity>

    @Query("SELECT * FROM live_source WHERE id = :id")
    fun observeById(id: Long): Flow<LiveSourceEntity?>

    @Query("SELECT * FROM live_source WHERE url = :url LIMIT 1")
    suspend fun findByUrl(url: String): LiveSourceEntity?

    @Query("SELECT * FROM live_source WHERE name = :name LIMIT 1")
    suspend fun findByName(name: String): LiveSourceEntity?

    @Query("SELECT * FROM live_source WHERE content = :content LIMIT 1")
    suspend fun findByContent(content: String): LiveSourceEntity?

    @Query("SELECT * FROM live_source WHERE is_default = 1 LIMIT 1")
    suspend fun findDefault(): LiveSourceEntity?

    @Query("SELECT * FROM live_source ORDER BY created_at ASC LIMIT 1")
    suspend fun findFirstSource(): LiveSourceEntity?

    @Query("SELECT COUNT(*) FROM live_source")
    fun observeSourceCount(): Flow<Int>

    @Insert
    suspend fun insert(source: LiveSourceEntity): Long

    @Update
    suspend fun update(source: LiveSourceEntity)

    @Delete
    suspend fun delete(source: LiveSourceEntity)

    @Query("DELETE FROM live_source WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("UPDATE live_source SET channel_count = :count, updated_at = :time WHERE id = :id")
    suspend fun updateChannelCount(id: Long, count: Int, time: Long)

    @Query("UPDATE live_source SET is_default = 0")
    suspend fun clearDefault()

    @Query("UPDATE live_source SET is_default = 1 WHERE id = :id")
    suspend fun markDefault(id: Long)

    @Query("UPDATE live_source SET enabled = :enabled WHERE id = :id")
    suspend fun setEnabled(id: Long, enabled: Boolean)

    @Query("UPDATE live_source SET name = :name WHERE id = :id")
    suspend fun rename(id: Long, name: String)

    @Query("UPDATE live_source SET created_at = :time WHERE id = :id")
    suspend fun updateSortTime(id: Long, time: Long)

    @Query("UPDATE live_source SET epg_source_id = :epgSourceId WHERE id = :id")
    suspend fun setEpgSource(id: Long, epgSourceId: Long?)
}
