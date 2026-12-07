package com.iptv.player.data.proxy

import android.util.Log
import com.iptv.player.data.local.SettingsDataStore
import java.io.IOException
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject

enum class ProxyType { HTTP, SOCKS5 }

/** 代理测试结果，界面直接展示 message，reason 用于颜色/分类 */
data class ProxyTestResult(
    val success: Boolean,
    val message: String,
    val reason: ProxyFailureReason? = null,
    val latencyMs: Long = 0
)

data class ProxyProfile(
    val id: Long = 0,
    val name: String,
    val type: ProxyType,
    val host: String,
    val port: Int,
    val username: String? = null,
    val password: String? = null,
    val enabled: Boolean = false,
    /** 该代理作用的频道源 id；空表示暂不绑定任何源 */
    val sourceIds: Set<Long> = emptySet()
) {
    val displayAddress: String get() = "$host:$port"
}

/**
 * 用户代理配置。持久化到 DataStore（JSON），支持多条、增删改、按源绑定。
 */
class ProxyStore(private val settings: SettingsDataStore) {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private val _profiles = MutableStateFlow<List<ProxyProfile>>(emptyList())
    val profiles: StateFlow<List<ProxyProfile>> = _profiles.asStateFlow()

    init {
        scope.launch {
            settings.proxyProfilesJson.collectLatest { json ->
                _profiles.value = decode(json)
            }
        }
    }

    /**
     * 当前真正生效的代理：启用且绑定了该源，多条命中时取列表里靠前的一条。
     * 冷启动时 StateFlow 可能还没读完 DataStore，这里直接读一次磁盘，避免刚打开 App 播放时漏掉代理。
     */
    suspend fun proxyForSource(sourceId: Long): ProxyProfile? {
        val current = _profiles.value.ifEmpty {
            runCatching { decode(settings.proxyProfilesJson.first()) }.getOrDefault(emptyList())
        }
        return activeForSource(current, sourceId)
    }

    suspend fun addOrUpdate(profile: ProxyProfile) {
        val current = _profiles.value
        val next = if (current.any { it.id == profile.id }) {
            current.map { if (it.id == profile.id) profile else it }
        } else {
            val newId = (current.maxOfOrNull { it.id } ?: 0L) + 1L
            current + profile.copy(id = newId)
        }
        save(next)
    }

    suspend fun delete(id: Long) = save(_profiles.value.filterNot { it.id == id })

    suspend fun setEnabled(id: Long, enabled: Boolean) =
        save(_profiles.value.map { if (it.id == id) it.copy(enabled = enabled) else it })

    private suspend fun save(list: List<ProxyProfile>) {
        _profiles.value = list
        settings.setProxyProfilesJson(encode(list))
    }

    /** 兼容旧调用，实际接线在 [ProxyClientFactory]，便于单测覆盖 */
    fun buildClient(
        base: OkHttpClient,
        profile: ProxyProfile,
        connectMs: Int,
        readMs: Int,
        logTag: String = "SIPTV-Proxy"
    ): OkHttpClient = ProxyClientFactory.build(base, profile, connectMs, readMs, logTag)

    /** 兼容旧调用，等价于 [buildClient] */
    fun applyProxy(base: OkHttpClient, profile: ProxyProfile, connectMs: Int, readMs: Int): OkHttpClient =
        buildClient(base, profile, connectMs, readMs)

    /**
     * 代理连通性测试：
     * - HTTP：直接访问代理自身地址的 `/status` 页面（udpxy 等网关都提供该页），
     *   能正常拿到 2xx 即视为成功；不通过代理本身转发，避免测试结果被目标网站左右。
     * - SOCKS5：通过 SOCKS5 隧道请求一个公网 HTTP 地址，能拿到 2xx/3xx 即说明
     *   代理握手、远程 DNS 和实际出网都正常。
     */
    suspend fun testConnection(profile: ProxyProfile, connectMs: Int = 8000): ProxyTestResult =
        withContext(Dispatchers.IO) {
            testConnectionBlocking(profile, connectMs)
        }

