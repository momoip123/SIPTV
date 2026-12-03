package com.iptv.player.feature.config

import kotlin.math.roundToInt

/**
 * 把拖动像素偏移换算成落点索引。
 *
 * 卡片在列表中的垂直步长固定为 [itemHeightPx]；偏移超过半张卡才跨一格，
 * 所以拖动过程中不会提前换位，松手时结果与卡片实际停下的位置一致。
 */
internal fun dragTargetIndex(
    fromIndex: Int,
    dragOffsetPx: Float,
    itemHeightPx: Float,
    lastIndex: Int
): Int {
    if (lastIndex < 0) return 0
    if (fromIndex !in 0..lastIndex) return fromIndex.coerceIn(0, lastIndex)
    if (itemHeightPx <= 0f) return fromIndex
    val steps = (dragOffsetPx / itemHeightPx).roundToInt()
    return (fromIndex + steps).coerceIn(0, lastIndex)
}
