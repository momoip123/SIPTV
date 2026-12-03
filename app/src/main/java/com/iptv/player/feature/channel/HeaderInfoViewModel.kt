package com.iptv.player.feature.channel

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.location.Geocoder
import android.location.Location
import android.location.LocationListener
import android.location.LocationManager
import android.os.Bundle
import android.os.Looper
import androidx.core.content.ContextCompat
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.iptv.player.core.storage.SIPTVStorage
import com.iptv.player.data.local.SettingsDataStore
import com.iptv.player.data.network.SourceDownloader
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import java.util.concurrent.TimeUnit
import kotlin.math.abs
import kotlinx.coroutines.flow.first
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.coroutines.resume
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject

/** 频道页头部天气信息。温度可能缺失，但只要有高低温就展示预报。 */
data class HeaderWeather(
    val temperature: Int? = null,
    val high: Int? = null,
    val low: Int? = null,
    val code: Int = 3
)

data class HeaderInfoUiState(
    val location: String? = null,
    val timeText: String = "",
    val weather: HeaderWeather? = null,
    val locating: Boolean = true,
    val usingIp: Boolean = false,
    val hasFix: Boolean = false,
    val weatherApiConfigured: Boolean = false
)

/**
 * 频道页顶部的定位 / 时间 / 天气。
 *
 * 优先使用 GPS 或网络定位；没有定位权限或拿不到坐标时，用公网 IP 做城市级定位。
 * 天气只请求用户在「我的」里配置的 API 地址；未配置时不再请求任何内置天气服务。
 */
