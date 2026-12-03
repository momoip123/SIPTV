package com.iptv.player.feature.config

import org.junit.Assert.assertEquals
import org.junit.Test

class DragReorderTest {

    private val itemHeight = 60f

    @Test
    fun `less than half card keeps original index`() {
        assertEquals(2, dragTargetIndex(2, 29f, itemHeight, 5))
        assertEquals(2, dragTargetIndex(2, -29f, itemHeight, 5))
    }

    @Test
    fun `half card moves one slot`() {
        assertEquals(3, dragTargetIndex(2, 31f, itemHeight, 5))
        assertEquals(1, dragTargetIndex(2, -31f, itemHeight, 5))
    }

    @Test
    fun `large drag lands directly on target`() {
        assertEquals(5, dragTargetIndex(2, 200f, itemHeight, 5))
    }

    @Test
    fun `drag past ends clamps to list bounds`() {
        assertEquals(0, dragTargetIndex(2, -400f, itemHeight, 5))
        assertEquals(5, dragTargetIndex(2, 400f, itemHeight, 5))
    }

    @Test
    fun `same position and empty list are safe`() {
        assertEquals(2, dragTargetIndex(2, 0f, itemHeight, 5))
        assertEquals(0, dragTargetIndex(0, 30f, itemHeight, -1))
    }

    @Test
    fun `cards below move up while dragging down`() {
        assertEquals(-60f, reorderOffsetForIndex(1, 0, 2, itemHeight))
        assertEquals(-60f, reorderOffsetForIndex(2, 0, 2, itemHeight))
        assertEquals(0f, reorderOffsetForIndex(3, 0, 2, itemHeight))
    }

    @Test
    fun `cards above move down while dragging up`() {
        assertEquals(60f, reorderOffsetForIndex(0, 2, 0, itemHeight))
        assertEquals(60f, reorderOffsetForIndex(1, 2, 0, itemHeight))
        assertEquals(0f, reorderOffsetForIndex(2, 2, 0, itemHeight))
    }

    @Test
    fun `dragged card and unchanged target do not shift`() {
        assertEquals(0f, reorderOffsetForIndex(2, 2, 2, itemHeight))
        assertEquals(0f, reorderOffsetForIndex(-1, -1, 0, itemHeight))
    }
}
