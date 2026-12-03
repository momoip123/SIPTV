package com.iptv.player.di

import android.content.Context
import com.iptv.player.data.local.IptvDatabase
import com.iptv.player.data.local.SettingsDataStore
import com.iptv.player.data.logo.LocalLogoStore
import com.iptv.player.data.proxy.ProxyStore
import com.iptv.player.data.network.SourceDownloader
import com.iptv.player.data.repository.ChannelRepositoryImpl
import com.iptv.player.data.repository.EpgRepositoryImpl
import com.iptv.player.data.repository.SourceRepositoryImpl
import com.iptv.player.domain.repository.ChannelRepository
import com.iptv.player.domain.repository.EpgRepository
import com.iptv.player.domain.repository.SourceRepository

/**
 * 轻量依赖注入容器（Application 作用域）。
 *
 * 说明：项目规模下使用手写容器而非 Hilt，避免注解处理器带来的构建复杂度，
 * 同时保持“接口 + 实现”的分层，便于后续替换为 Hilt 或其他 DI 框架。
 */
class AppContainer(context: Context) {

    private val appContext: Context = context.applicationContext

    val context: Context get() = appContext

    private val database: IptvDatabase by lazy { IptvDatabase.get(appContext) }

    val downloader: SourceDownloader by lazy { SourceDownloader() }

    val settings: SettingsDataStore by lazy { SettingsDataStore(appContext) }

    val localLogos: LocalLogoStore by lazy { LocalLogoStore(appContext, settings) }

    val proxies: ProxyStore by lazy { ProxyStore(settings) }

    val sourceRepository: SourceRepository by lazy {
        SourceRepositoryImpl(appContext, database, downloader)
    }

    val channelRepository: ChannelRepository by lazy {
        ChannelRepositoryImpl(database)
    }

    val epgRepository: EpgRepository by lazy {
        EpgRepositoryImpl(appContext, database, downloader)
    }

    val databaseInstance: IptvDatabase get() = database
}
