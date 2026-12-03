package com.iptv.player.feature.shua

import com.iptv.player.domain.model.Channel

/**
 * 「刷一刷」频道队列。
 *
 * 每轮把当前源的频道完整打乱一次，保证一轮内不重复；轮与轮之间
 * 交换首个元素，避免上一轮最后一个频道和下一轮第一个频道连播。
 */
object ShuaShuaFeed {

    const val DEFAULT_CYCLES = 12

    fun build(channels: List<Channel>, cycles: Int = DEFAULT_CYCLES): List<Channel> {
        val unique = channels.distinctBy { it.id }
        if (unique.isEmpty()) return emptyList()
        if (unique.size == 1) return unique

        val result = ArrayList<Channel>(unique.size * cycles.coerceAtLeast(1))
        var lastId: Long? = null
        repeat(cycles.coerceAtLeast(1)) {
            val shuffled = unique.shuffled().toMutableList()
            if (shuffled.first().id == lastId) {
                val swapIndex = if (shuffled.size > 2) (1 until shuffled.size).random() else 1
                val first = shuffled[0]
                shuffled[0] = shuffled[swapIndex]
                shuffled[swapIndex] = first
            }
            result.addAll(shuffled)
            lastId = shuffled.last().id
        }
        return result
    }
}
