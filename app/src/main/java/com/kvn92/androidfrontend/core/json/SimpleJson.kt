package com.kvn92.androidfrontend.core.json

/**
 * Pure Kotlin JSON parser and serializer (zero Android imports) so JVM unit tests
 * and Android runtime share identical behavior with no extra dependencies.
 */
object SimpleJson {

    fun parse(input: String): Any? = SimpleJsonReader(input).parseValue()

    fun stringify(value: Any?, pretty: Boolean = true): String {
        val sb = StringBuilder()
        writeValue(sb, value, pretty = pretty, depth = 0)
        return sb.toString()
    }

    private fun writeValue(sb: StringBuilder, value: Any?, pretty: Boolean, depth: Int) {
        when (value) {
            null -> sb.append("null")
            is Boolean -> sb.append(if (value) "true" else "false")
            is Number -> {
                if (value is Double && (!value.isFinite())) {
                    sb.append("null")
                } else if (value is Float && (!value.isFinite())) {
                    sb.append("null")
                } else {
                    sb.append(value.toString())
                }
            }
            is String -> writeString(sb, value)
            is Map<*, *> -> {
                if (value.isEmpty()) {
                    sb.append("{}")
                    return
                }
                sb.append('{')
                var first = true
                for ((k, v) in value) {
                    if (!first) sb.append(',')
                    first = false
                    if (pretty) {
                        sb.append('\n')
                        appendIndent(sb, depth + 1)
                    }
                    writeString(sb, k?.toString().orEmpty())
                    sb.append(if (pretty) ": " else ":")
                    writeValue(sb, v, pretty = pretty, depth = depth + 1)
                }
                if (pretty) {
                    sb.append('\n')
                    appendIndent(sb, depth)
                }
                sb.append('}')
            }
            is Collection<*> -> {
                if (value.isEmpty()) {
                    sb.append("[]")
                    return
                }
                sb.append('[')
                var first = true
                for (item in value) {
                    if (!first) sb.append(',')
                    first = false
                    if (pretty) {
                        sb.append('\n')
                        appendIndent(sb, depth + 1)
                    }
                    writeValue(sb, item, pretty = pretty, depth = depth + 1)
                }
                if (pretty) {
                    sb.append('\n')
                    appendIndent(sb, depth)
                }
                sb.append(']')
            }
            else -> writeString(sb, value.toString())
        }
    }

    private fun writeString(sb: StringBuilder, text: String) {
        sb.append('"')
        for (ch in text) {
            when (ch) {
                '"' -> sb.append("\\\"")
                '\\' -> sb.append("\\\\")
                '\b' -> sb.append("\\b")
                '\u000C' -> sb.append("\\f")
                '\n' -> sb.append("\\n")
                '\r' -> sb.append("\\r")
                '\t' -> sb.append("\\t")
                else -> {
                    if (ch.code < 0x20) {
                        sb.append("\\u%04x".format(ch.code))
                    } else {
                        sb.append(ch)
                    }
                }
            }
        }
        sb.append('"')
    }

    private fun appendIndent(sb: StringBuilder, depth: Int) {
        repeat(depth) { sb.append("  ") }
    }
}

fun Map<String, Any?>.str(key: String): String? = this[key] as? String

fun Map<String, Any?>.intVal(key: String): Int? = when (val v = this[key]) {
    is Number -> v.toInt()
    is String -> v.trim().toIntOrNull()
    else -> null
}

fun Map<String, Any?>.longVal(key: String): Long? = when (val v = this[key]) {
    is Number -> v.toLong()
    is String -> v.trim().toLongOrNull()
    else -> null
}

fun Map<String, Any?>.doubleVal(key: String): Double? = when (val v = this[key]) {
    is Number -> v.toDouble()
    is String -> v.trim().toDoubleOrNull()
    else -> null
}

fun Map<String, Any?>.boolVal(key: String): Boolean? = when (val v = this[key]) {
    is Boolean -> v
    is String -> when (v.lowercase()) {
        "true", "1" -> true
        "false", "0" -> false
        else -> null
    }
    is Number -> v.toInt() != 0
    else -> null
}

@Suppress("UNCHECKED_CAST")
fun Map<String, Any?>.obj(key: String): Map<String, Any?>? = this[key] as? Map<String, Any?>

fun Map<String, Any?>.arr(key: String): List<Any?>? = this[key] as? List<Any?>

private class SimpleJsonReader(private val input: String) {
    private var index = 0

    fun parseValue(): Any? {
        skipWhitespace()
        if (index >= input.length) return null
        return when (input[index]) {
            '{' -> parseObject()
            '[' -> parseArray()
            '"' -> parseString()
            't' -> parseLiteral("true", true)
            'f' -> parseLiteral("false", false)
            'n' -> parseLiteral("null", null)
            else -> parseNumber()
        }
    }

    private fun parseObject(): Map<String, Any?> {
        val map = LinkedHashMap<String, Any?>()
        index++ // '{'
        skipWhitespace()
        if (index < input.length && input[index] == '}') {
            index++
            return map
        }
        while (index < input.length) {
            skipWhitespace()
            if (index >= input.length || input[index] != '"') break
            val key = parseString()
            skipWhitespace()
            if (index < input.length && input[index] == ':') index++
            map[key] = parseValue()
            skipWhitespace()
            if (index < input.length && input[index] == ',') {
                index++
            } else if (index < input.length && input[index] == '}') {
                index++
                break
            } else {
                break
            }
        }
        return map
    }

    private fun parseArray(): List<Any?> {
        val list = mutableListOf<Any?>()
        index++ // '['
        skipWhitespace()
        if (index < input.length && input[index] == ']') {
            index++
            return list
        }
        while (index < input.length) {
            list.add(parseValue())
            skipWhitespace()
            if (index < input.length && input[index] == ',') {
                index++
            } else if (index < input.length && input[index] == ']') {
                index++
                break
            } else {
                break
            }
        }
        return list
    }

    private fun parseString(): String {
        val sb = StringBuilder()
        index++ // '"'
        while (index < input.length) {
            val ch = input[index++]
            when (ch) {
                '"' -> return sb.toString()
                '\\' -> {
                    if (index >= input.length) break
                    when (val esc = input[index++]) {
                        '"', '\\', '/' -> sb.append(esc)
                        'b' -> sb.append('\b')
                        'f' -> sb.append('\u000C')
                        'n' -> sb.append('\n')
                        'r' -> sb.append('\r')
                        't' -> sb.append('\t')
                        'u' -> {
                            if (index + 4 <= input.length) {
                                val hex = input.substring(index, index + 4)
                                hex.toIntOrNull(16)?.let { sb.append(it.toChar()) }
                                index += 4
                            }
                        }
                        else -> sb.append(esc)
                    }
                }
                else -> sb.append(ch)
            }
        }
        return sb.toString()
    }

    private fun parseLiteral(expected: String, value: Any?): Any? {
        return if (input.startsWith(expected, startIndex = index)) {
            index += expected.length
            value
        } else {
            index = input.length
            null
        }
    }

    private fun parseNumber(): Number? {
        val start = index
        while (index < input.length && input[index] in "-+0123456789.eE") {
            index++
        }
        if (index == start) {
            index++
            return null
        }
        val token = input.substring(start, index)
        return token.toLongOrNull() ?: token.toDoubleOrNull()
    }

    private fun skipWhitespace() {
        while (index < input.length && input[index].isWhitespace()) {
            index++
        }
    }
}
