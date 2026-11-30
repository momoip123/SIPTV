package com.iptv.player.data.local.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

/**
 * EPG 源（XMLTV）。
 */
@Entity(tableName = "epg_source")
data class EpgSourceEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val url: String,
    val enabled: Boolean = true,
    @ColumnInfo(name = "is_default") val isDefault: Boolean = false,
    /** 相对当前时区的偏移（分钟），用于修正 EPG 时间 */
    @ColumnInfo(name = "time_offset_minutes") val timeOffsetMinutes: Int = 0,
    @ColumnInfo(name = "channel_count") val channelCount: Int = 0,
    @ColumnInfo(name = "program_count") val programCount: Int = 0,
    @ColumnInfo(name = "created_at") val createdAt: Long = System.currentTimeMillis(),
    @ColumnInfo(name = "updated_at") val updatedAt: Long = System.currentTimeMillis()
)

/**
 * EPG 中的频道（XMLTV <channel>），用于频道映射与节目单关联。
 */
@Entity(
    tableName = "epg_channel",
    foreignKeys = [
        ForeignKey(
            entity = EpgSourceEntity::class,
            parentColumns = ["id"],
            childColumns = ["epg_source_id"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [
        Index(value = ["epg_source_id"]),
        Index(value = ["epg_source_id", "channel_id"], unique = true)
    ]
)
data class EpgChannelEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    @ColumnInfo(name = "epg_source_id") val epgSourceId: Long,
    @ColumnInfo(name = "channel_id") val channelId: String,
    @ColumnInfo(name = "display_name") val displayName: String,
    @ColumnInfo(name = "icon_url") val iconUrl: String? = null
)

/**
 * 节目单：时间统一以 UTC 毫秒存储，展示时按设备时区转换。
 */
@Entity(
    tableName = "epg_program",
    foreignKeys = [
        ForeignKey(
            entity = EpgSourceEntity::class,
            parentColumns = ["id"],
            childColumns = ["epg_source_id"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [
        Index(value = ["epg_source_id", "channel_id", "start_time"]),
        Index(value = ["channel_id"])
    ]
)
data class EpgProgramEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    @ColumnInfo(name = "epg_source_id") val epgSourceId: Long,
    @ColumnInfo(name = "channel_id") val channelId: String,
    @ColumnInfo(name = "channel_name") val channelName: String? = null,
    val title: String,
    val description: String? = null,
    /** 开始时间（UTC 毫秒） */
    @ColumnInfo(name = "start_time") val startTime: Long,
    /** 结束时间（UTC 毫秒） */
    @ColumnInfo(name = "end_time") val endTime: Long,
    val category: String? = null,
    @ColumnInfo(name = "episode") val episode: String? = null
)
