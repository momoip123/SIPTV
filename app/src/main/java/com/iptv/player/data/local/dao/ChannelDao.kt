package com.iptv.player.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import com.iptv.player.data.local.entity.ChannelEntity
import com.iptv.player.data.local.entity.ChannelGroupEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface ChannelDao {

    @Query("SELECT * FROM channel WHERE source_id = :sourceId ORDER BY order_index ASC, name ASC")
    fun observeBySource(sourceId: Long): Flow<List<ChannelEntity>>

    @Query("SELECT * FROM channel ORDER BY order_index ASC, name ASC")
    fun observeAll(): Flow<List<ChannelEntity>>

    @Query("SELECT * FROM channel WHERE id = :id")
    suspend fun getById(id: Long): ChannelEntity?

    @Query("SELECT * FROM channel WHERE id = :id")
    fun observeById(id: Long): Flow<ChannelEntity?>

    @Query("SELECT * FROM channel WHERE source_id = :sourceId ORDER BY order_index ASC, name ASC")
    suspend fun getBySource(sourceId: Long): List<ChannelEntity>

    @Query("SELECT * FROM channel ORDER BY order_index ASC, name ASC")
    suspend fun getAllOnce(): List<ChannelEntity>

    @Query("SELECT COUNT(*) FROM channel")
    fun observeChannelCount(): Flow<Int>

    @Query("SELECT COUNT(*) FROM channel WHERE source_id = :sourceId")
    suspend fun countBySource(sourceId: Long): Int

    @Query("SELECT * FROM channel WHERE source_id = :sourceId AND stream_url = :streamUrl LIMIT 1")
    suspend fun findByStreamUrl(sourceId: Long, streamUrl: String): ChannelEntity?

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertAll(channels: List<ChannelEntity>): List<Long>

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insert(channel: ChannelEntity): Long

    @Update
    suspend fun updateAll(channels: List<ChannelEntity>)

    @Query("DELETE FROM channel WHERE source_id = :sourceId")
    suspend fun deleteBySource(sourceId: Long)

    @Query("DELETE FROM channel WHERE id IN (:ids)")
    suspend fun deleteByIds(ids: List<Long>)

    @Query("UPDATE channel SET is_favorite = :favorite WHERE id = :id")
    suspend fun setFavorite(id: Long, favorite: Boolean)

    @Query("UPDATE channel SET epg_channel_id = :epgChannelId WHERE id = :id")
    suspend fun setEpgChannelId(id: Long, epgChannelId: String?)
}

@Dao
interface ChannelGroupDao {

    @Query("SELECT * FROM channel_group WHERE source_id = :sourceId ORDER BY order_index ASC, name ASC")
    fun observeBySource(sourceId: Long): Flow<List<ChannelGroupEntity>>

    @Query("SELECT * FROM channel_group ORDER BY order_index ASC, name ASC")
    fun observeAll(): Flow<List<ChannelGroupEntity>>

    @Query("SELECT * FROM channel_group WHERE source_id = :sourceId ORDER BY order_index ASC, name ASC")
    suspend fun getBySource(sourceId: Long): List<ChannelGroupEntity>

    @Query("SELECT * FROM channel_group WHERE id = :id")
    suspend fun getById(id: Long): ChannelGroupEntity?

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertAll(groups: List<ChannelGroupEntity>): List<Long>

    @Query("UPDATE channel_group SET channel_count = :count WHERE id = :id")
    suspend fun updateChannelCount(id: Long, count: Int)

    @Query("DELETE FROM channel_group WHERE source_id = :sourceId")
    suspend fun deleteBySource(sourceId: Long)

    @Query("DELETE FROM channel_group WHERE id IN (:ids)")
    suspend fun deleteByIds(ids: List<Long>)
}
