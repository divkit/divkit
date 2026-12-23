package com.yandex.div.compose.views.text

import androidx.compose.ui.Alignment
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.LinkAnnotation
import androidx.compose.ui.text.PlaceholderVerticalAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.yandex.div.core.type.Url
import kotlin.test.Test
import kotlin.test.assertEquals

class InlineImagesTest {

    @Test
    fun `images are inserted at original text offsets`() {
        val builder = AnnotatedString.Builder()

        val offsets = builder.appendTextWithInlineImages(
            text = "abc",
            images = listOf(
                inlineImage(id = "first", position = 0),
                inlineImage(id = "second", position = 2),
            ),
        )

        assertEquals("\u2060ab\u2060\u2060c", builder.toAnnotatedString().text)
        assertEquals(1, offsets.rangeStart(0))
        assertEquals(3, offsets.rangeEnd(2))
    }

    @Test
    fun `images at consecutive offsets share a word boundary`() {
        val builder = AnnotatedString.Builder()

        builder.appendTextWithInlineImages(
            text = "abc",
            images = listOf(
                inlineImage(id = "first", position = 1),
                inlineImage(id = "second", position = 2),
            ),
        )

        assertEquals("a\u2060\u2060b\u2060c", builder.toAnnotatedString().text)
    }

    @Test
    fun `images at the same offset keep their input order`() {
        val builder = AnnotatedString.Builder()

        builder.appendTextWithInlineImages(
            text = "ab",
            images = listOf(
                inlineImage(id = "first", position = 1),
                inlineImage(id = "second", position = 1),
            ),
        )

        val text = builder.toAnnotatedString()
        assertEquals(
            listOf("first", "second"),
            text.getStringAnnotations(0, text.length).map { it.item },
        )
        assertEquals("a\u2060\u2060\u2060\u2060b", text.text)
    }

    @Test
    fun `links ending and starting at an insertion exclude the image`() {
        val builder = AnnotatedString.Builder()
        val left = LinkAnnotation.Url("https://divkit.tech/left")
        val right = LinkAnnotation.Url("https://divkit.tech/right")

        val offsets = builder.appendTextWithInlineImages(
            text = "abc",
            images = listOf(inlineImage(id = "image", position = 1)),
        )
        builder.addLink(left, offsets.rangeStart(0), offsets.rangeEnd(1))
        builder.addLink(right, offsets.rangeStart(1), offsets.rangeEnd(3))

        val text = builder.toAnnotatedString()
        assertEquals(
            listOf<AnnotatedString.Range<LinkAnnotation>>(
                AnnotatedString.Range(left, start = 0, end = 1),
                AnnotatedString.Range(right, start = 3, end = 5),
            ),
            text.getLinkAnnotations(0, text.length),
        )
    }

    private fun inlineImage(
        id: String,
        position: Int,
    ) = InlineImageData(
        id = id,
        position = position,
        url = Url.absolute("https://divkit.tech/$id.png"),
        width = 1.sp,
        placeholders = InlineImagePlaceholders(
            height = 1.sp,
            verticalAlignment = PlaceholderVerticalAlign.Center,
        ),
        contentWidth = 1.dp,
        contentHeight = 1.dp,
        contentAlignment = Alignment.CenterStart,
        baselineOffset = 0.dp,
        colorFilter = null,
        accessibilityDescription = null,
        accessibilityRole = null,
    )
}
