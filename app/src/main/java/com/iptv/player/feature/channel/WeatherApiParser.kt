package com.iptv.player.feature.channel

import java.util.Locale
import kotlin.math.roundToInt
import org.json.JSONArray
import org.json.JSONObject

/**
 * 解析用户自定义天气 API 的 JSON。
 *
 * 兼容 Open-Meteo、wttr.in 的返回结构，也支持常见的扁平字段
 * （temperature / high / low / weather_code 等），避免绑定单一服务商。
 */
internal fun parseWeatherJson(root: JSONObject): HeaderWeather? {
    parseOpenMeteo(root)?.let { return it }
    parseWttr(root)?.let { return it }
    return parseGeneric(root)
}

private fun parseOpenMeteo(root: JSONObject): HeaderWeather? {
    val current = root.optJSONObject("current") ?: return null
    val daily = root.optJSONObject("daily")
    val temperature = current.optDouble("temperature_2m", Double.NaN)
        .takeIf { !it.isNaN() }
        ?.roundToInt()
    val high = daily?.optJSONArray("temperature_2m_max")
        ?.optDouble(0, Double.NaN)
        ?.takeIf { !it.isNaN() }
        ?.roundToInt()
    val low = daily?.optJSONArray("temperature_2m_min")
        ?.optDouble(0, Double.NaN)
        ?.takeIf { !it.isNaN() }
        ?.roundToInt()
    return if (temperature == null && high == null && low == null) {
        null
    } else {
        HeaderWeather(
            temperature = temperature,
            high = high,
            low = low,
            code = current.optInt("weather_code", 3)
        )
    }
}

private fun parseWttr(root: JSONObject): HeaderWeather? {
    val current = root.optJSONArray("current_condition")?.optJSONObject(0) ?: return null
    val today = root.optJSONArray("weather")?.optJSONObject(0)
    val temperature = current.optString("temp_C").toIntOrNull()
    val high = today?.optString("maxtempC")?.toIntOrNull()
    val low = today?.optString("mintempC")?.toIntOrNull()
    return if (temperature == null && high == null && low == null) {
        null
    } else {
        HeaderWeather(
            temperature = temperature,
            high = high,
            low = low,
            code = normalizeCode(current.optString("weatherCode").toIntOrNull()) ?: 3
        )
    }
}

private fun parseGeneric(root: JSONObject): HeaderWeather? {
    val candidates = collectCandidates(root)
    val temperatureC = firstDouble(candidates, TEMPERATURE_KEYS)?.roundToInt()
    val temperatureF = firstDouble(candidates, TEMPERATURE_F_KEYS)
        ?.let { ((it - 32.0) * 5.0 / 9.0).roundToInt() }
    val highC = firstDouble(candidates, HIGH_KEYS)?.roundToInt()
    val highF = firstDouble(candidates, HIGH_F_KEYS)
        ?.let { ((it - 32.0) * 5.0 / 9.0).roundToInt() }
    val lowC = firstDouble(candidates, LOW_KEYS)?.roundToInt()
    val lowF = firstDouble(candidates, LOW_F_KEYS)
        ?.let { ((it - 32.0) * 5.0 / 9.0).roundToInt() }
    val temperature = temperatureC ?: temperatureF
    val high = highC ?: highF
    val low = lowC ?: lowF
    if (temperature == null && high == null && low == null) return null

    val rawCode = firstInt(candidates, CODE_KEYS)
    val code = normalizeCode(rawCode)
        ?: conditionCode(firstText(candidates, CONDITION_KEYS))
        ?: 3
    return HeaderWeather(temperature, high, low, code)
}

private fun collectCandidates(root: JSONObject): List<JSONObject> {
    val objects = LinkedHashSet<JSONObject>()
    fun add(value: Any?) {
        when (value) {
            is JSONObject -> if (value !== JSONObject.NULL) objects.add(value)
            is JSONArray -> {
                for (index in 0 until minOf(value.length(), 2)) {
                    (value.opt(index) as? JSONObject)?.let(objects::add)
                }
            }
        }
    }
    add(root)
    val nestedKeys = listOf(
        "current", "current_condition", "condition", "now", "today",
        "data", "daily", "weather", "forecast", "list", "results",
        "forecastday", "day"
    )
    nestedKeys.forEach { add(root.opt(it)) }
    objects.toList().forEach { obj ->
        nestedKeys.forEach { add(obj.opt(it)) }
    }
    return objects.toList()
}

