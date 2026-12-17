package com.yandex.div.compose.views.text

import android.net.Uri
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.text.InlineTextContent
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.PlaceholderVerticalAlign
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import com.yandex.div.compose.collection.observeBuilderDataElements
import com.yandex.div.compose.di.DivLocalComponent
import com.yandex.div.compose.di.LocalComponent
import com.yandex.div.compose.expressions.observedValue
import com.yandex.div.compose.images.ImageRequestParams
import com.yandex.div.compose.images.isValidImageUri
import com.yandex.div.compose.images.rememberImageRequest
import com.yandex.div.compose.images.rememberNetworkRestoringImagePainter
import com.yandex.div.compose.utils.createColorFilter
import com.yandex.div.compose.utils.toAndroidUri
import com.yandex.div.compose.utils.toDp
import com.yandex.div.compose.utils.toTextUnit
import com.yandex.div.model.DivFixedSize
import com.yandex.div.model.DivText
import com.yandex.div.model.DivTextAlignmentVertical

private const val INLINE_IMAGE_ID_PREFIX = "inline-image-"

/**
 * The inline images placed in [text]: the ones [imageBuilder] builds, or the static [images] otherwise.
 * Both default to the ones of this text; its custom ellipsis passes its own.
 */
@Composable
internal fun DivText.observeInlineImages(
    text: String,
    baseFontSize: Int,
    textMetrics: ObservedTextMetrics,
    textStyle: TextStyle,
    images: List<DivText.Image>? = this.images,
    imageBuilder: DivText.ImageBuilder? = this.imageBuilder,
): List<InlineImageData<Uri>> {
    val sourceImages = observeSourceImages(images, imageBuilder) ?: return emptyList()
    val positionedImages = sourceImages.observePositionedImages(text.length)
    if (positionedImages.isEmpty()) {
        return emptyList()
    }
    val sortedImages = remember(positionedImages) {
        positionedImages.sortedWith(compareBy<PositionedImage> { it.position }.thenBy { it.sourceIndex })
    }

    val lineHeight = textMetrics.lineHeight?.toTextUnit(textMetrics.fontSizeUnit)
    val fontSize = lineHeight?.let { baseFontSize.toTextUnit(textMetrics.fontSizeUnit) }
    val lineMetrics = getLineMetrics(
        textStyle = textStyle,
        isRequired = lineHeight == null && sortedImages.any { it.image.baselineOffset != null },
    )
    return sortedImages.map { positionedImage ->
        val image = positionedImage.image
        val component = positionedImage.component
        val baselineOffset = image.baselineOffset?.observedValue(component = component)?.toFloat()
        val alignment = if (baselineOffset == null) {
            image.alignmentVertical.observedValue(component = component)
        } else {
            DivTextAlignmentVertical.BASELINE
        }
        val verticalAlignment = alignment.toPlaceholderVerticalAlign()
        val tintColor = image.tintColor?.observedValue(component = component)
        val width = image.width.observedImageSize(component)
        val height = image.height.observedImageSize(component)
        val url = image.url.observedValue(component = component)
        val accessibilityDescription =
            image.accessibility?.description?.observedValue(component = component)
        val accessibilityRole = image.accessibility?.type.toRole()
        val placeholders = inlineImagePlaceholders(
            height = height.textUnit,
            verticalAlignment = verticalAlignment,
            lineHeight = lineHeight,
            fontSize = fontSize,
            baselineOffset = baselineOffset?.toTextUnit(),
            lineMetrics = lineMetrics,
        )
        InlineImageData(
            id = "$INLINE_IMAGE_ID_PREFIX${positionedImage.sourceIndex}",
            position = positionedImage.position,
            url = url.toAndroidUri(),
            width = width.textUnit,
            placeholders = placeholders,
            contentWidth = width.dp,
            contentHeight = height.dp,
            contentAlignment = alignment.toContentAlignment(),
            baselineOffset = baselineOffset?.dp ?: 0.dp,
            colorFilter = tintColor?.let {
                createColorFilter(it, image.tintMode.observedValue(component = component))
            },
            accessibilityDescription = accessibilityDescription,
            accessibilityRole = accessibilityRole,
        )
    }
}

@Composable
private fun List<ScopedImage>.observePositionedImages(textLength: Int): List<PositionedImage> {
    return mapIndexedNotNull { index, (image, component) ->
        val start = image.start.observedValue(component = component)
        if (start > textLength) {
            return@mapIndexedNotNull null
        }

        val position = when (image.indexingDirection.observedValue(component = component)) {
            DivText.Image.IndexingDirection.NORMAL -> start.toInt()
            DivText.Image.IndexingDirection.REVERSED -> textLength - start.toInt()
        }
        PositionedImage(image, component, index, position)
    }
}

