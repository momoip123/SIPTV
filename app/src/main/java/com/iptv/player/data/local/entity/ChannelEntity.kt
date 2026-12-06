package com.iptv.player.data.local.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

/**
 * 频道：由直播源解析得到。删除直播源时级联删除。
 */
@Entity(
    tableName = "channel",
    foreignKeys = [
        ForeignKey(
            entity = LiveSourceEntity::class,
            parentColumns = ["id"],
            childColumns = ["source_id"],
            onDelete = ForeignKey.CASCADE
        ),
        ForeignKey(
            entity = ChannelGroupEntity::class,
            parentColumns = ["id"],
            childColumns = ["group_id"],
            onDelete = ForeignKey.SET_NULL
        )
    ],
    indices = [
        Index(value = ["source_id"]),
        Index(value = ["group_id"]),
        Index(value = ["source_id", "stream_url"], unique = false)
    ]
)
data class ChannelEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    @ColumnInfo(name = "source_id") val sourceId: Long,
    @ColumnInfo(name = "group_id") val groupId: Long? = null,
    val name: String,
    /** M3U 中的 tvg-id，用于与 XMLTV 频道 ID 关联 */
    @ColumnInfo(name = "tvg_id") val tvgId: String? = null,
    @ColumnInfo(name = "tvg_name") val tvgName: String? = null,
    @ColumnInfo(name = "logo_url") val logoUrl: String? = null,
    @ColumnInfo(name = "stream_url") val streamUrl: String,
    @ColumnInfo(name = "order_index") val orderIndex: Int = 0,
    /** 用户手动设置的 EPG 频道 ID（优先于 tvg-id） */
    @ColumnInfo(name = "epg_channel_id") val epgChannelId: String? = null,
    /** 回看方式：append / default，见 CatchupResolver */
    val catchup: String? = null,
    /** 回看地址模板（catchup-source），含时间占位符 */
    @ColumnInfo(name = "catchup_source") val catchupSource: String? = null,
    /** 可回看天数（catchup-days / tvg-rec） */
    @ColumnInfo(name = "catchup_days") val catchupDays: Int? = null,
    @ColumnInfo(name = "is_favorite") val isFavorite: Boolean = false,
    @ColumnInfo(name = "created_at") val createdAt: Long = System.currentTimeMillis()
)

/**
 * 频道分组（来自 M3U 的 group-title）。
 */
@Entity(
    tableName = "channel_group",
    foreignKeys = [
        ForeignKey(
            entity = LiveSourceEntity::class,
            parentColumns = ["id"],
            childColumns = ["source_id"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index(value = ["source_id"]), Index(value = ["source_id", "name"], unique = true)]
)
data class ChannelGroupEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    @ColumnInfo(name = "source_id") val sourceId: Long,
    val name: String,
    @ColumnInfo(name = "order_index") val orderIndex: Int = 0,
    @ColumnInfo(name = "channel_count") val channelCount: Int = 0
)
