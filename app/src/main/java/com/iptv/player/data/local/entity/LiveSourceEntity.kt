package com.iptv.player.data.local.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

/**
 * 直播源（用户自行添加的 M3U/M3U8/TXT）。
 * 应用不内置任何直播源，所有内容均来自用户导入。
 */
@Entity(
    tableName = "live_source",
    indices = [
        Index(value = ["url"]),
        Index(value = ["name"])
    ]
)
data class LiveSourceEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    /** LOCAL_FILE / TEXT / URL */
    val type: String,
    /** 网络源地址；本地/文本导入时为 null */
    val url: String? = null,
    /** SAF 选择的文件名，用于展示 */
    @ColumnInfo(name = "file_name") val fileName: String? = null,
    /** 原始播放列表内容（文本导入或本地导入时保存，便于离线重新解析） */
    val content: String? = null,
    @ColumnInfo(name = "channel_count") val channelCount: Int = 0,
    val enabled: Boolean = true,
    @ColumnInfo(name = "is_default") val isDefault: Boolean = false,
    /** 关联的 EPG 源，用于节目单展示 */
    @ColumnInfo(name = "epg_source_id") val epgSourceId: Long? = null,
    /** 拉取该源时使用的 User-Agent；为空表示使用默认 UA */
    @ColumnInfo(name = "user_agent") val userAgent: String? = null,
    @ColumnInfo(name = "created_at") val createdAt: Long = System.currentTimeMillis(),
    @ColumnInfo(name = "updated_at") val updatedAt: Long = System.currentTimeMillis()
)