    /** OkHttp 的 execute() 是阻塞调用，必须在 IO 线程执行，否则 Android 会抛 NetworkOnMainThreadException */
    private fun testConnectionBlocking(profile: ProxyProfile, connectMs: Int): ProxyTestResult {
        if (profile.host.isBlank() || profile.port !in 1..65535) {
            return ProxyTestResult(false, "代理地址或端口不合法", ProxyFailureReason.UNKNOWN)
        }
        if (profile.type == ProxyType.SOCKS5) {
            return testSocks5Network(profile, connectMs)
        }
        val testUrl = statusTestUrl(profile)
            ?: return ProxyTestResult(false, "代理地址或端口不合法", ProxyFailureReason.UNKNOWN)
        val started = System.currentTimeMillis()
        Log.d(LOG_TAG, "test http proxy status url=$testUrl auth=${!profile.username.isNullOrBlank()}")
        return try {
            val client = testBaseClient.newBuilder()
                .connectTimeout(connectMs.toLong(), TimeUnit.MILLISECONDS)
                .readTimeout(connectMs.toLong(), TimeUnit.MILLISECONDS)
                .retryOnConnectionFailure(false)
                .build()
            client.newCall(Request.Builder().url(testUrl).get().build()).execute().use { response ->
                val elapsed = System.currentTimeMillis() - started
                if (response.code in 200..299) {
                    ProxyTestResult(true, "代理可用 · HTTP ${response.code} · ${elapsed}ms", null, elapsed)
                } else {
                    ProxyTestResult(
                        false,
                        "访问 /status 失败 · HTTP ${response.code}",
                        ProxyFailureReason.PROXY_PROTOCOL_ERROR,
                        elapsed
                    )
                }
            }
        } catch (e: Exception) {
            val elapsed = System.currentTimeMillis() - started
            val mapped = ProxyDialer.mapFailure(e)
            Log.w(LOG_TAG, "http proxy status test failed reason=${mapped.reason} url=$testUrl", e)
            ProxyTestResult(false, failureText(mapped.reason, mapped.message), mapped.reason, elapsed)
        }
    }

    /** SOCKS5 没有 /status 页面，用一次真实公网 HTTP 请求验证代理隧道和出网 */
    private fun testSocks5Network(profile: ProxyProfile, connectMs: Int): ProxyTestResult {
        val started = System.currentTimeMillis()
        Log.d(LOG_TAG, "test socks5 network url=$TEST_URL auth=${!profile.username.isNullOrBlank()}")
        return try {
            val client = buildClient(testBaseClient, profile, connectMs, connectMs, LOG_TAG)
                .newBuilder()
                .retryOnConnectionFailure(false)
                .build()
            client.newCall(
                Request.Builder()
                    .url(TEST_URL)
                    .header("User-Agent", "SIPTV-Test/1.0")
                    .get()
                    .build()
            ).execute().use { response ->
                val elapsed = System.currentTimeMillis() - started
                if (response.code in 200..399) {
                    ProxyTestResult(true, "网络可用 · HTTP ${response.code} · ${elapsed}ms", null, elapsed)
                } else {
                    ProxyTestResult(
                        false,
                        "代理已连接，但网络返回 HTTP ${response.code}",
                        ProxyFailureReason.PROXY_PROTOCOL_ERROR,
                        elapsed
                    )
                }
            }
        } catch (e: Exception) {
            val elapsed = System.currentTimeMillis() - started
            val mapped = ProxyDialer.mapFailure(e)
            Log.w(LOG_TAG, "socks5 network test failed reason=${mapped.reason}", e)
            ProxyTestResult(false, failureText(mapped.reason, mapped.message), mapped.reason, elapsed)
        }
    }

    private fun failureText(reason: ProxyFailureReason, detail: String?): String =
        reason.describe(detail)

