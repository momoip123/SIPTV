package com.iptv.player.data.proxy

import java.io.ByteArrayOutputStream

/**
 * SOCKS5（RFC 1928 / RFC 1929）报文构造与应答解析。
 * 拆成纯函数，便于直接在 JVM 单测里验证，不依赖 Android。
 */
object Socks5Protocol {

    const val VERSION = 0x05
    const val METHOD_NO_AUTH = 0x00
    const val METHOD_USER_PASS = 0x02
    const val METHOD_NONE = 0xFF
    const val CMD_CONNECT = 0x01

    const val ATYP_IPV4 = 0x01
    const val ATYP_DOMAIN = 0x03
    const val ATYP_IPV6 = 0x04

    fun greeting(hasCredentials: Boolean): ByteArray =
        if (hasCredentials) {
            byteArrayOf(VERSION.toByte(), 2, METHOD_NO_AUTH.toByte(), METHOD_USER_PASS.toByte())
        } else {
            byteArrayOf(VERSION.toByte(), 1, METHOD_NO_AUTH.toByte())
        }

    /** RFC 1929：VER(1) ULEN USER PLEN PASS */
    fun authRequest(username: String, password: String): ByteArray {
        val user = username.toByteArray(Charsets.UTF_8)
        val pass = password.toByteArray(Charsets.UTF_8)
        require(user.size <= 255 && pass.size <= 255) { "SOCKS5 用户名或密码过长" }
        val out = ByteArrayOutputStream()
        out.write(0x01)
        out.write(user.size)
        out.write(user)
        out.write(pass.size)
        out.write(pass)
        return out.toByteArray()
    }

    /** CONNECT 请求。域名用 ATYP=3，由代理服务器远程解析；IP 字面量直接按 v4/v6 发送 */
    fun connectRequest(host: String, port: Int): ByteArray {
        val clean = host.trim().trim('[', ']')
        val out = ByteArrayOutputStream()
        out.write(VERSION)
        out.write(CMD_CONNECT)
        out.write(0x00)
        when {
            isIpv4Literal(clean) -> {
                out.write(ATYP_IPV4)
                clean.split('.').forEach { out.write(it.toInt()) }
            }
            clean.contains(':') -> {
                out.write(ATYP_IPV6)
                out.write(java.net.InetAddress.getByName(clean).address)
            }
            else -> {
                val domain = clean.toByteArray(Charsets.UTF_8)
                require(domain.size <= 255) { "域名过长" }
                out.write(ATYP_DOMAIN)
                out.write(domain.size)
                out.write(domain)
            }
        }
        out.write(port ushr 8 and 0xFF)
        out.write(port and 0xFF)
        return out.toByteArray()
    }

    fun isIpv4Literal(host: String): Boolean =
        host.matches(Regex("^[0-9]{1,3}(\\.[0-9]{1,3}){3}$")) && host.split('.').all {
            it.toIntOrNull()?.let { part -> part in 0..255 } == true
        }

    /** 把 SOCKS5 应答 REP 码翻译成可读原因 */
    fun failureForReply(reply: Int): Pair<ProxyFailureReason, String> = when (reply) {
        0x01 -> ProxyFailureReason.PROXY_PROTOCOL_ERROR to "代理返回：一般性失败"
        0x02 -> ProxyFailureReason.PROXY_PROTOCOL_ERROR to "代理返回：规则不允许该连接"
        0x03 -> ProxyFailureReason.NETWORK_UNREACHABLE to "代理返回：网络不可达"
        0x04 -> ProxyFailureReason.HOST_UNREACHABLE to "代理返回：目标主机不可达"
        0x05 -> ProxyFailureReason.CONNECTION_REFUSED to "代理返回：目标端口拒绝连接"
        0x06 -> ProxyFailureReason.PROXY_PROTOCOL_ERROR to "代理返回：TTL 过期"
        0x07 -> ProxyFailureReason.PROXY_PROTOCOL_ERROR to "代理返回：不支持 CONNECT 命令"
        0x08 -> ProxyFailureReason.ADDRESS_NOT_SUPPORTED to "代理返回：不支持该地址类型"
        else -> ProxyFailureReason.PROXY_PROTOCOL_ERROR to "代理返回未知错误码 $reply"
    }
}
