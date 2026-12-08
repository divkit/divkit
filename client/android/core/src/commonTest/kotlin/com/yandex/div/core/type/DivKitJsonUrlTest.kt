package com.yandex.div.core.type

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNull

class DivKitJsonUrlTest {

    @Test
    fun `DivKit JSON preserves relative references`() {
        val relative = Url.createUnchecked("details?next=https://divkit.tech")
        val networkPath = Url.createUnchecked("//divkit.tech/details")
        val empty = Url.createUnchecked("")

        assertEquals("details?next=https://divkit.tech", relative.toString())
        assertEquals("", relative.scheme)
        assertNull(relative.authority)
        assertEquals("https://divkit.tech", relative.getQueryParameter("next"))
        assertEquals("", networkPath.scheme)
        assertEquals("divkit.tech", networkPath.authority)
        assertEquals("", empty.toString())
        assertEquals("", empty.scheme)
        assertNull(empty.authority)
    }

    @Test
    fun `DivKit JSON preserves raw URLs independently of URI syntax validation`() {
        val rawUrls = listOf(
            "https://divkit.tech?tags[]=one",
            "https://divkit.tech/%2Z",
            "data:image/svg+xml,%3Csvg width='10'/%3E",
        )
        for (rawUrl in rawUrls) {
            assertEquals(rawUrl, Url.createUnchecked(rawUrl).toString())
            assertFailsWith<IllegalArgumentException> { Url.create(rawUrl) }
        }
    }

    @Test
    fun `raw DivKit URL queries replace malformed percent escapes`() {
        val cases = mapOf(
            "100%" to "100\uFFFD",
            "%2" to "\uFFFD",
            "%41%ZZ%42-100%25" to "A\uFFFDB-100%",
            "%E2%28" to "\uFFFD(",
            "%D0%9F+ok" to "П ok",
            "%０1" to "\uFFFD",
        )
        for ((raw, decoded) in cases) {
            val url = Url.createUnchecked("div-action://set_variable?value=$raw&other=1")
            assertEquals(decoded, url.getQueryParameter("value"), raw)
            assertEquals("1", url.getQueryParameter("other"), raw)
        }
    }
}
