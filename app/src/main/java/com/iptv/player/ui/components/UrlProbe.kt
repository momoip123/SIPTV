package com.iptv.player.ui.components

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.net.HttpURLConnection
import java.net.URL

/** 测试结果：是否可用 + 往返延迟（毫秒）+ 失败原因 */
data class ProbeResult(val ok: Boolean, val millis: Long = 0L, val message: String? = null)

/** 轻量探测：发起一次 GET 请求，返回首次响应耗时作为延迟 */
suspend fun probeUrlLatency(rawUrl: String): ProbeResult = withContext(Dispatchers.IO) {
    val url = rawUrl.trim()
    if (!url.startsWith("http://", true) && !url.startsWith("https://", true)) {
        return@withContext ProbeResult(false, message = "链接必须以 http:// 或 https:// 开头")
    }
    val start = System.nanoTime()
    var connection: HttpURLConnection? = null
    try {
        connection = (URL(url).openConnection() as HttpURLConnection).apply {
            connectTimeout = 8000
            readTimeout = 8000
            instanceFollowRedirects = true
            requestMethod = "GET"
            setRequestProperty("User-Agent", "IPTV-Player/1.0")
        }
        val code = connection.responseCode
        connection.inputStream?.use { it.read() }
        val cost = (System.nanoTime() - start) / 1_000_000
        if (code in 200..399) {
            ProbeResult(true, cost)
        } else {
            ProbeResult(false, cost, "HTTP $code")
        }
    } catch (t: Throwable) {
        ProbeResult(false, message = t.message ?: t.javaClass.simpleName)
    } finally {
        runCatching { connection?.disconnect() }
    }
}
