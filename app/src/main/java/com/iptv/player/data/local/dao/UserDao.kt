package com.iptv.player.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.iptv.player.data.local.entity.AppSettingsEntity
import com.iptv.player.data.local.entity.FavoriteEntity
import com.iptv.player.data.local.entity.PlaybackHistoryEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface FavoriteDao {

    @Query("SELECT * FROM favorite ORDER BY added_at DESC")
    fun observeAll(): Flow<List<FavoriteEntity>>

    @Query("SELECT COUNT(*) FROM favorite WHERE channel_id = :channelId")
    fun observeIsFavorite(channelId: Long): Flow<Int>

    @Query("SELECT COUNT(*) FROM favorite WHERE channel_id = :channelId")
    suspend fun isFavorite(channelId: Long): Int

    @Query("SELECT COUNT(*) FROM favorite")
    fun observeCount(): Flow<Int>

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insert(favorite: FavoriteEntity): Long

    @Query("DELETE FROM favorite WHERE channel_id = :channelId")
    suspend fun deleteByChannel(channelId: Long)

    @Query("DELETE FROM favorite")
    suspend fun deleteAll()
}

@Dao
interface PlaybackHistoryDao {

    @Query("SELECT * FROM playback_history ORDER BY last_watched_at DESC LIMIT :limit")
    fun observeRecent(limit: Int): Flow<List<PlaybackHistoryEntity>>

    @Query("SELECT * FROM playback_history ORDER BY last_watched_at DESC")
    fun observeAll(): Flow<List<PlaybackHistoryEntity>>

    @Query("SELECT * FROM playback_history WHERE channel_id = :channelId LIMIT 1")
    suspend fun findByChannel(channelId: Long): PlaybackHistoryEntity?

    @Query("SELECT * FROM playback_history ORDER BY last_watched_at DESC LIMIT 1")
    suspend fun findLastWatched(): PlaybackHistoryEntity?

    @Query("SELECT COUNT(*) FROM playback_history")
    fun observeCount(): Flow<Int>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(record: PlaybackHistoryEntity): Long

    @Query(
        "UPDATE playback_history SET last_watched_at = :time, watch_duration_ms = :duration, " +
            "play_count = play_count + 1 WHERE channel_id = :channelId"
    )
    suspend fun touch(channelId: Long, time: Long, duration: Long)

    @Query("DELETE FROM playback_history")
    suspend fun deleteAll()
}

@Dao
interface AppSettingsDao {

    @Query("SELECT value FROM app_settings WHERE `key` = :key LIMIT 1")
    suspend fun getValue(key: String): String?

    @Query("SELECT value FROM app_settings WHERE `key` = :key LIMIT 1")
    fun observeValue(key: String): Flow<String?>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun put(setting: AppSettingsEntity)

    @Query("DELETE FROM app_settings WHERE `key` = :key")
    suspend fun remove(key: String)
}