private fun firstDouble(objects: List<JSONObject>, keys: List<String>): Double? =
    objects.firstNotNullOfOrNull { obj ->
        keys.firstNotNullOfOrNull { key ->
            when (val value = obj.opt(key)) {
                is Number -> value.toDouble()
                is String -> value.toDoubleOrNull()
                is JSONArray -> (0 until minOf(value.length(), 2))
                    .firstNotNullOfOrNull { index ->
                        when (val item = value.opt(index)) {
                            is Number -> item.toDouble()
                            is String -> item.toDoubleOrNull()
                            else -> null
                        }
                    }
                else -> null
            }
        }
    }

private fun firstInt(objects: List<JSONObject>, keys: List<String>): Int? =
    objects.firstNotNullOfOrNull { obj ->
        keys.firstNotNullOfOrNull { key ->
            when (val value = obj.opt(key)) {
                is Number -> value.toInt()
                is String -> value.toDoubleOrNull()?.toInt()
                else -> null
            }
        }
    }

private fun firstText(objects: List<JSONObject>, keys: List<String>): String? =
    objects.firstNotNullOfOrNull { obj ->
        keys.firstNotNullOfOrNull { key ->
            when (val value = obj.opt(key)) {
                is String -> value.takeIf { it.isNotBlank() }
                is JSONArray -> (0 until minOf(value.length(), 2))
                    .firstNotNullOfOrNull { index ->
                        (value.opt(index) as? JSONObject)
                            ?.optString("value")
                            ?.takeIf { it.isNotBlank() }
                    }
                is JSONObject -> value.optString("value").takeIf { it.isNotBlank() }
                else -> null
            }
        }
    }

private fun normalizeCode(value: Int?): Int? = when {
    value == null || value < 0 -> null
    value in 0..99 -> value
    else -> wwoToWmo(value)
}

private fun conditionCode(text: String?): Int? {
    val value = text?.lowercase(Locale.ROOT) ?: return null
    return when {
        "thunder" in value || "雷" in value -> 95
        "snow" in value || "sleet" in value || "雪" in value -> 71
        "rain" in value || "shower" in value || "雨" in value -> 61
        "drizzle" in value || "毛毛" in value -> 51
        "fog" in value || "mist" in value || "雾" in value -> 45
        "partly" in value || "晴间" in value -> 2
        "cloud" in value || "overcast" in value || "多云" in value || "阴" in value -> 3
        "clear" in value || "sun" in value || "晴" in value -> 0
        else -> null
    }
}

private fun wwoToWmo(code: Int): Int? = when (code) {
    113 -> 0
    116 -> 2
    119, 122 -> 3
    143, 248, 260 -> 45
    176, 263, 266, 281, 284, 293, 296, 299, 302, 305, 308,
    353, 356, 359, 386, 389 -> 61
    179, 182, 185, 227, 230, 311, 314, 317, 320, 323, 326,
    329, 332, 335, 338, 350, 362, 365, 368, 371, 374, 377,
    392, 395 -> 71
    200 -> 95
    else -> null
}

private val TEMPERATURE_KEYS = listOf(
    "temperature_2m", "temperature", "temp", "temp_C", "tempC", "temp_c",
    "current_temp", "currentTemperature", "current_temperature"
)
private val TEMPERATURE_F_KEYS = listOf(
    "temp_F", "tempF", "temperature_F", "temperatureF", "current_temp_f"
)
private val HIGH_KEYS = listOf(
    "temperature_2m_max", "maxtempC", "maxtemp_c", "high", "highTemp", "high_temp",
    "tempMax", "temp_max", "maxTemp", "max_temp", "temperature_max",
    "max_temp_c", "temp_max_c", "high_c"
)
private val HIGH_F_KEYS = listOf(
    "maxtempF", "highF", "high_f", "tempMaxF", "maxTempF", "max_temp_f"
)
private val LOW_KEYS = listOf(
    "temperature_2m_min", "mintempC", "mintemp_c", "low", "lowTemp", "low_temp",
    "tempMin", "temp_min", "minTemp", "min_temp", "temperature_min",
    "min_temp_c", "temp_min_c", "low_c"
)
private val LOW_F_KEYS = listOf(
    "mintempF", "lowF", "low_f", "tempMinF", "minTempF", "min_temp_f"
)
private val CODE_KEYS = listOf(
    "weather_code", "weatherCode", "weathercode", "condition_code",
    "conditionCode"
)
private val CONDITION_KEYS = listOf(
    "condition", "weather", "description", "text", "weather_desc", "weatherDesc"
)
