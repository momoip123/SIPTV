package com.iptv.player.core.util

import com.iptv.player.domain.model.Channel
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone

/**
 * 回看（catchup）地址生成。
 *
 * 运营商的 PLTV / 时移服务器保留了一段时间的直播切片，客户端只要把节目单
 * 的开始/结束时间拼进请求参数，就能拉到那一段流。常见 M3U 写法：
 *
 *   #EXTINF:-1 catchup="append" catchup-days="7" \
 *     catchup-source="?playseek=${(b)yyyyMMddHHmmss}-${(e)yyyyMMddHHmmss}",CCTV-1
 *
 * - catchup="append"：在直播地址后面追加 catchup-source（默认行为）
 * - catchup="default"：catchup-source 本身就是完整地址，直接替换占位符使用
 * - 没有 catchup 标签，但地址是 /PLTV/ 这类时移源时，按默认 playseek 模板拼
 */
object CatchupResolver {

    /** 源里没写 catchup-days / tvg-rec 时，按运营商常见的 7 天时移窗口处理 */
    const val DEFAULT_DAYS = 7

    private const val DEFAULT_TEMPLATE = "?playseek=\${(b)yyyyMMddHHmmss}-\${(e)yyyyMMddHHmmss}"

    /**
     * 运营商时移地址特征。命中即认为该源具备回看能力，不需要 M3U 里写 catchup 标签：
     * - /PLTV/ /TVOD/：电信、移动 IPTV 的时移业务路径
     * - playseek：已经带时移参数的地址
     * - tstv / tvbus：部分省的时移标识
     * - .smil：IPTV 会话描述文件，基本只出现在运营商内网
     * - 运营商 IPTV 域名：chinamobile / chinanet / 189.cn / unicom 等
     */
    private val CATCHUP_HINTS = listOf(
        "/pltv/", "/tvod/", "playseek", "tstv", "tvbus", ".smil"
    )
    private val CARRIER_HOST_HINTS = listOf(
        "chinamobile.com", "chinanet", "189.cn", "chinatelecom", "chinaunicom", "cmcc"
    )

    /**
     * ${(b)yyyyMMddHHmmss} / ${(e)HH:mm} 这类时间占位符。
     *
     * 注意末尾的 `}` 必须写成 `\}`：Android 的 ICU 正则引擎不接受孤立的右花括号，
     * 会抛 PatternSyntaxException。这三个正则在 object 初始化时编译，
     * 一旦抛错就变成 ExceptionInInitializerError，直接让播放页崩掉。
     */
    private val PLACEHOLDER = Regex("""\$\{\(([be])\)([^\}]*)\}""")
    /** ${start} ${end} ${utc} ${lutc} 这类 Unix 秒占位符（Xtream / 常见 m3u 模板） */
    private val UNIX_PLACEHOLDER =
        Regex("""\$\{(starttime|endtime|start|end|utc|lutc)\}""", RegexOption.IGNORE_CASE)
    private val CHANNEL_ID_PLACEHOLDER =
        Regex("""\$\{channelid\}""", RegexOption.IGNORE_CASE)

    /** 仅供单测断言：Android ICU 不接受孤立的右花括号，这里把模式串暴露出来做回归检查 */
    internal val placeholderPattern: String get() = PLACEHOLDER.pattern

    /** 该频道是否支持回看：有 catchup-source，或地址是运营商时移源 */
    fun supports(streamUrl: String?, catchupSource: String?): Boolean {
        if (!catchupSource.isNullOrBlank()) return true
        val url = streamUrl?.lowercase(Locale.ROOT) ?: return false
        if (CATCHUP_HINTS.any { url.contains(it) }) return true
        return CARRIER_HOST_HINTS.any { url.contains(it) }
    }

    fun supports(channel: Channel?): Boolean =
        channel != null && supports(channel.streamUrl, channel.catchupSource)

    /** 可回看的天数窗口，限制在 1~30 天，避免异常参数导致节目单判断错乱 */
    fun windowDays(catchupDays: Int?): Int = (catchupDays ?: DEFAULT_DAYS).coerceIn(1, 30)

