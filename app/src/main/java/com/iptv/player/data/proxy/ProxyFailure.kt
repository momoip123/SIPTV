package com.iptv.player.data.proxy

/** 代理失败的稳定分类，界面与日志只依赖它，不解析底层异常文案 */
enum class ProxyFailureReason {
    AUTH_FAILED,
    CONNECTION_REFUSED,
    TIMEOUT,
    HOST_UNREACHABLE,
    NETWORK_UNREACHABLE,
    DNS_FAILED,
    PROXY_PROTOCOL_ERROR,
    ADDRESS_NOT_SUPPORTED,
    UNKNOWN
}

class ProxyConnectException(
    val reason: ProxyFailureReason,
    message: String,
    cause: Throwable? = null
) : java.io.IOException(message, cause)