    private val testBaseClient: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(8, TimeUnit.SECONDS)
            .readTimeout(8, TimeUnit.SECONDS)
            .retryOnConnectionFailure(false)
            .build()
    }

    private fun encode(list: List<ProxyProfile>): String {
        val array = JSONArray()
        list.forEach { p ->
            array.put(
                JSONObject().apply {
                    put("id", p.id)
                    put("name", p.name)
                    put("type", p.type.name)
                    put("host", p.host)
                    put("port", p.port)
                    put("username", p.username)
                    put("password", p.password)
                    put("enabled", p.enabled)
                    put("sourceIds", JSONArray(p.sourceIds.toList().sorted()))
                }
            )
        }
        return array.toString()
    }

    private fun decode(json: String?): List<ProxyProfile> {
        if (json.isNullOrBlank()) return emptyList()
        return runCatching {
            val array = JSONArray(json)
            (0 until array.length()).mapNotNull { i ->
                val obj = array.optJSONObject(i) ?: return@mapNotNull null
                val rawHost = obj.optString("host").trim()
                val host = normalizeHost(rawHost)
                val port = obj.optInt("port").takeIf { it in 1..65535 }
                    ?: portFromHost(rawHost).orZero()
                if (host.isBlank() || port !in 1..65535) return@mapNotNull null
                val sourceArray = obj.optJSONArray("sourceIds")
                val ids = buildSet {
                    if (sourceArray != null) {
                        for (j in 0 until sourceArray.length()) add(sourceArray.optLong(j))
                    }
                }
                ProxyProfile(
                    id = obj.optLong("id"),
                    name = obj.optString("name").ifBlank { "$host:$port" },
                    type = runCatching { ProxyType.valueOf(obj.optString("type")) }
                        .getOrDefault(ProxyType.HTTP),
                    host = host,
                    port = port,
                    username = obj.optString("username").takeIf { it.isNotBlank() },
                    password = obj.optString("password").takeIf { it.isNotBlank() },
                    enabled = obj.optBoolean("enabled"),
                    sourceIds = ids
                )
            }
        }.getOrDefault(emptyList())
    }

    companion object {
        private const val LOG_TAG = "SIPTV-Proxy"
        private const val TEST_URL = "http://www.baidu.com/"

        /** 代理选择规则：启用 + 绑定该源，多条命中取列表靠前的一条。纯函数，便于单测。 */
        fun activeForSource(profiles: List<ProxyProfile>, sourceId: Long): ProxyProfile? =
            profiles.firstOrNull { it.enabled && sourceId in it.sourceIds }

        /** HTTP 代理测试地址：代理自身 host:port + /status；SOCKS5 或地址非法返回 null */
        fun statusTestUrl(profile: ProxyProfile): String? {
            if (profile.type != ProxyType.HTTP) return null
            val host = normalizeHost(profile.host)
            if (host.isBlank() || profile.port !in 1..65535) return null
            val authority = if (host.contains(':')) "[$host]:${profile.port}" else "$host:${profile.port}"
            return "http://$authority/status"
        }

        /** 把用户误填的 http://host:port/ 之类整理成纯 host，兼容 IPv6 方括号 */
        fun normalizeHost(raw: String): String {
            var value = raw.trim()
            value = value.replace(Regex("^[a-zA-Z][a-zA-Z0-9+.-]*://"), "")
            value = value.substringBefore('/').substringBefore('?').substringBefore('#')
            value = value.substringAfterLast('@')
            if (value.startsWith("[")) {
                val close = value.indexOf(']')
                if (close > 0) return value.substring(1, close)
            }
            // host:port 连在一起时只保留主机部分
            val lastColon = value.lastIndexOf(':')
            if (lastColon > 0 && value.count { it == ':' } == 1) {
                value = value.substring(0, lastColon)
            }
            return value.trim()
        }

        /**
         * 只在用户确实把「主机:端口」整段填进地址栏时才取端口：
         * - 需要恰好一个冒号（避免裸 IPv6 被误判）
         * - 或 [IPv6]:port 这种带方括号的写法
         * 端口栏留空/填错时，以地址栏里写的端口为准，避免改了 IP 忘了改端口。
         */
        fun explicitPortInHost(raw: String): Int? {
            val value = normalizeHostAndKeepPort(raw)
            val lastColon = value.lastIndexOf(':')
            if (lastColon <= 0) return null
            val colons = value.count { it == ':' }
            val bracketed = value.startsWith("[") && value.indexOf(']') in 1 until lastColon
            if (!(colons == 1 || bracketed)) return null
            return value.substring(lastColon + 1).toIntOrNull()?.takeIf { it in 1..65535 }
        }

        private fun normalizeHostAndKeepPort(raw: String): String {
            var value = raw.trim()
            value = value.replace(Regex("^[a-zA-Z][a-zA-Z0-9+.-]*://"), "")
            value = value.substringBefore('/').substringBefore('?').substringBefore('#')
            return value.substringAfterLast('@').trim()
        }

        /**
         * 代理名称规则：用户没改过名称（仍是「主机:端口」自动名）或留空时，
         * 跟随当前地址重新生成，避免换了 IP 之后卡片标题还挂着旧地址，
         * 让人误以为改动没生效。用户自定义的名称原样保留。
         */
        fun resolvedName(rawName: String, initial: ProxyProfile?, host: String, port: Int): String {
            val current = rawName.trim()
            val autoName = initial?.let { "${it.host}:${it.port}" }
            val useAuto = current.isEmpty() || (autoName != null && current == autoName)
            return if (useAuto) "$host:$port" else current
        }

        /** 从 host 字符串尾部提取端口，供端口留空时兜底 */
        fun portFromHost(raw: String): Int? {
            val cleaned = raw.trim().replace(Regex("^[a-zA-Z][a-zA-Z0-9+.-]*://"), "")
                .substringBefore('/').substringBefore('?')
            val lastColon = cleaned.lastIndexOf(':')
            if (lastColon <= 0) return null
            return cleaned.substring(lastColon + 1).toIntOrNull()?.takeIf { it in 1..65535 }
        }

        private fun Int?.orZero(): Int = this ?: 0
    }
}
