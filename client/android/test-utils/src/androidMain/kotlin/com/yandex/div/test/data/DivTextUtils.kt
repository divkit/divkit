package com.yandex.div.test.data

import androidx.core.net.toUri
import com.yandex.div.core.type.Color
import com.yandex.div.json.expressions.Expression
import com.yandex.div2.Div
import com.yandex.div2.DivAccessibility
import com.yandex.div2.DivAction
import com.yandex.div2.DivAlignmentHorizontal
import com.yandex.div2.DivAlignmentVertical
import com.yandex.div2.DivAnimator
import com.yandex.div2.DivAppearanceTransition
import com.yandex.div2.DivBackground
import com.yandex.div2.DivDisappearAction
import com.yandex.div2.DivEdgeInsets
import com.yandex.div2.DivExtension
import com.yandex.div2.DivFixedSize
import com.yandex.div2.DivFocus
import com.yandex.div2.DivFunction
import com.yandex.div2.DivLayoutProvider
import com.yandex.div2.DivSize
import com.yandex.div2.DivSizeUnit
import com.yandex.div2.DivText
import com.yandex.div2.DivTextAlignmentVertical
import com.yandex.div2.DivTextGradient
import com.yandex.div2.DivTextRangeBackground
import com.yandex.div2.DivTextRangeBorder
import com.yandex.div2.DivTextRangeMask
import com.yandex.div2.DivTooltip
import com.yandex.div2.DivTransform
import com.yandex.div2.DivTransitionTrigger
import com.yandex.div2.DivTrigger
import com.yandex.div2.DivVariable
import com.yandex.div2.DivVisibility
import com.yandex.div2.DivVisibilityAction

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
): Div {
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
    focusedTextColor: Expression<Int>? = null,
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
    textColorExpression: Expression<Int>? = null,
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
): Div {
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
            textColor = textColorExpression ?: constant(textColor?.toArgb() ?: 0xFF000000.toInt()),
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
    url = constant(url.toUri())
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
    textColor: Int? = null,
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
