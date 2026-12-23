package com.yandex.div.core.type

/**
 * Validates absolute URLs and relative references using the syntax of RFC 3986.
 *
 * URL is split into scheme, authority, path, query and fragment components which are validated separately.
 * Schemes http, https, ws, wss and ftp require an authority with a non-empty host.
 * Port number, if present, must be in range 0..65535.
 * In addition to RFC 3986 characters, non-ASCII characters which are not control or whitespace characters
 * are allowed in all components except scheme, port and IP literal.
 */
internal object UrlValidator {

    fun requireValid(components: UrlComponents, allowRelative: Boolean) {
        try {
            components.validate(allowRelative)
        } catch (e: IllegalArgumentException) {
            throw IllegalArgumentException("Invalid url ${components.value}", e)
        }
    }

    private fun UrlComponents.validate(allowRelative: Boolean) {
        val schemeSeparator = schemeEnd
        val scheme = parseScheme(schemeSeparator, allowRelative)
        val requiresHost = scheme.lowercase() in SCHEMES_WITH_HOST
        var index = schemeSeparator + 1

        val authorityStart = authorityStart(index)
        if (authorityStart >= 0) {
            index = authorityEnd(authorityStart)
            checkAuthority(authorityStart, index, requiresHost)
        } else if (requiresHost) {
            fail("Expected authority", index)
        }

        val queryEnd = queryEnd(index)
        val pathEnd = pathEnd(index, queryEnd)
        checkComponent(index, pathEnd, "path") { isPathChar(it) || it == '/' }

        if (pathEnd < queryEnd) {
            checkComponent(pathEnd + 1, queryEnd, "query", ::isQueryChar)
        }

        if (queryEnd < value.length) {
            checkComponent(queryEnd + 1, value.length, "fragment", ::isQueryChar)
        }
    }

    private fun UrlComponents.parseScheme(end: Int, allowRelative: Boolean): String {
        if (end < 0 && allowRelative) {
            return ""
        }
        if (end <= 0) {
            fail("Expected scheme name", 0)
        }
        if (!value[0].isAsciiLetter()) {
            fail("Illegal character in scheme name", 0)
        }
        for (i in 1 until end) {
            if (!isSchemeChar(value[i])) {
                fail("Illegal character in scheme name", i)
            }
        }
        return value.substring(0, end)
    }

    private fun UrlComponents.checkAuthority(start: Int, end: Int, requiresHost: Boolean) {
        val hostStart = checkUserInfo(start, end)
        val portSeparator = if (hostStart < end && value[hostStart] == '[') {
            checkIpLiteral(hostStart, end)
        } else {
            checkHostname(hostStart, end)
        }
        if (requiresHost && portSeparator == hostStart) {
            fail("Expected host", hostStart)
        }
        checkPort(portSeparator + 1, end)
    }

    private fun UrlComponents.checkPort(start: Int, end: Int) {
        for (i in start until end) {
            if (!value[i].isAsciiDigit()) {
                fail("Illegal character in port number", i)
            }
        }
        if (start < end && (value.substring(start, end).toIntOrNull() ?: Int.MAX_VALUE) > MAX_PORT) {
            fail("Port number is out of range", start)
        }
    }

    /**
     * @return start index of the host.
     */
    private fun UrlComponents.checkUserInfo(start: Int, end: Int): Int {
        val userInfoSeparator = value.lastIndexOf('@', end - 1)
        if (userInfoSeparator < start) {
            return start
        }
        checkComponent(start, userInfoSeparator, "user info") {
            isUnreserved(it) || isSubDelim(it) || it == ':'
        }
        return userInfoSeparator + 1
    }

    /**
     * @return index of the port separator or [end] if there is no port.
     */
    private fun UrlComponents.checkHostname(start: Int, end: Int): Int {
        val portSeparator = value.indexOf(':', start).let {
            if (it !in 0..end) end else it
        }
        checkComponent(start, portSeparator, "hostname") { isUnreserved(it) || isSubDelim(it) }
        return portSeparator
    }

    /**
     * @return index of the port separator or [end] if there is no port.
     */
    private fun UrlComponents.checkIpLiteral(start: Int, end: Int): Int {
        val ipLiteralEnd = value.indexOf(']', start)
        if (ipLiteralEnd !in 0..<end) {
            fail("Expected closing bracket for IP literal", end)
        }
        if (!IpLiteral.isValid(value.substring(start + 1, ipLiteralEnd))) {
            fail("Malformed IP literal", start + 1)
        }
        val portSeparator = ipLiteralEnd + 1
        if (portSeparator < end && value[portSeparator] != ':') {
            fail("Illegal character in authority", portSeparator)
        }
        return portSeparator
    }

