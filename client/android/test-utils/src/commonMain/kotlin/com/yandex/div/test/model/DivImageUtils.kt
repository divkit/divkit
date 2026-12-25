package com.yandex.div.test.model

import com.yandex.div.core.type.Url
import com.yandex.div.model.Div
import com.yandex.div.model.DivAccessibility
import com.yandex.div.model.DivAction
import com.yandex.div.model.DivAppearanceTransition
import com.yandex.div.model.DivBackground
import com.yandex.div.model.DivExtension
import com.yandex.div.model.DivImage
import com.yandex.div.model.DivSize
import com.yandex.div.model.DivVisibility
import com.yandex.div.model.DivVisibilityAction
import com.yandex.div.model.expression.Expression

public fun image(
    accessibility: DivAccessibility? = null,
    background: List<DivBackground>? = null,
    extensions: List<DivExtension>? = null,
    height: DivSize = wrapContent(),
    id: String? = null,
    imageUrl: String?,
    preloadRequired: Boolean = false,
    preview: String? = null,
    transitionOut: DivAppearanceTransition? = null,
    visibility: DivVisibility = DivVisibility.VISIBLE,
    visibilityActions: List<DivVisibilityAction>? = null,
): Div.Image {
    return image(
        accessibility = accessibility,
        background = background,
        extensions = extensions,
        height = height,
        id = id,
        imageUrl = imageUrl?.let { constant(Url.wrap(it)) },
        preloadRequired = preloadRequired,
        preview = preview?.let { constant(it) },
        transitionOut = transitionOut,
        visibility = visibility,
        visibilityActions = visibilityActions,
    )
}

public fun image(
    accessibility: DivAccessibility? = null,
    background: List<DivBackground>? = null,
    extensions: List<DivExtension>? = null,
    height: DivSize = wrapContent(),
    id: String? = null,
    imageUrl: Expression<Url>? = null,
    preloadRequired: Boolean = false,
    preview: Expression<String>? = null,
    transitionOut: DivAppearanceTransition? = null,
    visibility: DivVisibility = DivVisibility.VISIBLE,
    visibilityActions: List<DivVisibilityAction>? = null,
): Div.Image {
    return Div.Image(
        value = DivImage(
            accessibility = accessibility,
            background = background,
            extensions = extensions,
            height = height,
            id = id,
            imageUrl = imageUrl,
            preloadRequired = constant(preloadRequired),
            preview = preview,
            transitionOut = transitionOut,
            visibility = constant(visibility),
            visibilityActions = visibilityActions,
        )
    )
}

public fun image(
    extensions: List<DivExtension>? = null,
    longTapActions: List<DivAction>,
): Div.Image = Div.Image(
    DivImage(
        extensions = extensions,
        longtapActions = longTapActions,
    )
)
