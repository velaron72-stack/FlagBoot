package dev.flagboot.core

class JsonException(message: String) : Exception(message)

object Json {
    fun parse(text: String): Any? {
        val parser = JsonParser(text)
        val value = parser.readValue()
        parser.skipWhitespace()
        if (!parser.atEnd()) throw JsonException("Unexpected trailing data")
        return value
    }

    fun write(value: Any?, pretty: Boolean = false): String {
        val out = StringBuilder()
        writeValue(out, value, pretty, 0)
        return out.toString()
    }

    private fun writeValue(out: StringBuilder, value: Any?, pretty: Boolean, depth: Int) {
        when (value) {
            null -> out.append("null")
            is Boolean -> out.append(if (value) "true" else "false")
            is Int, is Long -> out.append(value.toString())
            is Double -> out.append(
                if (value % 1.0 == 0.0 && Math.abs(value) < 1e15) value.toLong().toString() else value.toString()
            )
            is Number -> out.append(value.toString())
            is String -> writeString(out, value)
            is Map<*, *> -> writeMap(out, value, pretty, depth)
            is Iterable<*> -> writeList(out, value, pretty, depth)
            else -> writeString(out, value.toString())
        }
    }

    private fun writeMap(out: StringBuilder, map: Map<*, *>, pretty: Boolean, depth: Int) {
        if (map.isEmpty()) {
            out.append("{}")
            return
        }
        out.append('{')
        var first = true
        for ((key, item) in map) {
            if (!first) out.append(',')
            first = false
            if (pretty) {
                out.append('\n')
                indent(out, depth + 1)
            }
            writeString(out, key.toString())
            out.append(if (pretty) ": " else ":")
            writeValue(out, item, pretty, depth + 1)
        }
        if (pretty) {
            out.append('\n')
            indent(out, depth)
        }
        out.append('}')
    }

    private fun writeList(out: StringBuilder, list: Iterable<*>, pretty: Boolean, depth: Int) {
        val items = list.toList()
        if (items.isEmpty()) {
            out.append("[]")
            return
        }
        out.append('[')
        var first = true
        for (item in items) {
            if (!first) out.append(',')
            first = false
            if (pretty) {
                out.append('\n')
                indent(out, depth + 1)
            }
            writeValue(out, item, pretty, depth + 1)
        }
        if (pretty) {
            out.append('\n')
            indent(out, depth)
        }
        out.append(']')
    }

    private fun indent(out: StringBuilder, depth: Int) {
        repeat(depth) { out.append("  ") }
    }

    private fun writeString(out: StringBuilder, value: String) {
        out.append('"')
        for (ch in value) {
            when (ch) {
                '"' -> out.append("\\\"")
                '\\' -> out.append("\\\\")
                '\n' -> out.append("\\n")
                '\r' -> out.append("\\r")
                '\t' -> out.append("\\t")
                '\b' -> out.append("\\b")
                '\u000C' -> out.append("\\f")
                else -> if (ch < ' ') {
                    out.append("\\u").append(ch.code.toString(16).padStart(4, '0'))
                } else {
                    out.append(ch)
                }
            }
        }
        out.append('"')
    }
}

class JsonParser(private val text: String) {
    private var pos = 0

    fun atEnd(): Boolean = pos >= text.length

    fun skipWhitespace() {
        while (pos < text.length && text[pos].isWhitespace()) pos++
    }

    fun readValue(): Any? {
        skipWhitespace()
        if (atEnd()) throw JsonException("Unexpected end")
        return when (val ch = text[pos]) {
            '{' -> readObject()
            '[' -> readArray()
            '"' -> readString()
            't' -> readLiteral("true", true)
            'f' -> readLiteral("false", false)
            'n' -> readLiteral("null", null)
            else -> if (ch == '-' || ch.isDigit()) readNumber() else throw JsonException("Unexpected character '$ch' at $pos")
        }
    }

    private fun readLiteral(word: String, result: Any?): Any? {
        if (!text.startsWith(word, pos)) throw JsonException("Invalid literal at $pos")
        pos += word.length
        return result
    }

    private fun readObject(): Map<String, Any?> {
        val map = LinkedHashMap<String, Any?>()
        pos++
        skipWhitespace()
        if (peek() == '}') {
            pos++
            return map
        }
        while (true) {
            skipWhitespace()
            if (peek() != '"') throw JsonException("Expected key at $pos")
            val key = readString()
            skipWhitespace()
            if (peek() != ':') throw JsonException("Expected ':' at $pos")
            pos++
            map[key] = readValue()
            skipWhitespace()
            when (peek()) {
                ',' -> pos++
                '}' -> {
                    pos++
                    return map
                }
                else -> throw JsonException("Expected ',' or '}' at $pos")
            }
        }
    }

    private fun readArray(): List<Any?> {
        val list = ArrayList<Any?>()
        pos++
        skipWhitespace()
        if (peek() == ']') {
            pos++
            return list
        }
        while (true) {
            list.add(readValue())
            skipWhitespace()
            when (peek()) {
                ',' -> pos++
                ']' -> {
                    pos++
                    return list
                }
                else -> throw JsonException("Expected ',' or ']' at $pos")
            }
        }
    }

    private fun readString(): String {
        pos++
        val out = StringBuilder()
        while (true) {
            if (atEnd()) throw JsonException("Unterminated string")
            val ch = text[pos++]
            when (ch) {
                '"' -> return out.toString()
                '\\' -> {
                    if (atEnd()) throw JsonException("Unterminated escape")
                    when (val esc = text[pos++]) {
                        '"' -> out.append('"')
                        '\\' -> out.append('\\')
                        '/' -> out.append('/')
                        'b' -> out.append('\b')
                        'f' -> out.append('\u000C')
                        'n' -> out.append('\n')
                        'r' -> out.append('\r')
                        't' -> out.append('\t')
                        'u' -> {
                            if (pos + 4 > text.length) throw JsonException("Bad unicode escape")
                            val code = text.substring(pos, pos + 4).toIntOrNull(16)
                                ?: throw JsonException("Bad unicode escape")
                            out.append(code.toChar())
                            pos += 4
                        }
                        else -> throw JsonException("Bad escape '$esc'")
                    }
                }
                else -> out.append(ch)
            }
        }
    }

    private fun readNumber(): Any {
        val start = pos
        if (peek() == '-') pos++
        while (pos < text.length && text[pos].isDigit()) pos++
        var fractional = false
        if (pos < text.length && text[pos] == '.') {
            fractional = true
            pos++
            while (pos < text.length && text[pos].isDigit()) pos++
        }
        if (pos < text.length && (text[pos] == 'e' || text[pos] == 'E')) {
            fractional = true
            pos++
            if (pos < text.length && (text[pos] == '+' || text[pos] == '-')) pos++
            while (pos < text.length && text[pos].isDigit()) pos++
        }
        val raw = text.substring(start, pos)
        if (!fractional) {
            raw.toLongOrNull()?.let { return it }
        }
        return raw.toDoubleOrNull() ?: throw JsonException("Bad number '$raw'")
    }

    private fun peek(): Char = if (pos < text.length) text[pos] else '\u0000'
}
