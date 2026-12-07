package com.iptv.player

import android.app.Application
import com.iptv.player.core.util.CrashLogger
import com.iptv.player.di.AppContainer

class IptvApplication : Application() {

    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        CrashLogger.install(this)
        // 上次如果是原生崩溃/被系统杀进程，用户下次打开时这里就能留下死因
        CrashLogger.recordPreviousExits(this)
        container = AppContainer(this)
    }
}
