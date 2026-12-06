package com.iptv.player.data.repository

import com.iptv.player.data.local.entity.ChannelEntity
import com.iptv.player.data.local.entity.ChannelGroupEntity
import com.iptv.player.data.local.entity.EpgChannelEntity
import com.iptv.player.data.local.entity.EpgProgramEntity
import com.iptv.player.data.local.entity.EpgSourceEntity
import com.iptv.player.data.local.entity.LiveSourceEntity
import com.iptv.player.data.local.entity.PlaybackHistoryEntity
import com.iptv.player.domain.model.Channel
import com.iptv.player.domain.model.ChannelGroup
import com.iptv.player.domain.model.EpgChannel
import com.iptv.player.domain.model.EpgProgram
import com.iptv.player.domain.model.EpgSource
import com.iptv.player.domain.model.LiveSource
import com.iptv.player.domain.model.PlaybackRecord
import com.iptv.player.domain.model.SourceType

internal fun LiveSourceEntity.toDomain(): LiveSource = LiveSource(
    id = id,
    name = name,
    type = runCatching { SourceType.valueOf(type) }.getOrDefault(SourceType.TEXT),
    url = url,
    fileName = fileName,
    channelCount = channelCount,
    enabled = enabled,
    isDefault = isDefault,
    epgSourceId = epgSourceId,
    updatedAt = updatedAt,
    userAgent = userAgent
)

internal fun ChannelGroupEntity.toDomain(): ChannelGroup = ChannelGroup(
    id = id,
    sourceId = sourceId,
    name = name,
    channelCount = channelCount
)

internal fun ChannelEntity.toDomain(
    groupName: String?,
    sourceName: String = ""
): Channel = Channel(
    id = id,
    sourceId = sourceId,
    sourceName = sourceName,
    groupId = groupId,
    groupName = groupName,
    name = name,
    logoUrl = logoUrl,
    streamUrl = streamUrl,
    tvgId = tvgId,
    tvgName = tvgName,
    epgChannelId = epgChannelId,
    isFavorite = isFavorite,
    orderIndex = orderIndex,
    catchup = catchup,
    catchupSource = catchupSource,
    catchupDays = catchupDays
)

internal fun EpgSourceEntity.toDomain(): EpgSource = EpgSource(
    id = id,
    name = name,
    url = url,
    enabled = enabled,
    isDefault = isDefault,
    channelCount = channelCount,
    programCount = programCount,
    updatedAt = updatedAt
)

internal fun EpgChannelEntity.toDomain(): EpgChannel = EpgChannel(
    id = id,
    epgSourceId = epgSourceId,
    channelId = channelId,
    displayName = displayName,
    iconUrl = iconUrl
)

internal fun EpgProgramEntity.toDomain(): EpgProgram = EpgProgram(
    id = id,
    channelId = channelId,
    title = title,
    description = description,
    startTime = startTime,
    endTime = endTime,
    channelName = channelName
)

internal fun PlaybackHistoryEntity.toDomain(): PlaybackRecord = PlaybackRecord(
    id = id,
    channelId = channelId,
    channelName = channelName,
    channelLogo = channelLogo,
    sourceId = sourceId,
    lastWatchedAt = lastWatchedAt,
    watchDurationMs = watchDurationMs,
    playCount = playCount
)
