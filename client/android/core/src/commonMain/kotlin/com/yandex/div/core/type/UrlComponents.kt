package com.yandex.div.core.type

/**
 * Reads components of URLs and relative URI references.
 */
internal class UrlComponents(
    val value: String
) {

    val scheme: String
        get() = value.substring(0, schemeEnd.coerceAtLeast(0))

    val schemeEnd: Int
        get() {
            val separator = value.indexOfAny(SCHEME_DELIMITERS)
            return separator.takeIf { it >= 0 && value[it] == ':' } ?: -1
        }

    val authority: String?
        get() {
            val start = authorityStart(schemeEnd + 1)
            if (start < 0) return null
            return decode(value, start, authorityEnd(start), convertPlus = false)
        }

    fun authorityStart(afterScheme: Int): Int = if (value.startsWith("//", afterScheme)) afterScheme + 2 else -1

    fun authorityEnd(start: Int): Int = value.indexOfAny(AUTHORITY_DELIMITERS, start).orEnd()

    fun pathEnd(start: Int, queryEnd: Int): Int = minOf(value.indexOf('?', start).orEnd(), queryEnd)

    fun queryEnd(start: Int): Int = value.indexOf('#', start).orEnd()

    fun getQueryParameter(name: String): String? {
        val queryEnd = queryEnd(0)
        val pathEnd = pathEnd(0, queryEnd)
        if (pathEnd == queryEnd) return null
        val encodedName = encodeQueryParameterName(name)
        var start = pathEnd + 1
        while (start <= queryEnd) {
            val end = value.indexOf('&', start).takeIf { it in 0 until queryEnd } ?: queryEnd
            val separator = value.indexOf('=', start).takeIf { it in 0 until end } ?: end
            if (separator - start == encodedName.length && value.startsWith(encodedName, start)) {
                return decode(value, minOf(separator + 1, end), end, convertPlus = true)
            }
            start = end + 1
        }
        return null
    }

    fun escapeEnd(start: Int, componentEnd: Int): Int =
        if (escapedByte(value, start, componentEnd) >= 0) start + ESCAPE_LENGTH else -1

    private fun Int.orEnd(): Int = if (this < 0) value.length else this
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
        if (byte < 0) {
            append(bytes.decodeToString(0, count))
            append('\uFFFD')
            count = 0
        } else {
            bytes[count++] = byte.toByte()
        }
        index += ESCAPE_LENGTH
    } while (index < end && input[index] == '%')
    append(bytes.decodeToString(0, count))
    return index
}

private fun escapedByte(input: String, index: Int, end: Int): Int {
    if (end - index < ESCAPE_LENGTH) return -1
    val high = input[index + 1].hexValue()
    val low = input[index + 2].hexValue()
    if (high < 0 || low < 0) return -1
    return high * HEX + low
}

private fun Char.hexValue(): Int = when (this) {
    in '0'..'9' -> this - '0'
    in 'A'..'F' -> this - 'A' + HEX_LETTER_OFFSET
    in 'a'..'f' -> this - 'a' + HEX_LETTER_OFFSET
    else -> -1
}

private val SCHEME_DELIMITERS = charArrayOf(':', '/', '?', '#')
private val AUTHORITY_DELIMITERS = charArrayOf('/', '?', '#')

private const val ESCAPE_LENGTH = 3
private const val HEX = 16
private const val HEX_LETTER_OFFSET = 10
private const val HEX_DIGITS = "0123456789ABCDEF"
