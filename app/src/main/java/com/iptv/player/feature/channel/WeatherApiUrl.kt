package com.iptv.player.feature.channel

/**
 * 把用户配置的天气 API 地址与定位坐标拼成实际请求 URL。
 *
 * 支持 {lat}/{lon}/{latitude}/{longitude} 占位符；没有写占位符时，
 * 自动追加 latitude/longitude 查询参数，方便直接粘贴完整 API 地址。
 */
internal fun buildWeatherUrl(template: String, latitude: Double, longitude: Double): String {
    val trimmed = template.trim()
    if (trimmed.isEmpty()) return trimmed
    var url = trimmed
        .replace("{lat}", latitude.toString())
        .replace("{lon}", longitude.toString())
        .replace("{latitude}", latitude.toString())
        .replace("{longitude}", longitude.toString())

    val hasLatitude = trimmed.contains("{lat}", ignoreCase = true) ||
        trimmed.contains("{latitude}", ignoreCase = true)
    val hasLongitude = trimmed.contains("{lon}", ignoreCase = true) ||
        trimmed.contains("{longitude}", ignoreCase = true)
    if (hasLatitude && hasLongitude) return url

    val separator = if (url.contains('?')) '&' else '?'
    val missing = buildList {
        if (!hasLatitude) add("latitude=$latitude")
        if (!hasLongitude) add("longitude=$longitude")
    }
    return url + separator + missing.joinToString("&")
}
