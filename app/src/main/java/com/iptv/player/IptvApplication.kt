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
        container = AppContainer(this)
    }
}
