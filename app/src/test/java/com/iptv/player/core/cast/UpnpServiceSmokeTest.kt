package com.iptv.player.core.cast

import org.fourthline.cling.UpnpServiceImpl
import org.junit.Assert.assertNotNull
import org.junit.Test

/**
 * 冒烟测试：确认用自定义配置可以真正启动 UpnpServiceImpl，
 * 不依赖 Android 上不存在的 com.sun.net.httpserver。
 */
class UpnpServiceSmokeTest {

    @Test
    fun `upnp service starts and shuts down`() {
        val service = UpnpServiceImpl(CastUpnpServiceConfiguration())
        try {
            assertNotNull(service.registry)
            assertNotNull(service.controlPoint)
        } finally {
            service.shutdown()
        }
    }
}
