package com.yandex.div.test.model

import com.yandex.div.core.type.Color
import com.yandex.div.core.type.Url
import com.yandex.div.model.Div
import com.yandex.div.model.DivAccessibility
import com.yandex.div.model.DivAction
import com.yandex.div.model.DivAlignmentHorizontal
import com.yandex.div.model.DivAlignmentVertical
import com.yandex.div.model.DivAnimator
import com.yandex.div.model.DivAppearanceTransition
import com.yandex.div.model.DivBackground
import com.yandex.div.model.DivDisappearAction
import com.yandex.div.model.DivEdgeInsets
import com.yandex.div.model.DivExtension
import com.yandex.div.model.DivFixedSize
import com.yandex.div.model.DivFocus
import com.yandex.div.model.DivFunction
import com.yandex.div.model.DivLayoutProvider
import com.yandex.div.model.DivSize
import com.yandex.div.model.DivSizeUnit
import com.yandex.div.model.DivText
import com.yandex.div.model.DivTextAlignmentVertical
import com.yandex.div.model.DivTextGradient
import com.yandex.div.model.DivTextRangeBackground
import com.yandex.div.model.DivTextRangeBorder
import com.yandex.div.model.DivTextRangeMask
import com.yandex.div.model.DivTooltip
import com.yandex.div.model.DivTransform
import com.yandex.div.model.DivTransitionTrigger
import com.yandex.div.model.DivTrigger
import com.yandex.div.model.DivVariable
import com.yandex.div.model.DivVisibility
import com.yandex.div.model.DivVisibilityAction
import com.yandex.div.model.expression.Expression

public fun text(
    accessibility: DivAccessibility? = null,
    action: DivAction? = null,
    alignmentHorizontal: Expression<DivAlignmentHorizontal>? = null,
    alignmentVertical: Expression<DivAlignmentVertical>? = null,
    alpha: Expression<Double> = constant(1.0),
    animators: List<DivAnimator>? = null,
    backgrounds: List<DivBackground>? = null,
    captureFocusOnAction: Expression<Boolean> = constant(true),
    disappearActions: List<DivDisappearAction>? = null,
    doubleTapActions: List<DivAction>? = null,
    extensions: List<DivExtension>? = null,
    focus: DivFocus? = null,
    height: DivSize = wrapContent(),
    hoverStartActions: List<DivAction>? = null,
    hoverEndActions: List<DivAction>? = null,
    id: String? = null,
    images: List<DivText.Image>? = null,
    longTapActions: List<DivAction>? = null,
    margins: DivEdgeInsets? = null,
    paddings: DivEdgeInsets? = null,
    pressStartActions: List<DivAction>? = null,
    pressEndActions: List<DivAction>? = null,
    selectedActions: List<DivAction>? = null,
    text: String,
    textGradient: DivTextGradient? = null,
    tooltips: List<DivTooltip>? = null,
    transform: DivTransform? = null,
    transitionIn: DivAppearanceTransition? = null,
    transitionOut: DivAppearanceTransition? = null,
    transitionTriggers: List<DivTransitionTrigger>? = null,
    triggers: List<DivTrigger>? = null,
    variables: List<DivVariable>? = null,
    visibility: Expression<DivVisibility> = constant(DivVisibility.VISIBLE),
    visibilityActions: List<DivVisibilityAction>? = null
): Div.Text {
    return text(
        accessibility = accessibility,
        action = action,
        alignmentHorizontal = alignmentHorizontal,
        alignmentVertical = alignmentVertical,
        alpha = alpha,
        animators = animators,
        backgrounds = backgrounds,
        captureFocusOnAction = captureFocusOnAction,
        disappearActions = disappearActions,
        doubleTapActions = doubleTapActions,
        extensions = extensions,
        focus = focus,
        height = height,
        hoverStartActions = hoverStartActions,
        hoverEndActions = hoverEndActions,
        id = id,
        images = images,
        longTapActions = longTapActions,
        margins = margins,
        paddings = paddings,
        pressStartActions = pressStartActions,
        pressEndActions = pressEndActions,
        selectedActions = selectedActions,
        text = constant(text),
        textGradient = textGradient,
        tooltips = tooltips,
        transform = transform,
        transitionIn = transitionIn,
        transitionOut = transitionOut,
        transitionTriggers = transitionTriggers,
        triggers = triggers,
        variables = variables,
        visibility = visibility,
        visibilityActions = visibilityActions
    )
}

