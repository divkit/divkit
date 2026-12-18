package com.yandex.div.compose.views.image

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import coil3.compose.AsyncImagePainter
import coil3.compose.rememberAsyncImagePainter
import coil3.request.ImageRequest
import coil3.transform.Transformation
import com.yandex.div.compose.di.LocalComponent
import com.yandex.div.compose.expressions.observedColorValue
import com.yandex.div.compose.expressions.observedValue
import com.yandex.div.compose.images.ImagePreview
import com.yandex.div.compose.images.ImageRequestParams
import com.yandex.div.compose.images.ImageState
import com.yandex.div.compose.images.isValidImageUri
import com.yandex.div.compose.images.rememberImageRequest
import com.yandex.div.compose.images.rememberNetworkRestoringImagePainter
import com.yandex.div.compose.images.rememberState
import com.yandex.div.compose.images.transformations.observedFallbackTransformations
import com.yandex.div.compose.utils.toAndroidUri
import com.yandex.div.model.DivBase
import com.yandex.div.model.DivImage
import com.yandex.div.model.DivSize

/**
 * Observes the loading state of the image described by [params].
 *
 * Reads of the image state storage, the preview and the painter states happen here, so the
 * caller's recomposition scope is the one invalidated by loading progress. The preview is
 * observed until the image has loaded.
 */
@Composable
internal fun observedImageModel(
    data: DivBase,
    params: DivImageParams,
): DivImageModel {
    val imageState = LocalComponent.current.imageStateStorage.rememberState(data)
    val transformations = params.filters.observedFallbackTransformations()
    val imageRequestParams = if (params.imageUrl?.isValidImageUri() == true) {
        ImageRequestParams(data = params.imageUrl, transformations = transformations)
    } else {
        null
    }
    val successfulRequestRef = remember { SuccessfulImageRequestReference() }
    val imageRequest = imageRequestParams?.let { rememberImageRequest(it) }
    val imagePainter = rememberLoadedImagePainter(
        data = data,
        imageState = imageState,
        imageRequest = imageRequest,
        successfulRequestRef = successfulRequestRef,
    )
    // Intentionally snapshot without subscribing: future successes invalidate through storage,
    // while this covers an already-successful painter retained for the same request.
    @Suppress("StateFlowValueCalledInComposition")
    val isPainterLoaded = imagePainter?.state?.value is AsyncImagePainter.State.Success &&
            successfulRequestRef.value === imageRequest
    val isImageLoaded = isPainterLoaded ||
            (imageRequest != null && imageState.isLoaded(imageRequest))

    val previewPainter = rememberPreviewPainter(
        params = params,
        transformations = transformations,
        isImageLoaded = isImageLoaded,
        imageState = imageState,
    )
    val previewState = previewPainter?.state?.collectAsState()?.value
    val isPreviewLoaded = previewState is AsyncImagePainter.State.Success
    val hasPlaceholder = !isImageLoaded && !isPreviewLoaded
    TrackImageContent(imageState, hasContent = !hasPlaceholder)
    if (imageRequest != null && imagePainter != null) {
        DisposableEffect(imageState, imageRequest, imagePainter) {
            if (isPainterLoaded && successfulRequestRef.value === imageRequest) {
                imageState.markLoaded(imageRequest)
            }
            onDispose {
                imageState.reset(imageRequest)
            }
        }
    }
    return DivImageModel(
        imagePainter = imagePainter,
        previewPainter = previewPainter,
        contentScale = params.contentScale,
        alignment = params.alignment,
        placeholderColor = if (hasPlaceholder) {
            params.placeholderColor.observedColorValue()
        } else {
            null
        },
        colorFilter = params.colorFilter,
        filters = params.filters,
        adjustViewBounds = data is DivImage,
        wrapsWidth = data.width is DivSize.WrapContent,
        wrapsHeight = data.height is DivSize.WrapContent,
    )
}

@Composable
private fun TrackImageContent(imageState: ImageState, hasContent: Boolean) {
    if (!hasContent) return
    DisposableEffect(imageState) {
        imageState.addContent()
        onDispose { imageState.removeContent() }
    }
}