class HeaderInfoViewModel(
    context: Context,
    private val settings: SettingsDataStore
) : ViewModel() {

    private val appContext = context.applicationContext
    private val http = OkHttpClient.Builder()
        .connectTimeout(6, TimeUnit.SECONDS)
        .readTimeout(8, TimeUnit.SECONDS)
        .build()

    private val _uiState = MutableStateFlow(HeaderInfoUiState(timeText = currentTime()))
    val uiState: StateFlow<HeaderInfoUiState> = _uiState.asStateFlow()

    private var locationJob: Job? = null

    init {
        viewModelScope.launch {
            while (true) {
                delay(15_000L)
                _uiState.update { it.copy(timeText = currentTime()) }
            }
        }
    }

    /**
     * hasLocationPermission 为 true 时才尝试 GPS / 网络定位；否则直接走 IP 定位。
     * 页面每次进入或用户刚处理完权限时调用。
     */
    fun refreshLocation(hasLocationPermission: Boolean) {
        locationJob?.cancel()
        locationJob = viewModelScope.launch {
            val weatherApiUrls = settings.appPreferences.first().weatherApiUrls
                .map { it.trim() }
                .filter { it.isNotEmpty() }
            _uiState.update {
                it.copy(
                    locating = true,
                    usingIp = false,
                    hasFix = false,
                    weather = null,
                    weatherApiConfigured = weatherApiUrls.isNotEmpty()
                )
            }
            val gpsLocation = if (hasLocationPermission) acquireLocation() else null
            val ipLocation = if (gpsLocation == null) fetchIpLocation() else null
            val latitude = gpsLocation?.latitude ?: ipLocation?.latitude
            val longitude = gpsLocation?.longitude ?: ipLocation?.longitude
            val hasFix = latitude != null && longitude != null
            val name = if (gpsLocation != null) {
                reverseGeocode(gpsLocation)
            } else {
                ipLocation?.name
            }
            _uiState.update {
                it.copy(
                    location = name,
                    locating = false,
                    usingIp = ipLocation != null,
                    hasFix = hasFix
                )
            }
            if (latitude != null && longitude != null && weatherApiUrls.isNotEmpty()) {
                val weather = fetchWeather(weatherApiUrls, latitude, longitude)
                _uiState.update { it.copy(weather = weather) }
            }
        }
    }

    private fun currentTime(): String {
        val now = Date()
        val locale = Locale.getDefault()
        val pattern = if (locale.language == "zh") "yyyy年MM月dd日 HH:mm" else "yyyy-MM-dd HH:mm"
        val dateTime = SimpleDateFormat(pattern, locale).format(now)
        val offsetMinutes = TimeZone.getDefault().getOffset(now.time) / 60_000
        val sign = if (offsetMinutes >= 0) "+" else "-"
        val absolute = abs(offsetMinutes)
        val hours = absolute / 60
        val minutes = absolute % 60
        val zone = if (minutes == 0) {
            "UTC$sign$hours"
        } else {
            "UTC$sign$hours:${minutes.toString().padStart(2, '0')}"
        }
        return "$dateTime ($zone)"
    }

    @SuppressLint("MissingPermission")
    private suspend fun acquireLocation(): Location? {
        if (!hasLocationPermission()) return null
        val manager = appContext.getSystemService(Context.LOCATION_SERVICE) as? LocationManager
            ?: return null
        val providers = listOf(LocationManager.GPS_PROVIDER, LocationManager.NETWORK_PROVIDER)
            .filter { runCatching { manager.isProviderEnabled(it) }.getOrDefault(false) }
        if (providers.isEmpty()) return null
        val now = System.currentTimeMillis()
        val lastKnown = providers.mapNotNull { provider ->
            runCatching { manager.getLastKnownLocation(provider) }.getOrNull()
        }.filter { location ->
            location.time in (now - 15 * 60_000L)..now
        }.maxByOrNull { it.time }
        if (lastKnown != null) return lastKnown

        return withTimeoutOrNull(8_000L) {
            suspendCancellableCoroutine { continuation ->
                var listener: LocationListener? = null
                val finished = AtomicBoolean(false)
                fun finish(location: Location?) {
                    if (!finished.compareAndSet(false, true)) return
                    listener?.let { runCatching { manager.removeUpdates(it) } }
                    if (continuation.isActive) continuation.resume(location)
                }
                listener = object : LocationListener {
                    override fun onLocationChanged(location: Location) = finish(location)
                    override fun onProviderEnabled(provider: String) = Unit
                    override fun onProviderDisabled(provider: String) = Unit
                    @Deprecated("Deprecated in Java")
                    override fun onStatusChanged(provider: String?, status: Int, extras: Bundle?) = Unit
                }
                if (providers.isEmpty()) {
                    finish(null)
                } else {
                    try {
                        providers.forEach { provider ->
                            manager.requestLocationUpdates(
                                provider,
                                0L,
                                0f,
                                listener!!,
                                Looper.getMainLooper()
                            )
                        }
                    } catch (_: Throwable) {
                        finish(null)
                    }
                }
                continuation.invokeOnCancellation {
                    listener?.let { runCatching { manager.removeUpdates(it) } }
                }
            }
        }
    }

    private fun hasLocationPermission(): Boolean {
        val fine = ContextCompat.checkSelfPermission(
            appContext,
            Manifest.permission.ACCESS_FINE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED
        val coarse = ContextCompat.checkSelfPermission(
            appContext,
            Manifest.permission.ACCESS_COARSE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED
        return fine || coarse
    }

    private suspend fun reverseGeocode(location: Location): String? = withContext(Dispatchers.IO) {
        if (!Geocoder.isPresent()) return@withContext null
        runCatching {
            @Suppress("DEPRECATION")
            val address = Geocoder(appContext, Locale.getDefault())
                .getFromLocation(location.latitude, location.longitude, 1)
                ?.firstOrNull()
            if (address == null) null else {
                listOf(
                    address.locality,
                    address.subAdminArea,
                    address.adminArea,
                    address.subLocality
                ).firstOrNull { !it.isNullOrBlank() }
            }
        }.getOrNull()?.trim()?.takeIf { it.isNotEmpty() }
    }

    private data class IpLocation(
        val name: String?,
        val latitude: Double,
        val longitude: Double
    )

    private suspend fun fetchIpLocation(): IpLocation? = withContext(Dispatchers.IO) {
        val primary = fetchJson("https://ipwho.is/")
        if (primary != null && primary.optBoolean("success", false)) {
            val latitude = primary.optDouble("latitude", Double.NaN)
            val longitude = primary.optDouble("longitude", Double.NaN)
            if (!latitude.isNaN() && !longitude.isNaN()) {
                return@withContext IpLocation(
                    name = primary.optString("city").takeIf { it.isNotBlank() }
                        ?: primary.optString("region").takeIf { it.isNotBlank() },
                    latitude = latitude,
                    longitude = longitude
                )
            }
        }
        val fallback = fetchJson("https://ipinfo.io/json")
        if (fallback != null) {
            val coordinates = fallback.optString("loc").split(',')
            val latitude = coordinates.getOrNull(0)?.trim()?.toDoubleOrNull()
            val longitude = coordinates.getOrNull(1)?.trim()?.toDoubleOrNull()
            if (latitude != null && longitude != null) {
                return@withContext IpLocation(
                    name = fallback.optString("city").takeIf { it.isNotBlank() },
                    latitude = latitude,
                    longitude = longitude
                )
            }
        }
        null
    }

    private suspend fun fetchWeather(
        apiUrls: List<String>,
        latitude: Double,
        longitude: Double
    ): HeaderWeather? = withContext(Dispatchers.IO) {
        // 按用户在「我的」里排列的顺序依次尝试，第一个成功的接口作为当前天气来源。
        for (apiUrl in apiUrls) {
            val root = fetchJson(buildWeatherUrl(apiUrl, latitude, longitude)) ?: continue
            parseWeatherJson(root)?.let { return@withContext it }
        }
        null
    }

    private fun fetchJson(url: String): JSONObject? = runCatching {
        val request = Request.Builder()
            .url(url)
            .header("User-Agent", SourceDownloader.DEFAULT_USER_AGENT)
            .build()
        http.newCall(request).execute().use { response ->
            val body = response.body?.string()
            if (response.isSuccessful && body != null) {
                SIPTVStorage.writeText(
                    appContext,
                    SIPTVStorage.WEATHER_API,
                    "weather.json",
                    body
                )
                JSONObject(body)
            } else {
                null
            }
        }
    }.getOrNull()
}