public fun text(
    accessibility: DivAccessibility? = null,
    action: DivAction? = null,
    actions: List<DivAction>? = null,
    alignmentHorizontal: Expression<DivAlignmentHorizontal>? = null,
    alignmentVertical: Expression<DivAlignmentVertical>? = null,
    alpha: Expression<Double> = constant(1.0),
    animators: List<DivAnimator>? = null,
    autoEllipsize: Expression<Boolean>? = null,
    backgrounds: List<DivBackground>? = null,
    captureFocusOnAction: Expression<Boolean> = constant(true),
    columnSpan: Expression<Long> = constant(1L),
    disappearActions: List<DivDisappearAction>? = null,
    doubleTapActions: List<DivAction>? = null,
    ellipsis: DivText.Ellipsis? = null,
    extensions: List<DivExtension>? = null,
    focus: DivFocus? = null,
    focusedTextColor: Expression<Color>? = null,
    fontSize: Long = 12,
    functions: List<DivFunction>? = null,
    height: DivSize = wrapContent(),
    hoverStartActions: List<DivAction>? = null,
    hoverEndActions: List<DivAction>? = null,
    id: String? = null,
    imageBuilder: DivText.ImageBuilder? = null,
    images: List<DivText.Image>? = null,
    layoutProvider: DivLayoutProvider? = null,
    lineHeight: Long? = null,
    longTapActions: List<DivAction>? = null,
    margins: DivEdgeInsets? = null,
    maxLines: Long? = null,
    minHiddenLines: Expression<Long>? = null,
    paddings: DivEdgeInsets? = null,
    rangeBuilder: DivText.RangeBuilder? = null,
    ranges: List<DivText.Range>? = null,
    selectable: Boolean = false,
    pressStartActions: List<DivAction>? = null,
    pressEndActions: List<DivAction>? = null,
    selectedActions: List<DivAction>? = null,
    text: Expression<String>,
    textColor: Color? = null,
    textColorExpression: Expression<Color>? = null,
    textGradient: DivTextGradient? = null,
    truncate: DivText.Truncate = DivText.Truncate.END,
    truncatePolicy: DivText.TruncatePolicy = DivText.TruncatePolicy.GRAPHEME,
    tooltips: List<DivTooltip>? = null,
    transform: DivTransform? = null,
    transitionIn: DivAppearanceTransition? = null,
    transitionOut: DivAppearanceTransition? = null,
    transitionTriggers: List<DivTransitionTrigger>? = null,
    triggers: List<DivTrigger>? = null,
    variables: List<DivVariable>? = null,
    visibility: Expression<DivVisibility> = constant(DivVisibility.VISIBLE),
    visibilityActions: List<DivVisibilityAction>? = null,
    width: DivSize = matchParent(),
    fontSizeUnit: DivSizeUnit = DivSizeUnit.SP,
): Div.Text {
    return Div.Text(
        value = DivText(
            accessibility = accessibility,
            action = action,
            actions = actions,
            alignmentHorizontal = alignmentHorizontal,
            alignmentVertical = alignmentVertical,
            alpha = alpha,
            animators = animators,
            autoEllipsize = autoEllipsize,
            background = backgrounds,
            captureFocusOnAction = captureFocusOnAction,
            columnSpan = columnSpan,
            disappearActions = disappearActions,
            doubletapActions = doubleTapActions,
            ellipsis = ellipsis,
            extensions = extensions,
            focus = focus,
            focusedTextColor = focusedTextColor,
            functions = functions,
            fontSize = constant(fontSize),
            fontSizeUnit = constant(fontSizeUnit),
            height = height,
            hoverStartActions = hoverStartActions,
            hoverEndActions = hoverEndActions,
            id = id,
            imageBuilder = imageBuilder,
            images = images,
            layoutProvider = layoutProvider,
            lineHeight = lineHeight?.let { constant(it) },
            longtapActions = longTapActions,
            margins = margins,
            maxLines = maxLines?.let { constant(it) },
            minHiddenLines = minHiddenLines,
            paddings = paddings,
            rangeBuilder = rangeBuilder,
            ranges = ranges,
            selectable = constant(selectable),
            pressStartActions = pressStartActions,
            pressEndActions = pressEndActions,
            selectedActions = selectedActions,
            text = text,
            textGradient = textGradient,
            truncate = constant(truncate),
            truncatePolicy = constant(truncatePolicy),
            textColor = textColorExpression ?: constant(textColor ?: Color.rgb(0, 0, 0)),
            tooltips = tooltips,
            transform = transform,
            transitionIn = transitionIn,
            transitionOut = transitionOut,
            transitionTriggers = transitionTriggers,
            variables = variables,
            variableTriggers = triggers,
            visibility = visibility,
            visibilityActions = visibilityActions,
            width = width
        )
    )
}

public fun textImage(
    url: String,
    start: Int = 0,
    preloadRequired: Boolean = false,
    height: Long = 20,
    alignmentVertical: DivTextAlignmentVertical = DivTextAlignmentVertical.CENTER,
    description: String? = null,
): DivText.Image = DivText.Image(
    accessibility = description?.let { DivText.Image.Accessibility(description = constant(it)) },
    alignmentVertical = constant(alignmentVertical),
    height = DivFixedSize(value = constant(height)),
    preloadRequired = constant(preloadRequired),
    start = constant(start.toLong()),
    url = constant(Url.createUnchecked(url))
)

public fun textRange(
    start: Long = 0,
    end: Long? = null,
    actions: List<DivAction>? = null,
    alignmentVertical: Expression<DivTextAlignmentVertical>? = null,
    background: DivTextRangeBackground? = null,
    baselineOffset: Expression<Double> = constant(0.0),
    border: DivTextRangeBorder? = null,
    mask: DivTextRangeMask? = null,
    textColor: Color? = null,
    fontSize: Long? = null,
    fontSizeUnit: DivSizeUnit = DivSizeUnit.SP,
    lineHeight: Expression<Long>? = null,
    topOffset: Expression<Long>? = null,
): DivText.Range = DivText.Range(
    actions = actions,
    alignmentVertical = alignmentVertical,
    background = background,
    baselineOffset = baselineOffset,
    border = border,
    end = end?.let { constant(it) },
    fontSize = fontSize?.let { constant(it) },
    fontSizeUnit = constant(fontSizeUnit),
    lineHeight = lineHeight,
    mask = mask,
    start = constant(start),
    textColor = textColor?.let(::constant),
    topOffset = topOffset,
)