    private inline fun UrlComponents.checkComponent(
        start: Int,
        end: Int,
        component: String,
        isAllowed: (Char) -> Boolean
    ) {
        var i = start
        while (i < end) {
            val c = value[i]
            when {
                c == '%' -> {
                    val escapeEnd = escapeEnd(i, end)
                    if (escapeEnd < 0) {
                        fail("Malformed escape pair", i)
                    }
                    i = escapeEnd
                }
                isAllowed(c) || isOther(c) -> i++
                else -> fail("Illegal character in $component", i)
            }
        }
    }

    private fun UrlComponents.fail(reason: String, index: Int): Nothing {
        throw IllegalArgumentException("$reason at index $index: $value")
    }
}

private object IpLiteral {

    private const val IPV6_GROUP_COUNT = 8
    private const val IPV6_GROUP_MAX_LENGTH = 4
    private const val IPV4_GROUP_COUNT = 2
    private const val IPV4_OCTET_COUNT = 4
    private const val IPV4_OCTET_MAX_LENGTH = 3
    private const val IPV4_OCTET_MAX_VALUE = 255

    fun isValid(address: String): Boolean {
        return if (address.startsWith('v') || address.startsWith('V')) {
            isIpvFuture(address)
        } else {
            isIpv6Address(address)
        }
    }

    private fun isIpvFuture(address: String): Boolean {
        val dot = address.indexOf('.')
        if (dot < 2 || dot == address.lastIndex) {
            return false
        }
        val version = address.substring(1, dot)
        val value = address.substring(dot + 1)
        return version.all { it.isHexDigit() } && value.all { isUnreserved(it) || isSubDelim(it) || it == ':' }
    }

    private fun isIpv6Address(address: String): Boolean {
        val compression = address.indexOf("::")
        if (compression < 0) {
            return countGroups(address) == IPV6_GROUP_COUNT
        }
        if (address.indexOf("::", compression + 1) >= 0) {
            return false
        }
        val head = address.substring(0, compression)
        val tail = address.substring(compression + 2)
        val headGroups = if (head.isEmpty()) 0 else countGroups(head, allowIpv4 = false)
        val tailGroups = if (tail.isEmpty()) 0 else countGroups(tail)
        return headGroups >= 0 && tailGroups >= 0 && headGroups + tailGroups < IPV6_GROUP_COUNT
    }

    /**
     * @return number of 16-bit groups in colon separated [part] or -1 if the part is malformed.
     * Trailing IPv4 address is counted as two groups.
     */
    private fun countGroups(part: String, allowIpv4: Boolean = true): Int {
        val pieces = part.split(':')
        var groups = 0
        pieces.forEachIndexed { index, piece ->
            groups += when {
                allowIpv4 && index == pieces.lastIndex && piece.contains('.') -> {
                    if (isIpv4Address(piece)) IPV4_GROUP_COUNT else return -1
                }
                piece.length in 1..IPV6_GROUP_MAX_LENGTH && piece.all { it.isHexDigit() } -> 1
                else -> return -1
            }
        }
        return groups
    }

    private fun isIpv4Address(address: String): Boolean {
        val octets = address.split('.')
        return octets.size == IPV4_OCTET_COUNT && octets.all { octet ->
            octet.length in 1..IPV4_OCTET_MAX_LENGTH &&
                octet.all { it.isAsciiDigit() } &&
                (octet.length == 1 || octet[0] != '0') &&
                octet.toInt() <= IPV4_OCTET_MAX_VALUE
        }
    }
}

private const val MAX_ASCII_CODE = 0x7F
private const val MAX_PORT = 65535

private val SCHEMES_WITH_HOST = setOf("http", "https", "ws", "wss", "ftp")

private fun isSchemeChar(c: Char): Boolean = c.isAsciiLetter() || c.isAsciiDigit() || c == '+' || c == '-' || c == '.'

private fun isPathChar(c: Char): Boolean = isUnreserved(c) || isSubDelim(c) || c == ':' || c == '@'

private fun isQueryChar(c: Char): Boolean = isPathChar(c) || c == '/' || c == '?'

private fun isUnreserved(c: Char): Boolean {
    return c.isAsciiLetter() || c.isAsciiDigit() || c == '-' || c == '.' || c == '_' || c == '~'
}

private fun isSubDelim(c: Char): Boolean {
    return when (c) {
        '!', '$', '&', '\'', '(', ')', '*', '+', ',', ';', '=' -> true
        else -> false
    }
}

private fun isOther(c: Char): Boolean = c.code > MAX_ASCII_CODE && !c.isISOControl() && !c.isWhitespace()

private fun Char.isAsciiLetter(): Boolean = this in 'a'..'z' || this in 'A'..'Z'

private fun Char.isAsciiDigit(): Boolean = this in '0'..'9'

private fun Char.isHexDigit(): Boolean = isAsciiDigit() || this in 'a'..'f' || this in 'A'..'F'