/**
 * The images with the scope each one is resolved in: the ones [imageBuilder] builds, or the static
 * [images] otherwise.
 */
@Composable
private fun observeSourceImages(
    images: List<DivText.Image>?,
    imageBuilder: DivText.ImageBuilder?,
): List<ScopedImage>? {
    val component = LocalComponent.current
    imageBuilder?.let { return it.observeBuiltImages(component) }
    images ?: return null
    return remember(images, component) { images.map { ScopedImage(it, component) } }
}

/**
 * The images this builder builds, each with the scope of its `data` element.
 */
@Composable
private fun DivText.ImageBuilder.observeBuiltImages(parent: DivLocalComponent): List<ScopedImage> {
    return observeBuilderDataElements(
        propertyName = "image_builder",
        elements = data.observedValue(),
        dataElementName = dataElementName,
        parent = parent,
    ) { element ->
        observeSelectedImage(element.component)?.let { ScopedImage(it, element.component) }
    }
}

@Composable
private fun DivText.ImageBuilder.observeSelectedImage(
    component: DivLocalComponent,
): DivText.Image? {
    for (prototype in prototypes) {
        if (prototype.selector.observedValue(component = component)) {
            return prototype.image
        }
    }
    return null
}

@Composable
internal fun rememberInlineContent(images: List<InlineImageData<Uri>>): Map<String, InlineTextContent> =
    rememberInlineContent(images) { InlineImage(it) }

@Composable
private fun InlineImage(image: InlineImageData<Uri>) {
    if (!image.url.isValidImageUri()) {
        Box(modifier = Modifier.fillMaxSize().inlineImageAccessibility(image))
        return
    }

    val painter = rememberNetworkRestoringImagePainter(
        model = rememberImageRequest(
            ImageRequestParams(
                data = image.url,
                limitToDisplaySize = true,
            )
        )
    )
    Box(modifier = Modifier.fillMaxSize()) {
        Image(
            modifier = Modifier
                .align(image.contentAlignment)
                .layoutInlineImage(image)
                .inlineImageAccessibility(image),
            painter = painter,
            contentDescription = null,
            contentScale = ContentScale.FillBounds,
            colorFilter = image.colorFilter,
        )
    }
}

private fun Modifier.inlineImageAccessibility(image: InlineImageData<Uri>): Modifier {
    val description = image.accessibilityDescription ?: return this
    return semantics(mergeDescendants = true) {
        contentDescription = description
        image.accessibilityRole?.let { role = it }
    }
}

@Composable
private fun DivFixedSize.observedImageSize(component: DivLocalComponent): ObservedImageSize {
    val value = value.observedValue(component = component).toInt()
    val unit = unit.observedValue(component = component)
    return ObservedImageSize(
        textUnit = value.toTextUnit(unit),
        dp = value.toFloat().toDp(unit),
    )
}

@Composable
@ReadOnlyComposable
private fun Float.toTextUnit(): TextUnit {
    return with(LocalDensity.current) { dp.toSp() }
}

private fun DivTextAlignmentVertical.toContentAlignment(): Alignment {
    return when (this) {
        DivTextAlignmentVertical.TOP -> Alignment.TopStart
        DivTextAlignmentVertical.CENTER -> Alignment.CenterStart
        DivTextAlignmentVertical.BASELINE,
        DivTextAlignmentVertical.BOTTOM -> Alignment.BottomStart
    }
}

@Immutable
private data class ObservedImageSize(
    val textUnit: TextUnit,
    val dp: Dp,
)

private data class ScopedImage(
    val image: DivText.Image,
    val component: DivLocalComponent,
)

private data class PositionedImage(
    val image: DivText.Image,
    val component: DivLocalComponent,
    val sourceIndex: Int,
    val position: Int,
)

private fun DivTextAlignmentVertical.toPlaceholderVerticalAlign(): PlaceholderVerticalAlign {
    return when (this) {
        DivTextAlignmentVertical.TOP -> PlaceholderVerticalAlign.Top
        DivTextAlignmentVertical.CENTER -> PlaceholderVerticalAlign.Center
        DivTextAlignmentVertical.BASELINE -> PlaceholderVerticalAlign.AboveBaseline
        DivTextAlignmentVertical.BOTTOM -> PlaceholderVerticalAlign.Bottom
    }
}

private fun DivText.Image.Accessibility.Type?.toRole(): Role? {
    return when (this) {
        DivText.Image.Accessibility.Type.BUTTON -> Role.Button
        DivText.Image.Accessibility.Type.IMAGE,
        DivText.Image.Accessibility.Type.AUTO -> Role.Image
        DivText.Image.Accessibility.Type.NONE,
        DivText.Image.Accessibility.Type.TEXT,
        null -> null
    }
}
