package com.iptv.player.core.util

import com.iptv.player.data.parser.M3uParser
import com.iptv.player.domain.model.Channel
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class CatchupResolverTest {

    private fun channel(
        url: String = "http://example.com/live/1.m3u8",
        catchup: String? = null,
        catchupSource: String? = null,
        catchupDays: Int? = null
    ) = Channel(
        id = 1L,
        sourceId = 1L,
        groupId = null,
        groupName = null,
        name = "CCTV-1",
        logoUrl = null,
        streamUrl = url,
        tvgId = "cctv1",
        tvgName = null,
        epgChannelId = null,
        isFavorite = false,
        orderIndex = 0,
        catchup = catchup,
        catchupSource = catchupSource,
        catchupDays = catchupDays
    )

    private fun stamp(millis: Long, pattern: String = "yyyyMMddHHmmss"): String =
        SimpleDateFormat(pattern, Locale.US).format(Date(millis))

    @Test
    fun `append 模板拼在直播地址后面并替换北京时间`() {
        val start = 1_800_000_000_000L
        val end = start + 30 * 60 * 1000L
        val url = CatchupResolver.urlFor(
            channel(
                catchup = "append",
                catchupSource = "?playseek=\${(b)yyyyMMddHHmmss}-\${(e)yyyyMMddHHmmss}"
            ),
            start,
            end
        )
        assertEquals(
            "http://example.com/live/1.m3u8?playseek=" + stamp(start) + "-" + stamp(end),
            url
        )
    }

    @Test
    fun `直播地址已带参数时用 and 连接`() {
        val start = 1_800_000_000_000L
        val end = start + 60_000L
        val url = CatchupResolver.urlFor(
            channel(
                url = "http://example.com/live/1.m3u8?token=abc",
                catchupSource = "?playseek=\${(b)yyyyMMddHHmmss}-\${(e)yyyyMMddHHmmss}"
            ),
            start,
            end
        )
        assertNotNull(url)
        assertTrue(url!!.startsWith("http://example.com/live/1.m3u8?token=abc&playseek="))
        assertFalse(url.contains("?token=abc?playseek"))
    }

    @Test
    fun `PLTV 时移地址没有 catchup 标签时按默认 playseek 模板回看`() {
        val start = 1_800_000_000_000L
        val end = start + 45 * 60 * 1000L
        val url = CatchupResolver.urlFor(
            channel(url = "http://sxydajtvlive.sx.chinamobile.com/PLTV/-/224/3221225655/1.m3u8"),
            start,
            end
        )
        assertEquals(
            "http://sxydajtvlive.sx.chinamobile.com/PLTV/-/224/3221225655/1.m3u8" +
                "?playseek=" + stamp(start) + "-" + stamp(end),
            url
        )
    }

    @Test
    fun `rtsp smil 时移源同样生成回看地址`() {
        val start = 1_800_000_000_000L
        val url = CatchupResolver.urlFor(
            channel(url = "rtsp://125.88.53.199/PLTV/88888905/224/3221230333/634028316.smil"),
            start,
            start + 30 * 60 * 1000L
        )
        assertNotNull(url)
        assertTrue(url!!.endsWith("?playseek=" + stamp(start) + "-" + stamp(start + 30 * 60 * 1000L)))
    }

    @Test
    fun `start end 秒级占位符模板同样可用`() {
        val start = 1_800_000_000_000L
        val end = start + 60 * 60 * 1000L
        val url = CatchupResolver.urlFor(
            channel(
                url = "http://hd.example.com/PLTV/1/index.m3u8",
                catchupSource = "?utc=\${start}&lutc=\${end}"
            ),
            start,
            end
        )
        assertEquals(
            "http://hd.example.com/PLTV/1/index.m3u8?utc=" + (start / 1000) + "&lutc=" + (end / 1000),
            url
        )
    }

    @Test
    fun `catchup default 的绝对地址模板直接替换后使用`() {
        val start = 1_800_000_000_000L
        val url = CatchupResolver.urlFor(
            channel(
                url = "rtsp://10.0.0.1/PLTV/1.smil",
                catchup = "default",
                catchupSource = "http://tvod.example.com/play/1.m3u8?starttime=\${(b)yyyyMMddHHmmss}"
            ),
            start,
            start + 30 * 60 * 1000L
        )
        assertEquals(
            "http://tvod.example.com/play/1.m3u8?starttime=" + stamp(start),
            url
        )
    }

    @Test
    fun `运营商域名下的源自动识别为可回看`() {
        assertTrue(
            CatchupResolver.supports(
                "http://sxydajtvlive.sx.chinamobile.com/live/3221225655/1.m3u8",
                null
            )
        )
        assertTrue(
            CatchupResolver.supports("rtsp://125.88.53.199/live/634028316.smil", null)
        )
        assertFalse(
            CatchupResolver.supports("https://cdn.example.com/live/news.m3u8", null)
        )
    }

    @Test
    fun `普通组播地址不可回看`() {
        val ch = channel(url = "udp://239.1.1.1:5140")
        assertFalse(CatchupResolver.supports(ch))
        assertNull(CatchupResolver.urlFor(ch, 1L, 2L))
    }

    @Test
    fun `正在播出的节目不给回看 超出窗口的也不给`() {
        val now = System.currentTimeMillis()
        val ch = channel(
            url = "http://example.com/PLTV/1.m3u8",
            catchupDays = 3
        )
        // 还没结束
        assertFalse(CatchupResolver.canReplay(ch, now + 60_000L, now))
        // 刚结束
        assertTrue(CatchupResolver.canReplay(ch, now - 60_000L, now))
        // 超过 3 天窗口
        val fourDays = 4L * 24 * 60 * 60 * 1000
        assertFalse(CatchupResolver.canReplay(ch, now - fourDays, now))
    }

    @Test
    fun `回看占位符正则里没有孤立的右花括号（Android ICU 会抛 PatternSyntaxException）`() {
        val pattern = CatchupResolver.placeholderPattern
        pattern.forEachIndexed { index, ch ->
            if (ch == '}') {
                assertTrue(
                    "index $index 的 } 没有转义：$pattern",
                    index > 0 && pattern[index - 1] == '\\'
                )
            }
        }
    }

    @Test
    fun `M3U 解析出 catchup 三个属性`() {
        val raw = "#EXTM3U\n" +
            "#EXTINF:-1 tvg-id=\"cctv1\" catchup=\"append\" catchup-days=\"7\" " +
            "catchup-source=\"?playseek=\${(b)yyyyMMddHHmmss}-\${(e)yyyyMMddHHmmss}\",CCTV-1\n" +
            "http://example.com/live/1.m3u8"
        val parsed = M3uParser().parse(raw).channels.single()
        assertEquals("append", parsed.catchup)
        assertEquals(7, parsed.catchupDays)
        assertEquals(
            "?playseek=\${(b)yyyyMMddHHmmss}-\${(e)yyyyMMddHHmmss}",
            parsed.catchupSource
        )
    }

    @Test
    fun `tvg-rec 作为回看天数的兜底`() {
        val raw = """
            #EXTM3U
            #EXTINF:-1 tvg-id="cctv1" catchup="append" tvg-rec="3",CCTV-1
            http://example.com/live/1.m3u8
        """.trimIndent()
        val parsed = M3uParser().parse(raw).channels.single()
        assertEquals(3, parsed.catchupDays)
    }

    @Test
    fun `占位符正则不含 ICU 会拒绝的孤立右花括号`() {
        // Android 17 的 ICU 正则引擎把顶层未转义的 `}` 判为语法错误，
        // 这三个正则在 object 初始化时编译，一旦抛错整类初始化失败会让播放页崩溃。
        val pattern = CatchupResolver.placeholderPattern
        pattern.forEachIndexed { index, c ->
            if (c == '}') {
                assertTrue("index $index 的 } 未转义", index > 0 && pattern[index - 1] == '\\')
            }
        }
        assertTrue(Regex(pattern).containsMatchIn("\${(b)yyyyMMddHHmmss}"))
    }
}
