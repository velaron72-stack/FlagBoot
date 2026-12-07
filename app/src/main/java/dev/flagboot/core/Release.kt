package dev.flagboot.core

import java.time.Instant
import java.time.ZoneId

data class ReleaseAsset(val name: String, val url: String, val size: Long, val sha256: String?)

data class Release(
    val tag: String,
    val title: String,
    val body: String,
    val pageUrl: String,
    val asset: ReleaseAsset?,
    val version: String = tag
)

object Versions {
    fun parse(value: String): List<Int> {
        val trimmed = value.trim().removePrefix("v").removePrefix("V")
        val core = trimmed.takeWhile { it.isDigit() || it == '.' }
        if (core.isEmpty()) return emptyList()
        return core.split('.').filter { it.isNotEmpty() }.map { it.toIntOrNull() ?: 0 }
    }

    fun compare(a: String, b: String): Int {
        val left = parse(a)
        val right = parse(b)
        val size = maxOf(left.size, right.size)
        for (i in 0 until size) {
            val x = left.getOrElse(i) { 0 }
            val y = right.getOrElse(i) { 0 }
            if (x != y) return x.compareTo(y)
        }
        return 0
    }

    fun isNewer(candidate: String, current: String): Boolean =
        parse(candidate).isNotEmpty() && compare(candidate, current) > 0

    private val dotted = Regex("(?<![\\w.])[vV]?(\\d+(?:\\.\\d+){1,3})")

    fun extract(vararg sources: String): String? {
        for (source in sources) {
            if (parse(source).isNotEmpty() && source.trim().removePrefix("v").removePrefix("V").firstOrNull()?.isDigit() == true) {
                return source.trim()
            }
        }
        for (source in sources) {
            val found = dotted.find(source)?.groupValues?.get(1)
            if (found != null) return found
        }
        return null
    }
}

object ReleaseParser {
    fun parse(text: String): Release {
        val root = try {
            Json.parse(text)
        } catch (e: JsonException) {
            throw IllegalArgumentException(e.message, e)
        }
        require(root is Map<*, *>) { "Root must be an object" }
        val tag = root["tag_name"] as? String ?: throw IllegalArgumentException("No tag")
        val assets = (root["assets"] as? List<*>).orEmpty().mapNotNull { item ->
            val map = item as? Map<*, *> ?: return@mapNotNull null
            val name = map["name"] as? String ?: return@mapNotNull null
            val url = map["browser_download_url"] as? String ?: return@mapNotNull null
            val size = (map["size"] as? Number)?.toLong() ?: -1L
            val digest = (map["digest"] as? String)?.removePrefix("sha256:")?.lowercase()?.takeIf { it.length == 64 }
            ReleaseAsset(name, url, size, digest)
        }
        val apks = assets.filter { it.name.endsWith(".apk", true) }
        val asset = apks.firstOrNull { it.name.contains("release", true) } ?: apks.firstOrNull()
        val title = (root["name"] as? String)?.takeIf { it.isNotBlank() } ?: tag
        val body = root["body"] as? String ?: ""
        return Release(
            tag = tag,
            title = title,
            body = body,
            pageUrl = root["html_url"] as? String ?: "",
            asset = asset,
            version = Versions.extract(tag, title, asset?.name ?: "") ?: tag
        )
    }
}

object ReleaseNotes {
    private val english = Regex("^\\s{0,3}#{1,4}\\s*(english|en)\\s*:?\\s*$", RegexOption.IGNORE_CASE)
    private val russian = Regex("^\\s{0,3}#{1,4}\\s*(русский|russian|ru|на русском)\\s*:?\\s*$", RegexOption.IGNORE_CASE)

    fun pick(body: String, lang: String): String {
        val en = StringBuilder()
        val ru = StringBuilder()
        var current: StringBuilder? = null
        var found = false
        for (line in body.lines()) {
            when {
                english.matches(line) -> {
                    current = en
                    found = true
                }
                russian.matches(line) -> {
                    current = ru
                    found = true
                }
                else -> current?.appendLine(line)
            }
        }
        if (!found) return plain(body)
        val primary = if (lang == "ru") ru else en
        val secondary = if (lang == "ru") en else ru
        val chosen = if (primary.isNotBlank()) primary else secondary
        return plain(chosen.toString())
    }

    fun plain(text: String): String = text.lines().joinToString("\n") { line ->
        val trimmed = line.trimEnd()
        when {
            trimmed.trimStart().startsWith("#") -> trimmed.trimStart().trimStart('#').trim()
            trimmed.trimStart().startsWith("- ") || trimmed.trimStart().startsWith("* ") ->
                "• " + trimmed.trimStart().drop(2).replace("**", "").replace("`", "")
            else -> trimmed.replace("**", "").replace("`", "")
        }
    }.trim()
}

object DayBuckets {
    fun add(map: MutableMap<Long, Long>, startMs: Long, endMs: Long, zone: ZoneId) {
        if (endMs <= startMs) return
        var cursor = startMs
        while (cursor < endMs) {
            val day = Instant.ofEpochMilli(cursor).atZone(zone).toLocalDate()
            val dayEnd = day.plusDays(1).atStartOfDay(zone).toInstant().toEpochMilli()
            val sliceEnd = minOf(endMs, dayEnd)
            val key = day.toEpochDay()
            map[key] = (map[key] ?: 0L) + (sliceEnd - cursor)
            cursor = sliceEnd
        }
    }
}
