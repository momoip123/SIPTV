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
}
