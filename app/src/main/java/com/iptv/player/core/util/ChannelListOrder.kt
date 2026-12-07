package com.iptv.player.core.util

import com.iptv.player.domain.model.Channel

/**
 * 频道列表顺序。
 *
 * 频道页的「全部」和播放页的上一台/下一台共用这一套规则，保证播放顺序就是用户在
 * 频道页看到的顺序：
 * 1. 源文件里真写了分组的（txt 的 `xx,#genre#`、m3u 的 group-title）排前面，
 *    按在源文件里出现的顺序；
 * 2. 没写分组、自动补出来的分类（按源名）排后面；
 * 3. 组内按自然序：CCTV1 → CCTV2 → CCTV10。
 */
object ChannelListOrder {

    /** 分类栏顺序：真分组在前、自动补的在后 */
    fun groups(channels: List<Channel>): List<String> {
        val explicit = LinkedHashSet<String>()
        val implicit = LinkedHashSet<String>()
        for (channel in channels) {
            val group = channel.groupName?.trim().orEmpty()
            if (group.isEmpty()) continue
            if (channel.groupImplicit) implicit += group else explicit += group
        }
        implicit.removeAll(explicit)
        return (explicit + implicit).toList()
    }

    /** 按「分类顺序 + 组内自然序」排整份列表 */
    fun order(channels: List<Channel>): List<Channel> {
        val index = groups(channels).withIndex().associate { (i, group) -> group to i }
        return channels.sortedWith { a, b ->
            val ga = index[a.groupName?.trim().orEmpty()] ?: Int.MAX_VALUE
            val gb = index[b.groupName?.trim().orEmpty()] ?: Int.MAX_VALUE
            if (ga != gb) ga.compareTo(gb) else ChannelNameOrder.compare(a.name, b.name)
        }
    }
}
