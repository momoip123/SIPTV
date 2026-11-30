package com.iptv.player.ui.navigation

/** 页面路由集中管理，避免散落的字符串 */
object Routes {
    const val CHANNEL = "channel"
    const val ADD = "add"
    const val CONFIG = "config"
    const val PROFILE = "profile"

    const val FAVORITES = "favorites"
    const val HISTORY = "history"
    const val ABOUT = "about"

    private const val EPG_MAPPING_BASE = "epg_mapping"
    const val EPG_MAPPING = "$EPG_MAPPING_BASE?sourceId={sourceId}"

    fun epgMapping(sourceId: Long?): String =
        "$EPG_MAPPING_BASE?sourceId=${sourceId ?: -1L}"

    val topLevel: Set<String> = setOf(CHANNEL, ADD, CONFIG, PROFILE)
}
