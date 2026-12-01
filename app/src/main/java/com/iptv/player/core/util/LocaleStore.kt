package com.iptv.player.core.util

import android.content.Context

/**
 * 应用语言的本地存储。
 *
 * 用独立 SharedPreferences 同步读写，保证 Activity 在 attachBaseContext 阶段
 * 就能拿到目标语言，而不必等 DataStore 的异步流。
 */
object LocaleStore {

    private const val FILE = "iptv_locale"
    private const val KEY = "app_language"

    fun read(context: Context): String =
        prefs(context).getString(KEY, AppLanguage.SYSTEM) ?: AppLanguage.SYSTEM

    fun write(context: Context, tag: String) {
        prefs(context).edit().putString(KEY, tag).apply()
    }

    private fun prefs(context: Context) =
        context.getSharedPreferences(FILE, Context.MODE_PRIVATE)
}
