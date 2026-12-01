package com.example.data.geo

/**
 * Parseur JSON pur Kotlin sans dépendance externe ni API framework `org.json`.
 * Garantit un fonctionnement identique sur Android et dans les tests unitaires JVM.
 */
internal class GeoJsonParser(private val src: String) {
    private var pos = 0

    fun parseValue(): Any? {
        skipWhitespace()
        if (pos >= src.length) throw IllegalArgumentException("Fin de JSON inattendue")
        return when (val c = src[pos]) {
            '{' -> parseObject()
            '[' -> parseArray()
            '"' -> parseString()
            't', 'f' -> parseBoolean()
            'n' -> parseNull()
            '-', in '0'..'9' -> parseNumber()
            else -> throw IllegalArgumentException("Caractère JSON inattendu '$c' à la position $pos")
        }
    }

    private fun parseObject(): Map<String, Any?> {
        expect('{')
        val map = LinkedHashMap<String, Any?>()
        skipWhitespace()
        if (peek() == '}') {
            pos++
            return map
        }
        while (true) {
            skipWhitespace()
            val key = parseString()
            skipWhitespace()
            expect(':')
            val value = parseValue()
            map[key] = value
            skipWhitespace()
            when (peek()) {
                ',' -> pos++
                '}' -> {
                    pos++
                    return map
                }
                else -> throw IllegalArgumentException("Attendu ',' ou '}' à la position $pos")
            }
        }
    }

    private fun parseArray(): List<Any?> {
        expect('[')
        val list = ArrayList<Any?>()
        skipWhitespace()
        if (peek() == ']') {
            pos++
            return list
        }
        while (true) {
            list.add(parseValue())
            skipWhitespace()
            when (peek()) {
                ',' -> pos++
                ']' -> {
                    pos++
                    return list
                }
                else -> throw IllegalArgumentException("Attendu ',' ou ']' à la position $pos")
            }
        }
    }

    private fun parseString(): String {
        expect('"')
        val sb = StringBuilder()
        while (pos < src.length) {
            val c = src[pos++]
            when (c) {
                '"' -> return sb.toString()
                '\\' -> {
                    if (pos >= src.length) throw IllegalArgumentException("Séquence d'échappement tronquée")
                    when (val esc = src[pos++]) {
                        '"', '\\', '/' -> sb.append(esc)
                        'b' -> sb.append('\b')
                        'f' -> sb.append('\u000C')
                        'n' -> sb.append('\n')
                        'r' -> sb.append('\r')
                        't' -> sb.append('\t')
                        'u' -> {
                            if (pos + 4 > src.length) throw IllegalArgumentException("Échappement unicode invalide")
                            val hex = src.substring(pos, pos + 4)
                            sb.append(hex.toInt(16).toChar())
                            pos += 4
                        }
                        else -> sb.append(esc)
                    }
                }
                else -> sb.append(c)
            }
        }
        throw IllegalArgumentException("Chaîne JSON non terminée")
    }

    private fun parseNumber(): Number {
        val start = pos
        if (src[pos] == '-') pos++
        while (pos < src.length && src[pos].isDigit()) pos++
        var isFloat = false
        if (pos < src.length && src[pos] == '.') {
            isFloat = true
            pos++
            while (pos < src.length && src[pos].isDigit()) pos++
        }
        if (pos < src.length && (src[pos] == 'e' || src[pos] == 'E')) {
            isFloat = true
            pos++
            if (pos < src.length && (src[pos] == '+' || src[pos] == '-')) pos++
            while (pos < src.length && src[pos].isDigit()) pos++
        }
        val raw = src.substring(start, pos)
        return if (isFloat) raw.toDouble() else raw.toLongOrNull() ?: raw.toDouble()
    }

    private fun parseBoolean(): Boolean {
        return if (src.startsWith("true", pos)) {
            pos += 4
            true
        } else if (src.startsWith("false", pos)) {
            pos += 5
            false
        } else {
            throw IllegalArgumentException("Booléen JSON invalide à la position $pos")
        }
    }

    private fun parseNull(): Any? {
        if (src.startsWith("null", pos)) {
            pos += 4
            return null
        }
        throw IllegalArgumentException("Littéral null invalide à la position $pos")
    }

    private fun skipWhitespace() {
        while (pos < src.length && src[pos].isWhitespace()) pos++
    }

    private fun peek(): Char = if (pos < src.length) src[pos] else '\u0000'

    private fun expect(expected: Char) {
        if (pos >= src.length || src[pos] != expected) {
            throw IllegalArgumentException("Attendu '$expected' à la position $pos")
        }
        pos++
    }

    companion object {
        @Suppress("UNCHECKED_CAST")
        fun parseObjectOrNull(text: String): Map<String, Any?>? = try {
            GeoJsonParser(text).parseValue() as? Map<String, Any?>
        } catch (_: Exception) {
            null
        }

        @Suppress("UNCHECKED_CAST")
        fun parseArrayOrNull(text: String): List<Any?>? = try {
            GeoJsonParser(text).parseValue() as? List<Any?>
        } catch (_: Exception) {
            null
        }
    }
}

@Suppress("UNCHECKED_CAST")
internal fun Any?.asJsonObject(): Map<String, Any?>? = this as? Map<String, Any?>

@Suppress("UNCHECKED_CAST")
internal fun Any?.asJsonArray(): List<Any?>? = this as? List<Any?>

internal fun Map<String, Any?>.optStr(key: String, default: String = ""): String {
    val v = this[key] ?: return default
    return when (v) {
        is String -> v
        is Number, is Boolean -> v.toString()
        else -> default
    }
}

internal fun Map<String, Any?>.optDbl(key: String, default: Double): Double {
    val v = this[key] ?: return default
    return when (v) {
        is Number -> v.toDouble()
        is String -> v.toDoubleOrNull() ?: default
        else -> default
    }
}

internal fun Map<String, Any?>.optNullableDbl(vararg keys: String): Double? {
    for (k in keys) {
        val v = this[k] ?: continue
        when (v) {
            is Number -> return v.toDouble()
            is String -> v.toDoubleOrNull()?.let { return it }
        }
    }
    return null
}

internal fun Map<String, Any?>.optArr(key: String): List<Any?>? = this[key].asJsonArray()

internal fun Map<String, Any?>.optObj(key: String): Map<String, Any?>? = this[key].asJsonObject()
