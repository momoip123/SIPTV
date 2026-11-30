package com.iptv.player.ui.components

import android.content.Context
import android.text.format.DateUtils
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** 时间格式统一入口：展示层不做时区换算以外的处理（数据层统一 UTC 毫秒） */
object TimeFormat {

    fun time(context: Context, epochMs: Long): String =
        DateUtils.formatDateTime(
            context,
            epochMs,
            DateUtils.FORMAT_SHOW_TIME or DateUtils.FORMAT_24HOUR
        )

    fun dateTime(context: Context, epochMs: Long): String =
        DateUtils.formatDateTime(
            context,
            epochMs,
            DateUtils.FORMAT_SHOW_DATE or DateUtils.FORMAT_SHOW_TIME or
                DateUtils.FORMAT_ABBREV_MONTH or DateUtils.FORMAT_24HOUR
        )

    fun shortDateTime(epochMs: Long): String =
        SimpleDateFormat("MM-dd HH:mm", Locale.getDefault()).format(Date(epochMs))

    /** 节目进度 0f..1f */
    fun progressOf(start: Long, end: Long, now: Long = System.currentTimeMillis()): Float {
        if (end <= start) return 0f
        return ((now - start).toFloat() / (end - start).toFloat()).coerceIn(0f, 1f)
    }
}