    /**
     * 节目是否已结束且仍在回看窗口内。
     * 正在播出的节目走直播，不显示回看。
     */
    fun canReplay(
        channel: Channel?,
        endTime: Long,
        now: Long = System.currentTimeMillis()
    ): Boolean {
        if (channel == null || !supports(channel)) return false
        if (endTime <= 0L || endTime > now) return false
        val windowMs = windowDays(channel.catchupDays) * 24L * 60L * 60L * 1000L
        return now - endTime <= windowMs
    }

    /**
     * 生成某一期节目的回看地址；不支持回看或参数异常时返回 null。
     */
    fun urlFor(
        channel: Channel?,
        startTime: Long,
        endTime: Long
    ): String? {
        if (channel == null) return null
        val base = channel.streamUrl.takeIf { it.isNotBlank() } ?: return null
        if (!supports(base, channel.catchupSource)) return null
        if (startTime <= 0L || endTime <= startTime) return null

        val template = channel.catchupSource?.takeIf { it.isNotBlank() } ?: DEFAULT_TEMPLATE
        val rendered = render(template, startTime, endTime, channel.tvgId ?: channel.id.toString())
        if (rendered.isBlank()) return null

        val mode = channel.catchup?.trim()?.lowercase(Locale.ROOT)
        val absoluteTemplate = rendered.startsWith("http://", ignoreCase = true) ||
            rendered.startsWith("https://", ignoreCase = true) ||
            rendered.startsWith("rtsp://", ignoreCase = true) ||
            rendered.startsWith("rtsps://", ignoreCase = true) ||
            rendered.startsWith("udp://", ignoreCase = true) ||
            rendered.startsWith("rtp://", ignoreCase = true)

        return when {
            mode == "default" || mode == "shift" || mode == "append-default" ->
                if (absoluteTemplate) rendered else appendTo(base, rendered)

            else ->
                if (absoluteTemplate) rendered else appendTo(base, rendered)
        }
    }

    /** 把模板里的时间占位符替换成真实时间 */
    fun render(
        template: String,
        startTime: Long,
        endTime: Long,
        channelId: String? = null
    ): String {
        val withTime = PLACEHOLDER.replace(template) { match ->
            val which = match.groupValues[1]
            val pattern = match.groupValues[2].ifBlank { "yyyyMMddHHmmss" }
            formatTime(if (which == "b") startTime else endTime, pattern)
        }
        // ${start}/${utc} 用秒级时间戳，${end}/${lutc} 用结束时间
        val withUnix = UNIX_PLACEHOLDER.replace(withTime) { match ->
            val key = match.groupValues[1].lowercase(Locale.ROOT)
            val isStart = key == "start" || key == "starttime" || key == "utc"
            ((if (isStart) startTime else endTime) / 1000L).toString()
        }
        return if (channelId.isNullOrBlank()) withUnix
        else CHANNEL_ID_PLACEHOLDER.replace(withUnix, channelId)
    }

    /**
     * 拼接 query：base 已有 ? 时把模板开头多余的 ? 换成 &，
     * 模板以 & 开头直接追加，否则按 base 是否已带参数选择 ? 或 &。
     */
    fun appendTo(base: String, suffix: String): String {
        val s = suffix.trim()
        if (s.isEmpty()) return base
        val hasQuery = base.contains('?')
        return when {
            s.startsWith("?") && hasQuery -> base + "&" + s.drop(1)
            s.startsWith("?") || s.startsWith("&") -> base + s
            hasQuery -> "$base&$s"
            else -> "$base?$s"
        }
    }

    private fun formatTime(millis: Long, pattern: String): String {
        val safePattern = pattern.ifBlank { "yyyyMMddHHmmss" }
        // ${(b)utc} / ${(b)timestamp} 直接给秒级时间戳
        if (safePattern.equals("utc", true) || safePattern.equals("timestamp", true)) {
            return (millis / 1000L).toString()
        }
        return runCatching {
            SimpleDateFormat(safePattern, Locale.US)
                .also { it.timeZone = TimeZone.getDefault() }
                .format(Date(millis))
        }.getOrElse {
            SimpleDateFormat("yyyyMMddHHmmss", Locale.US)
                .also { it.timeZone = TimeZone.getDefault() }
                .format(Date(millis))
        }
    }
}
