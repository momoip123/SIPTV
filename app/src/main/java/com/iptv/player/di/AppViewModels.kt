package com.iptv.player.di

import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewmodel.CreationExtras
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.lifecycle.ViewModel
import com.iptv.player.IptvApplication
import com.iptv.player.feature.channel.ChannelViewModel
import com.iptv.player.feature.channel.HeaderInfoViewModel
import com.iptv.player.feature.config.ConfigViewModel
import com.iptv.player.feature.player.PlayerViewModel
import com.iptv.player.feature.profile.ProfileViewModel
import com.iptv.player.feature.radio.RadioViewModel
import com.iptv.player.feature.source.AddSourceViewModel
import com.iptv.player.feature.source.AddWebChannelViewModel

private fun CreationExtras.app(): IptvApplication =
    this[ViewModelProvider.AndroidViewModelFactory.APPLICATION_KEY] as IptvApplication

private inline fun <reified T : ViewModel> containerFactory(
    crossinline create: (AppContainer) -> T
): ViewModelProvider.Factory = viewModelFactory {
    initializer { create(app().container) }
}

object AppViewModels {
    val channel: ViewModelProvider.Factory = containerFactory {
        ChannelViewModel(
            it.channelRepository,
            it.sourceRepository,
            it.settings,
            it.epgRepository,
            it.localLogos
        )
    }

    val headerInfo: ViewModelProvider.Factory = containerFactory {
        HeaderInfoViewModel(it.context, it.settings)
    }

    val addSource: ViewModelProvider.Factory = containerFactory {
        AddSourceViewModel(it)
    }

    val addAutoSource: ViewModelProvider.Factory = containerFactory {
        AddSourceViewModel(it, sourceType = com.iptv.player.domain.model.SourceType.AUTO_M3U)
    }

    val addRadioSource: ViewModelProvider.Factory = containerFactory {
        AddSourceViewModel(it, sourceType = com.iptv.player.domain.model.SourceType.RADIO)
    }

    val radio: ViewModelProvider.Factory = containerFactory {
        RadioViewModel(it.channelRepository)
    }

    val addWebChannel: ViewModelProvider.Factory = containerFactory {
        AddWebChannelViewModel(it.sourceRepository)
    }

    val config: ViewModelProvider.Factory = containerFactory {
        ConfigViewModel(it.sourceRepository, it.epgRepository, it.channelRepository, it.settings)
    }


    val player: ViewModelProvider.Factory = containerFactory {
        PlayerViewModel(
            container = it,
            channelRepository = it.channelRepository,
            epgRepository = it.epgRepository,
            settingsDataStore = it.settings
        )
    }

    val profile: ViewModelProvider.Factory = containerFactory {
        ProfileViewModel(
            sourceRepository = it.sourceRepository,
            channelRepository = it.channelRepository,
            settings = it.settings,
            epgRepository = it.epgRepository,
            localLogos = it.localLogos
        )
    }
}
