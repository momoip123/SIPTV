package com.iptv.player.feature.channel

import org.junit.Assert.assertEquals
import org.junit.Test

class WeatherTextTest {

    @Test
    fun `clear and cloudy codes return Chinese descriptions`() {
        assertEquals("晴", weatherDescription(0))
        assertEquals("少云", weatherDescription(1))
        assertEquals("多云", weatherDescription(2))
        assertEquals("阴", weatherDescription(3))
    }

    @Test
    fun `rain snow and thunder codes return Chinese descriptions`() {
        assertEquals("小雨", weatherDescription(61))
        assertEquals("大雨", weatherDescription(65))
        assertEquals("小雪", weatherDescription(71))
        assertEquals("大雪", weatherDescription(75))
        assertEquals("雷阵雨", weatherDescription(95))
        assertEquals("强雷暴伴冰雹", weatherDescription(99))
    }

    @Test
    fun `unknown code falls back to cloudy instead of blank`() {
        assertEquals("多云", weatherDescription(123))
        assertEquals("多云", weatherDescription(-1))
    }
}
