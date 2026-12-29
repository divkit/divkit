package com.yandex.div.compose.font

import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.font.Typeface
import kotlin.test.Test
import kotlin.test.assertNotSame
import kotlin.test.assertSame

class FontFamilyCacheTest {

    private val source = DivFontSource.FontFamily(FontFamily.Serif)
    private val factory = FontFamilyFactory { _, _, _ ->
        FontFamily(object : Typeface {
            override val fontFamily: FontFamily? = null
        })
    }
    private val cache = FontFamilyCache(factory)

    @Test
    fun `cache returns same FontFamily instance for the same key`() {
        assertSame(
            cache.getOrCreate(source, FontWeight.Normal, null),
            cache.getOrCreate(source, FontWeight.Normal, null)
        )
    }

    @Test
    fun `cache stores separate entries for different weights`() {
        val normal = cache.getOrCreate(source, FontWeight.Normal, null)
        val bold = cache.getOrCreate(source, FontWeight.Bold, null)
        val normalAgain = cache.getOrCreate(source, FontWeight.Normal, null)

        assertNotSame(normal, bold)
        assertSame(normal, normalAgain)
    }

    @Test
    fun `cache stores separate entries for different variation settings`() {
        val plain = cache.getOrCreate(source, FontWeight.Normal, null)
        val weighted = cache.getOrCreate(
            source,
            FontWeight.Normal,
            FontVariation.Settings(FontVariation.weight(500)),
        )

        assertNotSame(plain, weighted)
    }

    @Test
    fun `cache hits when variation settings are structurally equal`() {
        val first = cache.getOrCreate(
            source,
            FontWeight.Normal,
            FontVariation.Settings(FontVariation.weight(500)),
        )
        val second = cache.getOrCreate(
            source,
            FontWeight.Normal,
            FontVariation.Settings(FontVariation.weight(500)),
        )

        assertSame(first, second)
    }

    @Test
    fun `cache stores separate entries for different font sources`() {
        val monospaceSource = DivFontSource.FontFamily(FontFamily.Monospace)

        assertNotSame(
            cache.getOrCreate(source, FontWeight.Normal, null),
            cache.getOrCreate(monospaceSource, FontWeight.Normal, null)
        )
    }

    @Test
    fun `each FontFamilyCache instance has its own storage`() {
        val otherCache = FontFamilyCache(factory)

        assertNotSame(
            cache.getOrCreate(source, FontWeight.Normal, null),
            otherCache.getOrCreate(source, FontWeight.Normal, null)
        )
    }
}
