package com.iptv.player.feature.radio

/** 收音机播放阶段：UI 只认这几种，不再直接读播放器内部状态 */
enum class RadioPlaybackPhase {
    /** 出错（地址失效、解码失败等） */
    ERROR,

    /** 正在缓冲 */
    BUFFERING,

    /** 正在播 */
    PLAYING,

    /** 已暂停 */
    PAUSED,

    /** 空闲：还没准备或已停止 */
    IDLE
}

/**
 * 把播放器的 `isPlaying / playbackState / 是否有错误` 折算成界面阶段。
 * 常量与 media3 `Player.STATE_*` 一致，单独定义是为了能纯 JVM 单测。
 */
object RadioPlaybackStatus {

    const val STATE_IDLE = 1
    const val STATE_BUFFERING = 2
    const val STATE_READY = 3
    const val STATE_ENDED = 4

    fun phase(
        isPlaying: Boolean,
        playbackState: Int,
        hasError: Boolean
    ): RadioPlaybackPhase = when {
        hasError -> RadioPlaybackPhase.ERROR
        playbackState == STATE_BUFFERING -> RadioPlaybackPhase.BUFFERING
        isPlaying -> RadioPlaybackPhase.PLAYING
        playbackState == STATE_IDLE || playbackState == STATE_ENDED -> RadioPlaybackPhase.IDLE
        else -> RadioPlaybackPhase.PAUSED
    }
}
