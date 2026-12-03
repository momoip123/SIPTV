package com.iptv.player.feature.channel

import org.junit.Assert.assertEquals
import org.junit.Test

class WeatherApiUrlTest {

    @Test
    fun `replaces lat and lon placeholders`() {
        assertEquals(
            "https://api.example.com/weather?lat=22.5&lon=114.1",
            buildWeatherUrl("https://api.example.com/weather?lat={lat}&lon={lon}", 22.5, 114.1)
        )
    }

    @Test
    fun `replaces long placeholders`() {
        assertEquals(
            "https://api.example.com/weather?latitude=22.5&longitude=114.1",
            buildWeatherUrl(
                "https://api.example.com/weather?latitude={latitude}&longitude={longitude}",
                22.5,
                114.1
            )
        )
    }

    @Test
    fun `appends both coordinates when no placeholder`() {
        assertEquals(
            "https://api.example.com/weather?latitude=22.5&longitude=114.1",
            buildWeatherUrl("https://api.example.com/weather", 22.5, 114.1)
        )
    }

    @Test
    fun `keeps existing query and appends missing coordinate`() {
        assertEquals(
            "https://api.example.com/weather?city=shenzhen&latitude=22.5&longitude=114.1",
            buildWeatherUrl("https://api.example.com/weather?city=shenzhen", 22.5, 114.1)
        )
    }

    @Test
    fun `appends only missing longitude when lat is present`() {
        assertEquals(
            "https://api.example.com/weather?lat=22.5&longitude=114.1",
            buildWeatherUrl("https://api.example.com/weather?lat={lat}", 22.5, 114.1)
        )
    }

    @Test
    fun `blank template stays blank`() {
        assertEquals("", buildWeatherUrl("  ", 22.5, 114.1))
    }
}
