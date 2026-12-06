package com.iptv.player.ui.navigation

/** 页面路由集中管理，避免散落的字符串 */
object Routes {
    const val CHANNEL = "channel"
    const val ADD = "add"
    const val ADD_AUTO = "add/auto"
    const val ADD_WEB = "add/web"
    const val ADD_RADIO = "add/radio"
    const val RADIO = "radio"
    const val CONFIG = "config"
    const val PROFILE = "profile"

    const val FAVORITES = "favorites"
    const val SHUA = "shua"
    const val HISTORY = "history"
    const val ABOUT = "about"
    const val PROXY = "proxy"
    const val PROFILE_VIEW = "profile/view"
    const val PROFILE_LANGUAGE = "profile/language"
    const val PROFILE_DECODER = "profile/decoder"
    const val PROFILE_LOGO = "profile/logo"
    const val PROFILE_WEATHER = "profile/weather"
    const val PROFILE_AI_SUBTITLE = "profile/ai-subtitle"

    val topLevel: Set<String> = setOf(CHANNEL, RADIO, ADD, CONFIG, PROFILE, FAVORITES, SHUA)
}
