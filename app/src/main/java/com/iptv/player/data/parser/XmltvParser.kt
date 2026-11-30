package com.iptv.player.data.parser

import android.util.Xml
import org.xmlpull.v1.XmlPullParser
import java.io.InputStream
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.ZoneOffset

/**
 * XMLTV EPG 解析器（流式解析，避免大文件占用内存）。
 *
 * 时间处理：XMLTV 的时间形如 "20261130120000 +0800"，解析后统一转成 UTC 毫秒入库，
 * 展示时再按设备当前时区换算，从而避免夏令时/时区错位。
 */
class XmltvParser {

    private companion object {
        val TIME_REGEX = Regex("""(\d{4})(\d{2})(\d{2})(?:(\d{2})?(\d{2})?)?\s*([+-]\d{4}|Z)?""")
    }

    fun parse(input: InputStream): ParsedEpg {
        val parser = Xml.newPullParser()
        parser.setFeature(XmlPullParser.FEATURE_PROCESS_NAMESPACES, false)
        parser.setInput(input, null)

        val channels = mutableListOf<ParsedEpgChannel>()
        val channelNames = HashMap<String, String>()
        val programs = mutableListOf<ParsedEpgProgram>()

        var currentChannelId: String? = null
        var currentChannelIcon: String? = null
        var inChannel = false
        var channelDepth = 0

        var inProgramme = false
        var programmeDepth = 0
        var progChannel: String? = null
        var progStart = 0L
        var progEnd = 0L
        var progTitle: String? = null
        var progDesc: String? = null
        var progCategory: String? = null

        var textBuffer = StringBuilder()

        var event = parser.eventType
        while (event != XmlPullParser.END_DOCUMENT) {
            when (event) {
                XmlPullParser.START_TAG -> {
                    val name = parser.name.lowercase()
                    when (name) {
                        "channel" -> {
                            inChannel = true
                            channelDepth = parser.depth
                            currentChannelId = parser.getAttributeValue(null, "id")
                            currentChannelIcon = null
                        }

                        "programme" -> {
                            inProgramme = true
                            programmeDepth = parser.depth
                            progChannel = parser.getAttributeValue(null, "channel")
                            progStart = parseTime(parser.getAttributeValue(null, "start")) ?: 0L
                            progEnd = parseTime(parser.getAttributeValue(null, "stop")) ?: 0L
                            progTitle = null
                            progDesc = null
                            progCategory = null
                        }

                        "icon" -> {
                            val src = parser.getAttributeValue(null, "src")
                            if (inChannel && src != null) currentChannelIcon = src
                        }

                        "display-name", "title", "desc", "category", "episode-num" -> {
                            textBuffer = StringBuilder()
                        }
                    }
                }

                XmlPullParser.TEXT -> {
                    textBuffer.append(parser.text ?: "")
                }

                XmlPullParser.END_TAG -> {
                    val name = parser.name.lowercase()
                    val text = textBuffer.toString().trim()
                    when (name) {
                        "channel" -> {
                            if (inChannel && parser.depth == channelDepth) {
                                val id = currentChannelId
                                if (!id.isNullOrBlank()) {
                                    channels.firstOrNull { it.channelId == id } ?: run {
                                        channels.add(
                                            ParsedEpgChannel(
                                                channelId = id,
                                                displayName = id,
                                                iconUrl = currentChannelIcon
                                            )
                                        )
                                        channelNames[id] = id
                                    }
                                }
                                inChannel = false
                            }
                        }

                        "display-name" -> {
                            if (inChannel && text.isNotBlank() && currentChannelId != null) {
                                val id = currentChannelId
                                val index = channels.indexOfLast { it.channelId == id && it.displayName == id }
                                if (index >= 0) {
                                    channels[index] = channels[index].copy(displayName = text)
                                    channelNames[id] = text
                                } else if (channels.none { it.channelId == id }) {
                                    channels.add(ParsedEpgChannel(id, text, currentChannelIcon))
                                }
                            }
                        }

                        "title" -> if (inProgramme && progTitle == null) progTitle = text.ifBlank { null }

                        "desc" -> if (inProgramme && progDesc == null) progDesc = text.ifBlank { null }

                        "category" -> if (inProgramme && progCategory == null) progCategory = text.ifBlank { null }

                        "programme" -> {
                            if (inProgramme && parser.depth == programmeDepth) {
                                val channelId = progChannel
                                val title = progTitle
                                if (!channelId.isNullOrBlank() && !title.isNullOrBlank() && progEnd > progStart) {
                                    programs.add(
                                        ParsedEpgProgram(
                                            channelId = channelId,
                                            channelName = channelNames[channelId],
                                            title = title,
                                            description = progDesc,
                                            startTime = progStart,
                                            endTime = progEnd,
                                            category = progCategory
                                        )
                                    )
                                }
                                inProgramme = false
                            }
                        }
                    }
                    textBuffer = StringBuilder()
                }
            }

            @Suppress("DEPRECATION")
            event = parser.next()
        }

        return ParsedEpg(channels = channels.distinctBy { it.channelId }, programs = programs)
    }

    /**
     * 解析 XMLTV 时间字段，返回 UTC 毫秒。支持：
     * "20261130120000 +0800" / "20261130120000" / "202611301200 +0800" / "20261130120000Z"
     */
    fun parseTime(raw: String?): Long? {
        if (raw.isNullOrBlank()) return null
        val normalized = raw.trim().replace('\n', ' ')
        val match = TIME_REGEX.find(normalized) ?: return null
        val (year, month, day) = match.destructured.let {
            Triple(it.component1().toInt(), it.component2().toInt(), it.component3().toInt())
        }
        val hour = match.groupValues[4].ifBlank { "0" }.toInt()
        val minute = match.groupValues[5].ifBlank { "0" }.toInt()
        val offsetText = match.groupValues[6]

        return try {
            val local = LocalDateTime.of(year, month, day, hour, minute, 0)
            val zone: ZoneId = when {
                offsetText.isEmpty() -> ZoneId.systemDefault()
                offsetText == "Z" -> ZoneOffset.UTC
                else -> {
                    val sign = if (offsetText.startsWith("-")) -1 else 1
                    val digits = offsetText.substring(1)
                    val hours = digits.substring(0, 2).toInt()
                    val minutes = digits.substring(2, 4).toInt()
                    ZoneOffset.ofHoursMinutes(sign * hours, sign * minutes)
                }
            }
            local.atZone(zone).toInstant().toEpochMilli()
        } catch (e: Exception) {
            null
        }
    }
}
