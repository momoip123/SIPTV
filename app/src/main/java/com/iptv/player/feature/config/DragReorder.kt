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

/**
 * 拖动期间其他卡片的让位位移：
 * - 向下拖：原位置之后的卡片上移一格；
 * - 向上拖：目标位置到原位置之前的卡片下移一格；
 * - 被拖动卡片自身不做让位位移。
 */
internal fun reorderOffsetForIndex(
    index: Int,
    fromIndex: Int,
    targetIndex: Int,
    itemHeightPx: Float
): Float {
    if (fromIndex < 0 || targetIndex < 0 || index == fromIndex) return 0f
    if (fromIndex < targetIndex && index in (fromIndex + 1)..targetIndex) return -itemHeightPx
    if (fromIndex > targetIndex && index in targetIndex until fromIndex) return itemHeightPx
    return 0f
}
