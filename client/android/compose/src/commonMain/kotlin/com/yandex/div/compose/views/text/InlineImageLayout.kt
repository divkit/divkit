package com.yandex.div.compose.views.text

import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.foundation.text.InlineTextContent
import androidx.compose.foundation.text.appendInlineContent
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.Placeholder
import androidx.compose.ui.text.PlaceholderVerticalAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.sp
import com.yandex.div.compose.font.LineMetrics

private const val WORD_JOINER = '\u2060'

@Immutable
internal data class InlineImageData<Source>(
    val id: String,
    val position: Int,
    val url: Source,
    val width: TextUnit,
    val placeholders: InlineImagePlaceholders,
    val contentWidth: Dp,
    val contentHeight: Dp,
    val contentAlignment: Alignment,
    val baselineOffset: Dp,
    val colorFilter: ColorFilter?,
    val accessibilityDescription: String?,
    val accessibilityRole: Role?,
)

@Immutable
internal data class InlineImagePlaceholders(
    val height: TextUnit,
    val verticalAlignment: PlaceholderVerticalAlign,
    val alignsToLine: Boolean = false,
    val descentHeight: TextUnit? = null,
)

internal fun inlineImagePlaceholders(
    height: TextUnit,
    verticalAlignment: PlaceholderVerticalAlign,
    lineHeight: TextUnit?,
    fontSize: TextUnit?,
    baselineOffset: TextUnit?,
    lineMetrics: LineMetrics?,
): InlineImagePlaceholders {
    if (baselineOffset != null && lineHeight == null && lineMetrics != null) {
        val requiredDescent = maxTextUnit(lineMetrics.descent, (-baselineOffset.value).sp)
        return InlineImagePlaceholders(
            height = maxTextUnit(lineMetrics.ascent, addTextUnits(height, baselineOffset)),
            verticalAlignment = PlaceholderVerticalAlign.AboveBaseline,
            descentHeight = if (requiredDescent.value > lineMetrics.descent.value) {
                addTextUnits(lineMetrics.ascent, requiredDescent)
            } else {
                null
            },
        )
    }

    val constrainsLineHeight = lineHeight?.let { it < height } == true
    val alignsToLine =
        constrainsLineHeight && verticalAlignment != PlaceholderVerticalAlign.AboveBaseline
    return InlineImagePlaceholders(
        height = when {
            alignsToLine -> 0.sp
            constrainsLineHeight -> fontSize ?: height
            else -> height
        },
        verticalAlignment = if (baselineOffset != null || constrainsLineHeight) {
            PlaceholderVerticalAlign.AboveBaseline
        } else {
            verticalAlignment
        },
        alignsToLine = alignsToLine,
    )
}

private fun addTextUnits(first: TextUnit, second: TextUnit): TextUnit =
    (first.value + second.value).sp

private fun maxTextUnit(first: TextUnit, second: TextUnit): TextUnit =
    maxOf(first.value, second.value).sp

@Composable
internal fun <Source> rememberInlineContent(
    images: List<InlineImageData<Source>>,
    content: @Composable (InlineImageData<Source>) -> Unit,
): Map<String, InlineTextContent> {
    return remember(images, content) {
        buildMap {
            images.forEach { image ->
                put(
                    image.id,
                    InlineTextContent(
                        placeholder = Placeholder(
                            width = image.width,
                            height = image.placeholders.height,
                            placeholderVerticalAlign = image.placeholders.verticalAlignment,
                        ),
                        children = { content(image) },
                    )
                )
                image.placeholders.descentHeight?.let { height ->
                    put(
                        image.descentPlaceholderId,
                        InlineTextContent(
                            placeholder = Placeholder(
                                width = 0.sp,
                                height = height,
                                placeholderVerticalAlign = PlaceholderVerticalAlign.Top,
                            ),
                            children = {},
                        )
                    )
                }
            }
        }
    }
}

internal class TextLineBounds(val end: Int, val top: Int, val bottom: Int)

private val LocalLineBounds = compositionLocalOf<IntRange?> { null }

internal fun Map<String, InlineTextContent>.alignedToLines(
    text: AnnotatedString,
    lines: List<TextLineBounds>,
): Map<String, InlineTextContent> {
    val aligned = text.getStringAnnotations(0, text.length).mapNotNull { annotation ->
        val content = this[annotation.item] ?: return@mapNotNull null
        val line = lines.find { annotation.start < it.end } ?: return@mapNotNull null
        annotation.item to InlineTextContent(content.placeholder) { alternateText ->
            CompositionLocalProvider(LocalLineBounds provides line.top..line.bottom) {
                content.children(alternateText)
            }
        }
    }
    return if (aligned.isEmpty()) this else this + aligned
}

internal fun AnnotatedString.Builder.appendTextWithInlineImages(
    text: String,
    images: List<InlineImageData<*>>,
): OriginalTextOffsets {
    val beforeInlineContent = IntArray(text.length + 1)
    val afterInlineContent = IntArray(text.length + 1)
    var imageIndex = 0

    for (textIndex in 0..text.length) {
        beforeInlineContent[textIndex] = length
        while (imageIndex < images.size && images[imageIndex].position == textIndex) {
            val previousPosition = images.getOrNull(imageIndex - 1)?.position
            if (previousPosition?.plus(1) != textIndex &&
                textIndex > 0 && !text[textIndex - 1].isWhitespace()
            ) {
                append(WORD_JOINER)
            }
            appendInlineContent(images[imageIndex].id, WORD_JOINER.toString())
            if (images[imageIndex].placeholders.descentHeight != null) {
                appendInlineContent(images[imageIndex].descentPlaceholderId, WORD_JOINER.toString())
            }
            imageIndex++
        }
        afterInlineContent[textIndex] = length
        if (textIndex < text.length) {
            append(text[textIndex])
        }
    }

    return OriginalTextOffsets(beforeInlineContent, afterInlineContent)
}

internal class OriginalTextOffsets(
    private val beforeInlineContent: IntArray,
    private val afterInlineContent: IntArray,
) {
    fun rangeStart(offset: Int): Int = afterInlineContent[offset]

    fun rangeEnd(offset: Int): Int = beforeInlineContent[offset]
}

@Composable
internal fun Modifier.layoutInlineImage(image: InlineImageData<*>): Modifier {
    val lineBounds = LocalLineBounds.current?.takeIf { image.placeholders.alignsToLine }
    return alignedTo(image, lineBounds)
        .requiredSize(image.contentWidth, image.contentHeight)
        .offset(y = -image.baselineOffset)
}

private fun Modifier.alignedTo(image: InlineImageData<*>, lineBounds: IntRange?): Modifier {
    if (lineBounds == null) return wrapContentSize(image.contentAlignment, unbounded = true)
    return wrapContentSize(Alignment.TopStart, unbounded = true).offset {
        val size = IntSize(0, image.contentHeight.roundToPx())
        val space = IntSize(0, lineBounds.last - lineBounds.first)
        val offset = image.contentAlignment.align(size, space, LayoutDirection.Ltr)
        IntOffset(0, lineBounds.first + offset.y)
    }
}

private val InlineImageData<*>.descentPlaceholderId: String
    get() = "$id-descent"
