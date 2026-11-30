package com.iptv.player.data.local.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

/**
 * 收藏：以频道维度保存，删除频道时自动清理。
 */
@Entity(
    tableName = "favorite",
    foreignKeys = [
        ForeignKey(
            entity = ChannelEntity::class,
            parentColumns = ["id"],
            childColumns = ["channel_id"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index(value = ["channel_id"], unique = true)]
)
data class FavoriteEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    @ColumnInfo(name = "channel_id") val channelId: Long,
    @ColumnInfo(name = "added_at") val addedAt: Long = System.currentTimeMillis()
)

/**
 * 观看历史 / 播放记录。
 */
@Entity(
    tableName = "playback_history",
    foreignKeys = [
        ForeignKey(
            entity = ChannelEntity::class,
            parentColumns = ["id"],
            childColumns = ["channel_id"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index(value = ["channel_id"], unique = true), Index(value = ["last_watched_at"])]
)
data class PlaybackHistoryEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    @ColumnInfo(name = "channel_id") val channelId: Long,
    @ColumnInfo(name = "channel_name") val channelName: String,
    @ColumnInfo(name = "channel_logo") val channelLogo: String? = null,
    @ColumnInfo(name = "source_id") val sourceId: Long? = null,
    @ColumnInfo(name = "last_watched_at") val lastWatchedAt: Long = System.currentTimeMillis(),
    @ColumnInfo(name = "watch_duration_ms") val watchDurationMs: Long = 0,
    @ColumnInfo(name = "play_count") val playCount: Int = 1
)

/**
 * 应用设置的键值持久化表（用于跨进程/跨页面需要持久化的轻量状态，
 * 例如上次观看频道上下文；用户偏好主体使用 DataStore 保存）。
 */
@Entity(tableName = "app_settings")
data class AppSettingsEntity(
    @PrimaryKey val key: String,
    val value: String
)
