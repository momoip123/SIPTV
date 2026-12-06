package com.iptv.player.core.util

import java.util.Locale

/**
 * 给「没有分组信息」的频道猜一个分类。
 *
 * M3U 里很多源不带 group-title，或者只给了一部分频道写了分组；多个源同时启用后，
 * 这些频道只能落在「全部」里，等于没有分类。这里按频道名做一次保守的归类：
 * 先认明确的频道类型（体育/电影/新闻…），再认 CCTV/卫视/港澳台，最后把
 * 各种「xx 综合」这类地方台收进「地方频道」，实在认不出才归到「其他」。
 */
internal object ChannelGroupGuesser {

    const val GROUP_CCTV = "央视"
    const val GROUP_SATELLITE = "卫视"
    const val GROUP_HK_MO_TW = "港澳台"
    const val GROUP_SPORTS = "体育"
    const val GROUP_MOVIE = "影视"
    const val GROUP_NEWS = "新闻"
    const val GROUP_FINANCE = "财经"
    const val GROUP_KIDS = "少儿"
    const val GROUP_DOCUMENTARY = "纪录"
    const val GROUP_MUSIC = "音乐"
    const val GROUP_EDUCATION = "科教"
    const val GROUP_LOCAL = "地方频道"
    const val GROUP_OTHER = "其他"

    /** 顺序即优先级：先匹配具体类型，再匹配「央视 / 卫视」这类大分类 */
    private val rules: List<Pair<String, List<String>>> = listOf(
        GROUP_SPORTS to listOf(
            "体育", "足球", "篮球", "赛事", "高尔夫", "网球", "搏击", "格斗", "电竞", "espn", "sport"
        ),
        GROUP_MOVIE to listOf(
            "电影", "影视", "剧场", "影院", "美剧", "韩剧", "剧集", "hbo", "cinema", "star movies"
        ),
        GROUP_KIDS to listOf("少儿", "卡通", "动漫", "儿童", "动画", "cartoon", "kids", "nick"),
        GROUP_DOCUMENTARY to listOf("纪录", "纪实", "探索", "discovery", "地理", "人文"),
        GROUP_MUSIC to listOf("音乐", "music", "演唱会", "歌舞", "戏曲"),
        GROUP_FINANCE to listOf("财经", "经济", "股市", "证券", "理财", "business", "finance"),
        GROUP_NEWS to listOf("新闻", "资讯", "news", "环球"),
        GROUP_EDUCATION to listOf("科教", "教育", "课堂", "学堂", "公开课"),
        GROUP_CCTV to listOf("cctv", "央视", "中央电视", "cgtn"),
        GROUP_SATELLITE to listOf("卫视"),
        GROUP_HK_MO_TW to listOf(
            "凤凰", "tvb", "香港", "澳门", "澳视", "台湾", "中天", "东森", "三立", "tvbs", "viu", "now"
        ),
        GROUP_LOCAL to listOf("综合", "都市", "生活", "公共", "城市", "县", "区", "市")
    )

    /** 猜不到明确分类时返回「其他」，保证没有分组的频道也能出现在分组 Tab 里 */
    fun guess(channelName: String): String {
        val name = channelName.trim().lowercase(Locale.ROOT)
        if (name.isEmpty()) return GROUP_OTHER
        rules.forEach { (group, keywords) ->
            if (keywords.any { keyword -> name.contains(keyword) }) return group
        }
        return GROUP_OTHER
    }
}
