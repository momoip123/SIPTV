package com.iptv.player.data.proxy

import com.iptv.player.data.local.SettingsDataStore
import java.net.InetSocketAddress
import java.net.Proxy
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
import okhttp3.Credentials
import okhttp3.OkHttpClient
import org.json.JSONArray
import org.json.JSONObject

enum class ProxyType { HTTP, SOCKS5 }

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
        return current.firstOrNull { it.enabled && sourceId in it.sourceIds }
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

    /** 给 OkHttp 客户端套上该代理；HTTP 代理带用户名密码时自动做 Basic 认证 */
    fun applyProxy(base: OkHttpClient, profile: ProxyProfile, connectMs: Int, readMs: Int): OkHttpClient {
        val proxy = Proxy(
            if (profile.type == ProxyType.SOCKS5) Proxy.Type.SOCKS else Proxy.Type.HTTP,
            InetSocketAddress(normalizeHost(profile.host), profile.port)
        )
        val builder = base.newBuilder()
            .proxy(proxy)
            .connectTimeout(connectMs.toLong(), TimeUnit.MILLISECONDS)
            .readTimeout(readMs.toLong(), TimeUnit.MILLISECONDS)
        if (profile.type == ProxyType.HTTP && !profile.username.isNullOrBlank()) {
            builder.proxyAuthenticator { _, response ->
                val credential = Credentials.basic(
                    profile.username,
                    profile.password.orEmpty()
                )
                response.request.newBuilder()
                    .header("Proxy-Authorization", credential)
                    .build()
            }
        }
        return builder.build()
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
