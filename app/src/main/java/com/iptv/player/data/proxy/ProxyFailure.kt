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

/** 代理失败原因的中文说明，代理设置页和播放错误提示共用同一套措辞 */
fun ProxyFailureReason.describe(detail: String? = null): String = when (this) {
    ProxyFailureReason.AUTH_FAILED -> detail ?: "代理认证失败"
    ProxyFailureReason.CONNECTION_REFUSED -> "代理拒绝连接，请检查地址和端口"
    ProxyFailureReason.TIMEOUT -> "连接代理超时"
    ProxyFailureReason.HOST_UNREACHABLE -> "代理无法访问目标主机"
    ProxyFailureReason.NETWORK_UNREACHABLE -> "代理网络不可达"
    ProxyFailureReason.DNS_FAILED -> "代理域名解析失败"
    ProxyFailureReason.PROXY_PROTOCOL_ERROR -> detail ?: "代理协议错误"
    ProxyFailureReason.ADDRESS_NOT_SUPPORTED -> "代理不支持该地址类型"
    ProxyFailureReason.UNKNOWN -> detail ?: "连接失败"
}
