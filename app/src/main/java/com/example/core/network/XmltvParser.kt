package com.example.core.network

import com.example.domain.model.ParsedEpgProgram
import com.example.domain.model.ParsedXmltv
import org.xmlpull.v1.XmlPullParser
import org.xmlpull.v1.XmlPullParserFactory
import java.io.Reader
import java.io.StringReader
import java.text.SimpleDateFormat
import java.util.Locale
import java.util.TimeZone

/**
 * XXE-safe XMLTV parser using Android XmlPullParser.
 * Handles timezone offsets like +0300, -0500, and UTC fallback safely.
 */
object XmltvParser {
    private const val MAX_PROGRAMS = 20_000

    fun parse(xml: String): ParsedXmltv = parseReader(StringReader(xml))

    fun parseReader(reader: Reader): ParsedXmltv {
        val factory = XmlPullParserFactory.newInstance().apply {
            isNamespaceAware = false
            isValidating = false
        }
        val parser = factory.newPullParser().apply {
            // Android KXmlParser does not support all Xerces feature URIs; configure safely on parser instance
            runCatching { setFeature(XmlPullParser.FEATURE_PROCESS_DOCDECL, false) }
            runCatching { setFeature("http://xml.org/sax/features/external-general-entities", false) }
            runCatching { setFeature("http://xml.org/sax/features/external-parameter-entities", false) }
            runCatching { setFeature("http://apache.org/xml/features/disallow-doctype-decl", true) }
        }
        parser.setInput(reader)

        val channelNames = mutableMapOf<String, String>()
        val programs = ArrayList<ParsedEpgProgram>()

        var inChannel = false
        var currentChannelId = ""
        var inProgramme = false
        var progChannelId = ""
        var progStartMs = 0L
        var progEndMs = 0L
        var progTitle = ""
        var progDesc = ""
        var progCategory = ""
        var currentTag = ""

        var eventType = parser.eventType
        while (eventType != XmlPullParser.END_DOCUMENT && programs.size < MAX_PROGRAMS) {
            when (eventType) {
                XmlPullParser.START_TAG -> {
                    val tag = parser.name?.lowercase(Locale.ROOT).orEmpty()
                    currentTag = tag
                    when (tag) {
                        "channel" -> {
                            inChannel = true
                            currentChannelId = parser.getAttributeValue(null, "id").orEmpty().trim()
                        }
                        "programme" -> {
                            inProgramme = true
                            progChannelId = parser.getAttributeValue(null, "channel").orEmpty().trim()
                            progStartMs = parseXmltvTime(parser.getAttributeValue(null, "start").orEmpty())
                            progEndMs = parseXmltvTime(parser.getAttributeValue(null, "stop").orEmpty())
                            progTitle = ""
                            progDesc = ""
                            progCategory = ""
                        }
                    }
                }
                XmlPullParser.TEXT -> {
                    val text = parser.text?.trim().orEmpty()
                    if (text.isNotEmpty()) {
                        if (inChannel && currentTag == "display-name" && currentChannelId.isNotEmpty()) {
                            if (!channelNames.containsKey(currentChannelId)) {
                                channelNames[currentChannelId] = text
                            }
                        } else if (inProgramme) {
                            when (currentTag) {
                                "title" -> if (progTitle.isEmpty()) progTitle = text
                                "desc" -> if (progDesc.isEmpty()) progDesc = text
                                "category" -> if (progCategory.isEmpty()) progCategory = text
                            }
                        }
                    }
                }
                XmlPullParser.END_TAG -> {
                    val tag = parser.name?.lowercase(Locale.ROOT).orEmpty()
                    when (tag) {
                        "channel" -> {
                            inChannel = false
                            currentChannelId = ""
                        }
                        "programme" -> {
                            if (inProgramme && progChannelId.isNotEmpty() && progTitle.isNotEmpty() && progStartMs > 0L) {
                                val safeEnd = if (progEndMs > progStartMs) progEndMs else progStartMs + 3_600_000L
                                programs.add(
                                    ParsedEpgProgram(
                                        channelId = progChannelId,
                                        title = progTitle,
                                        description = progDesc,
                                        category = progCategory,
                                        startTimeMs = progStartMs,
                                        endTimeMs = safeEnd,
                                    ),
                                )
                            }
                            inProgramme = false
                        }
                    }
                    currentTag = ""
                }
            }
            eventType = runCatching { parser.next() }.getOrDefault(XmlPullParser.END_DOCUMENT)
        }

        return ParsedXmltv(channelNames = channelNames, programs = programs)
    }

    fun parseXmltvTime(raw: String): Long {
        val cleaned = raw.trim()
        if (cleaned.length < 12) return 0L
        val patterns = listOf(
            "yyyyMMddHHmmss Z",
            "yyyyMMddHHmmssZ",
            "yyyyMMddHHmm Z",
            "yyyyMMddHHmmss",
            "yyyyMMddHHmm",
        )
        for (pattern in patterns) {
            try {
                val sdf = SimpleDateFormat(pattern, Locale.US).apply {
                    isLenient = false
                    if (!pattern.contains('Z')) timeZone = TimeZone.getTimeZone("UTC")
                }
                val parsed = sdf.parse(cleaned)
                if (parsed != null) return parsed.time
            } catch (_: Exception) {
                // try next format
            }
        }
        return 0L
    }
}
