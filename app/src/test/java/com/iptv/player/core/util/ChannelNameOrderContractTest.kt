package com.iptv.player.core.util

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

/**
 * 频道名比较器必须是严格全序：只要违反传递性，几千个频道一起排序时 TimSort 会直接抛
 * IllegalArgumentException("Comparison method violates its general contract")，
 * 表现就是一进首页就闪退。这里用真实频道名做穷举 + 随机串做压力验证。
 */
class ChannelNameOrderContractTest {

    private val realNames = listOf(
        "CCTV-1 综合", "CCTV1", "CCTV2", "CCTV10", "CCTV-1高清", "CCTV5+ 体育赛事",
        "辽宁卫视", "辽宁卫视4K", "辽宁卫视高清", "湖南卫视", "湖南卫视HD",
        "江苏卫视", "江苏卫视超清", "cctv1", "cctv1 综合", " CCTV-1 ", "cctv1综合",
        "上海纪实人文4K", "上海纪实人文", "凤凰卫视中文台", "鳳凰衛視中文台",
        "频道1", "频道01", "频道001", "频道1 高清", "频道10",
        "4K超高清试验频道", "CGTN", "CGTN Documentary", "cgtn documentary",
        "IPTV1", "IPTV02", "IPTV 010", "A", "a", "A1", "a01", "A001B", "A1B"
    )

    private fun checkTotalOrder(names: List<String>) {
        // 反对称性
        for (a in names) for (b in names) {
            val ab = ChannelNameOrder.compare(a, b)
            val ba = ChannelNameOrder.compare(b, a)
            assertEquals("compare($a,$b) 与 compare($b,$a) 必须相反", -Integer.signum(ab), Integer.signum(ba))
        }
        // 传递性
        for (a in names) for (b in names) for (c in names) {
            if (ChannelNameOrder.compare(a, b) <= 0 && ChannelNameOrder.compare(b, c) <= 0) {
                assertTrue(
                    "传递性失败: $a <= $b <= $c",
                    ChannelNameOrder.compare(a, c) <= 0
                )
            }
        }
        // 真排一遍，绝不能抛异常
        names.sortedWith(ChannelNameOrder)
    }

    @Test
    fun `真实频道名集合满足全序`() {
        checkTotalOrder(realNames)
    }

    @Test
    fun `随机噪声名字也满足全序且不抛异常`() {
        val random = Random(20261207)
        val alphabet = "CCTVABab019 -_·高清超清4K凤凰卫视综合"
        repeat(4) {
            val names = List(45) {
                buildString {
                    repeat(random.nextInt(1, 9)) { append(alphabet[random.nextInt(alphabet.length)]) }
                }
            }
            checkTotalOrder(names)
        }
    }

    @Test
    fun `自然序仍按数字大小排`() {
        val sorted = listOf("CCTV10", "CCTV1", "CCTV9", "CCTV2").sortedWith(ChannelNameOrder)
        assertEquals(listOf("CCTV1", "CCTV2", "CCTV9", "CCTV10"), sorted)
    }
}
