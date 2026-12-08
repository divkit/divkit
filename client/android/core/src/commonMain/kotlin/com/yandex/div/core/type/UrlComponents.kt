package com.yandex.div.core.type

/**
 * Reads components of URLs and relative URI references.
 */
internal object UrlComponents {

    fun scheme(url: String): String = url.substring(0, schemeEnd(url).coerceAtLeast(0))

    fun authority(url: String): String? {
        val start = schemeEnd(url) + 1
        if (!url.startsWith("//", start)) {
            return null
        }
        val end = url.indexOfAny(charArrayOf('/', '?', '#'), start + 2).orEndOf(url)
        return decode(url, start + 2, end, convertPlus = false)
    }

    private fun schemeEnd(url: String): Int {
        val separator = url.indexOfAny(SCHEME_DELIMITERS)
        return separator.takeIf { it >= 0 && url[it] == ':' } ?: -1
    }

    fun queryParameter(url: String, name: String): String? {
        val queryStart = url.indexOf('?')
        val fragmentStart = url.indexOf('#')
        if (queryStart < 0 || fragmentStart in 0 until queryStart) {
            return null
        }
        val encodedName = encodeQueryParameterName(name)
        val queryEnd = fragmentStart.orEndOf(url)
        var start = queryStart + 1
        while (start <= queryEnd) {
            val end = url.indexOf('&', start).takeIf { it in 0 until queryEnd } ?: queryEnd
            val separator = url.indexOf('=', start).takeIf { it in 0 until end } ?: end
            if (separator - start == encodedName.length && url.startsWith(encodedName, start)) {
                return decode(url, minOf(separator + 1, end), end, convertPlus = true)
            }
            start = end + 1
        }
        return null
    }

    private fun encodeQueryParameterName(name: String): String {
        if (name.all { it.isAllowedInQueryParameterName() }) {
            return name
        }
        return buildString(name.length) {
            for (byte in name.encodeToByteArray()) {
                val value = byte.toInt() and 0xFF
                val char = value.toChar()
                if (char.isAllowedInQueryParameterName()) {
                    append(char)
                } else {
                    append('%')
                    append(HEX_DIGITS[value / HEX])
                    append(HEX_DIGITS[value % HEX])
                }
            }
        }
    }

    private fun Char.isAllowedInQueryParameterName(): Boolean =
        this in 'a'..'z' || this in 'A'..'Z' || this in '0'..'9' || this in "_-!.~'()*"

    private fun decode(input: String, start: Int, end: Int, convertPlus: Boolean): String {
        val result = StringBuilder(end - start)
        var buffer: ByteArray? = null
        var index = start
        while (index < end) {
            val char = input[index]
            if (char == '%') {
                val bytes = buffer ?: ByteArray((end - index) / ESCAPE_LENGTH).also { buffer = it }
                index = result.appendDecodedEscapes(input, index, end, bytes)
            } else {
                result.append(if (convertPlus && char == '+') ' ' else char)
                index++
            }
        }
        return result.toString()
    }

    private fun StringBuilder.appendDecodedEscapes(input: String, start: Int, end: Int, bytes: ByteArray): Int {
        var index = start
        var count = 0
        do {
            val byte = escapedByte(input, index, end)
            if (byte == null) {
                append(bytes.decodeToString(0, count))
                append('\uFFFD')
                count = 0
            } else {
                bytes[count++] = byte
            }
            index += ESCAPE_LENGTH
        } while (index < end && input[index] == '%')
        append(bytes.decodeToString(0, count))
        return index
    }

    private fun escapedByte(input: String, index: Int, end: Int): Byte? {
        if (end - index < ESCAPE_LENGTH) return null
        val high = HEX_DIGITS.indexOf(input[index + 1], ignoreCase = true)
        val low = HEX_DIGITS.indexOf(input[index + 2], ignoreCase = true)
        if (high < 0 || low < 0) return null
        return (high * HEX + low).toByte()
    }

    private fun Int.orEndOf(value: String): Int = if (this < 0) value.length else this

    private val SCHEME_DELIMITERS = charArrayOf(':', '/', '?', '#')
    private const val ESCAPE_LENGTH = 3
    private const val HEX = 16
    private const val HEX_DIGITS = "0123456789ABCDEF"
}
