package com.iptv.player.feature.profile

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.location.Location
import android.location.LocationManager
import androidx.core.content.ContextCompat
import com.iptv.player.feature.channel.HeaderWeather
import com.iptv.player.feature.channel.buildWeatherUrl
import com.iptv.player.feature.channel.parseWeatherJson
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject

internal sealed interface WeatherApiTestResult {
    data class Success(val weather: HeaderWeather) : WeatherApiTestResult
    data class HttpError(val code: Int) : WeatherApiTestResult
    data object NetworkError : WeatherApiTestResult
    data object InvalidJson : WeatherApiTestResult
    data object UnrecognizedResponse : WeatherApiTestResult
    data object NoLocation : WeatherApiTestResult
}

/** 用当前定位或 IP 定位请求一次用户填写的天气接口，仅用于配置页测试。 */
internal suspend fun testWeatherApi(context: Context, url: String): WeatherApiTestResult =
    withContext(Dispatchers.IO) {
        val appContext = context.applicationContext
        val client = OkHttpClient.Builder()
            .connectTimeout(8, TimeUnit.SECONDS)
            .readTimeout(10, TimeUnit.SECONDS)
            .build()
        val coordinates = resolveTestCoordinates(appContext, client) ?: return@withContext WeatherApiTestResult.NoLocation
        val requestUrl = buildWeatherUrl(url.trim(), coordinates.first, coordinates.second)
        val response = try {
            client.newCall(
                Request.Builder()
                    .url(requestUrl)
                    .header("Accept", "application/json")
                    .build()
            ).execute()
        } catch (_: Exception) {
            return@withContext WeatherApiTestResult.NetworkError
        }
        response.use { result ->
            if (!result.isSuccessful) {
                return@withContext WeatherApiTestResult.HttpError(result.code)
            }
            val body = runCatching { result.body?.string() }.getOrNull()
                ?: return@withContext WeatherApiTestResult.InvalidJson
            val root = runCatching { JSONObject(body) }.getOrNull()
                ?: return@withContext WeatherApiTestResult.InvalidJson
            val weather = parseWeatherJson(root) ?: return@withContext WeatherApiTestResult.UnrecognizedResponse
            WeatherApiTestResult.Success(weather)
        }
    }

@SuppressLint("MissingPermission")
private fun resolveTestCoordinates(
    context: Context,
    client: OkHttpClient
): Pair<Double, Double>? {
    val hasPermission = ContextCompat.checkSelfPermission(
        context,
        Manifest.permission.ACCESS_FINE_LOCATION
    ) == PackageManager.PERMISSION_GRANTED || ContextCompat.checkSelfPermission(
        context,
        Manifest.permission.ACCESS_COARSE_LOCATION
    ) == PackageManager.PERMISSION_GRANTED
    if (hasPermission) {
        val manager = context.getSystemService(Context.LOCATION_SERVICE) as? LocationManager
        if (manager != null) {
            val providers = listOf(LocationManager.GPS_PROVIDER, LocationManager.NETWORK_PROVIDER)
                .filter { runCatching { manager.isProviderEnabled(it) }.getOrDefault(false) }
            val now = System.currentTimeMillis()
            val lastKnown = providers.mapNotNull { provider ->
                runCatching { manager.getLastKnownLocation(provider) }.getOrNull()
            }.filter { location ->
                location.time in (now - 30 * 60_000L)..now
            }.maxByOrNull(Location::getTime)
            if (lastKnown != null) {
                return lastKnown.latitude to lastKnown.longitude
            }
        }
    }
    return fetchIpCoordinates(client)
}

private fun fetchIpCoordinates(client: OkHttpClient): Pair<Double, Double>? {
    val primary = fetchJson(client, "https://ipwho.is/")
    if (primary?.optBoolean("success", false) == true) {
        val latitude = primary.optDouble("latitude", Double.NaN)
        val longitude = primary.optDouble("longitude", Double.NaN)
        if (!latitude.isNaN() && !longitude.isNaN()) return latitude to longitude
    }
    val fallback = fetchJson(client, "https://ipinfo.io/json") ?: return null
    val parts = fallback.optString("loc").split(',')
    if (parts.size != 2) return null
    val latitude = parts[0].trim().toDoubleOrNull() ?: return null
    val longitude = parts[1].trim().toDoubleOrNull() ?: return null
    return latitude to longitude
}

private fun fetchJson(client: OkHttpClient, url: String): JSONObject? = runCatching {
    client.newCall(Request.Builder().url(url).build()).execute().use { response ->
        if (!response.isSuccessful) return@runCatching null
        JSONObject(response.body?.string().orEmpty())
    }
}.getOrNull()
