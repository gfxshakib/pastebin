package com.example.data.remote

import android.util.Xml
import com.example.data.model.PastebinUserDetails
import org.xmlpull.v1.XmlPullParser
import java.io.StringReader

data class RemotePasteSummary(
    val pasteKey: String,
    val dateSeconds: Long,
    val title: String,
    val sizeBytes: Long,
    val expireSeconds: Long,
    val privacy: Int,
    val formatLong: String,
    val formatShort: String,
    val url: String,
    val hits: Int
)

object PastebinXmlParser {

    fun parsePasteList(rawXml: String): List<RemotePasteSummary> {
        val trimmed = rawXml.trim()
        if (trimmed.isEmpty() || trimmed.equals("No pastes found.", ignoreCase = true)) {
            return emptyList()
        }
        // Reject unexpected DOCTYPE declarations defensively
        if (trimmed.contains("<!DOCTYPE", ignoreCase = true) ||
            trimmed.contains("<!ENTITY", ignoreCase = true)
        ) {
            return emptyList()
        }

        val wrappedXml = "<pastes>$trimmed</pastes>"
        val parser = Xml.newPullParser().apply {
            setFeature(XmlPullParser.FEATURE_PROCESS_NAMESPACES, false)
            setInput(StringReader(wrappedXml))
        }

        val results = mutableListOf<RemotePasteSummary>()
        var currentTag: String? = null
        var key = ""
        var date = 0L
        var title = ""
        var size = 0L
        var expire = 0L
        var privacy = 0
        var formatLong = "None"
        var formatShort = "text"
        var url = ""
        var hits = 0
        var insidePaste = false

        var eventType = parser.eventType
        while (eventType != XmlPullParser.END_DOCUMENT) {
            when (eventType) {
                XmlPullParser.START_TAG -> {
                    currentTag = parser.name
                    if (currentTag == "paste") {
                        insidePaste = true
                        key = ""
                        date = 0L
                        title = ""
                        size = 0L
                        expire = 0L
                        privacy = 0
                        formatLong = "None"
                        formatShort = "text"
                        url = ""
                        hits = 0
                    }
                }
                XmlPullParser.TEXT -> {
                    if (insidePaste) {
                        val text = parser.text ?: ""
                        when (currentTag) {
                            "paste_key" -> key += text
                            "paste_date" -> date = text.trim().toLongOrNull() ?: date
                            "paste_title" -> title += text
                            "paste_size" -> size = text.trim().toLongOrNull() ?: size
                            "paste_expire_date" -> expire = text.trim().toLongOrNull() ?: expire
                            "paste_private" -> privacy = text.trim().toIntOrNull() ?: privacy
                            "paste_format_long" -> formatLong = text.trim().ifEmpty { formatLong }
                            "paste_format_short" -> formatShort = text.trim().ifEmpty { formatShort }
                            "paste_url" -> url += text
                            "paste_hits" -> hits = text.trim().toIntOrNull() ?: hits
                        }
                    }
                }
                XmlPullParser.END_TAG -> {
                    if (parser.name == "paste" && insidePaste) {
                        val cleanKey = key.trim()
                        if (cleanKey.isNotEmpty()) {
                            results.add(
                                RemotePasteSummary(
                                    pasteKey = cleanKey,
                                    dateSeconds = date,
                                    title = title.trim().ifEmpty { "Untitled Paste" },
                                    sizeBytes = size,
                                    expireSeconds = expire,
                                    privacy = privacy,
                                    formatLong = formatLong,
                                    formatShort = formatShort,
                                    url = url.trim().ifEmpty { "https://pastebin.com/$cleanKey" },
                                    hits = hits
                                )
                            )
                        }
                        insidePaste = false
                    }
                    currentTag = null
                }
            }
            eventType = parser.next()
        }
        return results
    }

    fun parseUserDetails(rawXml: String): PastebinUserDetails? {
        val trimmed = rawXml.trim()
        if (trimmed.isEmpty() ||
            trimmed.contains("<!DOCTYPE", ignoreCase = true) ||
            trimmed.contains("<!ENTITY", ignoreCase = true)
        ) {
            return null
        }

        val parser = Xml.newPullParser().apply {
            setFeature(XmlPullParser.FEATURE_PROCESS_NAMESPACES, false)
            setInput(StringReader(trimmed))
        }

        var currentTag: String? = null
        var username = ""
        var formatShort = "text"
        var expiration = "N"
        var avatarUrl = ""
        var privacy = 0
        var accountType = "0"

        var eventType = parser.eventType
        while (eventType != XmlPullParser.END_DOCUMENT) {
            when (eventType) {
                XmlPullParser.START_TAG -> currentTag = parser.name
                XmlPullParser.TEXT -> {
                    val text = parser.text ?: ""
                    when (currentTag) {
                        "user_name" -> username += text
                        "user_format_short" -> formatShort = text.trim().ifEmpty { formatShort }
                        "user_expiration" -> expiration = text.trim().ifEmpty { expiration }
                        "user_avatar_url" -> avatarUrl += text
                        "user_private" -> privacy = text.trim().toIntOrNull() ?: privacy
                        "user_account_type" -> accountType = text.trim().ifEmpty { accountType }
                    }
                }
                XmlPullParser.END_TAG -> currentTag = null
            }
            eventType = parser.next()
        }

        if (username.isBlank()) return null
        return PastebinUserDetails(
            username = username.trim(),
            defaultFormat = formatShort,
            defaultExpiration = expiration,
            defaultPrivacy = privacy,
            accountType = if (accountType == "1") "PRO" else "Standard",
            avatarUrl = avatarUrl.trim()
        )
    }
}
