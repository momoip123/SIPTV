package com.iptv.player.ui.navigation

/** 页面路由集中管理，避免散落的字符串 */
object Routes {
    const val CHANNEL = "channel"
    const val ADD = "add"
    const val CONFIG = "config"
    const val PROFILE = "profile"

    const val FAVORITES = "favorites"
    const val SHUA = "shua"
    const val HISTORY = "history"
    const val ABOUT = "about"
    const val PROXY = "proxy"

    val topLevel: Set<String> = setOf(CHANNEL, ADD, CONFIG, PROFILE, FAVORITES, SHUA)
}