@Composable
private fun rememberLoadedImagePainter(
    data: DivBase,
    imageState: ImageState,
    imageRequest: ImageRequest?,
    successfulRequestRef: SuccessfulImageRequestReference,
): AsyncImagePainter? {
    val imageStateListener = rememberImageStateListener(data, imageState)
    return imageRequest?.let { request ->
        val onState: (AsyncImagePainter.State) -> Unit = remember(
            imageState,
            request,
            imageStateListener,
        ) {
            { state: AsyncImagePainter.State ->
                if (state is AsyncImagePainter.State.Success) {
                    successfulRequestRef.value = request
                    imageState.markLoaded(request)
                }
                imageStateListener?.invoke(state)
            }
        }
        rememberNetworkRestoringImagePainter(
            model = request,
            onState = onState,
        )
    }
}

@Composable
private fun rememberPreviewPainter(
    params: DivImageParams,
    transformations: List<Transformation>,
    isImageLoaded: Boolean,
    imageState: ImageState,
): AsyncImagePainter? {
    if (params.preview == null && params.previewUrl == null) {
        return null
    }

    val component = LocalComponent.current
    // Match DivImageBinder.applyImage: a replacement preview is not high priority if the previous
    // image was loaded. Capture that state before DisposableEffect resets it on a URL change.
    // Keyed on the URL alone: other params must not reset the priority of the current image.
    val imageUrl = params.imageUrl
    val canShowHighPriorityPreview = remember(imageUrl) { mutableStateOf(!imageState.isLoaded) }
    val previewModel = if (isImageLoaded) null else params.observedPreview()
    val previewRequest = if (previewModel == null) {
        null
    } else {
        // Keep this preview's priority when SideEffect enables high priority for later previews.
        val useHighPriority = remember(imageUrl, previewModel) { canShowHighPriorityPreview.value }
        val synchronous = previewModel is ByteArray &&
                useHighPriority &&
                params.highPriorityPreview.observedValue(false)
        rememberImageRequest(
            ImageRequestParams(
                data = previewModel,
                transformations = transformations,
                synchronous = synchronous
            )
        )
    }
    if (!isImageLoaded) {
        SideEffect {
            // Later preview changes while loading can use high priority, as in
            // DivImageBinder.observePlaceholders.
            canShowHighPriorityPreview.value = true
        }
    }

    return if (!isImageLoaded && previewRequest != null) {
        rememberAsyncImagePainter(
            model = previewRequest,
            imageLoader = component.imageLoader,
            onState = component.debugConfiguration.imagePainterStateListener
        )
    } else {
        null
    }
}

@Composable
private fun DivImageParams.observedPreview(): Any? {
    val decoded = preview?.observedValue(
        transform = LocalComponent.current.imagePreviewDecoder::decodePreview
    )
    return when (decoded) {
        is ImagePreview.Url -> decoded.uri
        is ImagePreview.Base64 -> decoded.bytes
        null -> previewUrl?.observedValue()?.toAndroidUri()
    }
}

@Composable
private fun rememberImageStateListener(
    data: DivBase,
    imageState: ImageState,
): ((AsyncImagePainter.State) -> Unit)? {
    val component = LocalComponent.current
    val painterStateListener = component.debugConfiguration.imagePainterStateListener
    val animation = (data as? DivImage)?.appearanceAnimation ?: return painterStateListener
    val appearanceAnimation = imageState.appearanceAnimation
    val scope = rememberCoroutineScope()
    DisposableEffect(appearanceAnimation) {
        onDispose { appearanceAnimation.stop() }
    }
    return { state ->
        painterStateListener?.invoke(state)
        if (state is AsyncImagePainter.State.Success) {
            appearanceAnimation.onImageLoaded(
                dataSource = state.result.dataSource,
                animation = animation,
                resolver = component.expressionResolver,
                animationsEnabled = component.animationConfiguration.isEnabled,
                scope = scope,
            )
        }
    }
}

private class SuccessfulImageRequestReference {
    var value: ImageRequest? = null
}
