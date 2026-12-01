package com.iptv.player.core.util

import android.content.Context
import android.content.ContextWrapper
import android.content.res.Configuration
import android.os.LocaleList
import java.util.Locale

/**
 * 把目标语言写进 Context 的资源配置，Compose 里的 stringResource 会直接读到该语言。
 * 「跟随系统」时不做任何改写。
 */
fun Context.wrapLocale(tag: String): Context {
    if (tag == AppLanguage.SYSTEM) return this
    val locale = tag.toLocale()
    Locale.setDefault(locale)
    val config = Configuration(resources.configuration)
    config.setLocales(LocaleList(locale))
    config.setLayoutDirection(locale)
    return createConfigurationContext(config)
}

internal fun String.toLocale(): Locale = when (this) {
    "zh-CN" -> Locale.SIMPLIFIED_CHINESE
    "zh-TW" -> Locale.TRADITIONAL_CHINESE
    else -> Locale.forLanguageTag(this)
}

/** 从任意 Context 向上找到 Activity，便于切换语言后重建界面 */
fun Context.findActivity(): android.app.Activity? {
    var ctx: Context? = this
    while (ctx is ContextWrapper) {
        if (ctx is android.app.Activity) return ctx
        ctx = ctx.baseContext
    }
    return null
}
