package com.yandex.div.test.model

import com.yandex.div.core.type.Color
import com.yandex.div.model.Div
import com.yandex.div.model.DivAccessibility
import com.yandex.div.model.DivAction
import com.yandex.div.model.DivAlignmentHorizontal
import com.yandex.div.model.DivAlignmentVertical
import com.yandex.div.model.DivAnimator
import com.yandex.div.model.DivAppearanceTransition
import com.yandex.div.model.DivAspect
import com.yandex.div.model.DivBackground
import com.yandex.div.model.DivBorder
import com.yandex.div.model.DivChangeTransition
import com.yandex.div.model.DivCollectionItemBuilder
import com.yandex.div.model.DivContainer
import com.yandex.div.model.DivDrawable
import com.yandex.div.model.DivEdgeInsets
import com.yandex.div.model.DivExtension
import com.yandex.div.model.DivFixedSize
import com.yandex.div.model.DivFocus
import com.yandex.div.model.DivFunction
import com.yandex.div.model.DivLayoutProvider
import com.yandex.div.model.DivMatchParentSize
import com.yandex.div.model.DivRoundedRectangleShape
import com.yandex.div.model.DivShape
import com.yandex.div.model.DivShapeDrawable
import com.yandex.div.model.DivSize
import com.yandex.div.model.DivVariable
import com.yandex.div.model.DivVisibility
import com.yandex.div.model.DivWrapContentSize
import com.yandex.div.model.expression.Expression
import com.yandex.div.model.expression.Expression.Companion.constant

public fun container(
    id: String? = null,
    vararg items: Div
): Div.Container = container(
    id = id,
    items = items.toList()
)

public fun container(
    accessibility: DivAccessibility? = null,
    action: DivAction? = null,
    alignmentHorizontal: DivAlignmentHorizontal? = null,
    alignmentVertical: DivAlignmentVertical? = null,
    animators: List<DivAnimator>? = null,
    aspect: DivAspect? = null,
    backgrounds: List<DivBackground>? = null,
    border: DivBorder? = null,
    clipToBounds: Expression<Boolean> = constant(true),
    extensions: List<DivExtension>? = null,
    focus: DivFocus? = null,
    functions: List<DivFunction>? = null,
    height: DivSize = DivSize.WrapContent(DivWrapContentSize()),
    id: String? = null,
    itemBuilder: DivCollectionItemBuilder? = null,
    itemSpacing: Long = 0,
    items: List<Div>? = emptyList(),
    layoutMode: DivContainer.LayoutMode = DivContainer.LayoutMode.NO_WRAP,
    layoutProvider: DivLayoutProvider? = null,
    longTapActions: List<DivAction>? = null,
    margins: DivEdgeInsets? = null,
    orientation: DivContainer.Orientation = DivContainer.Orientation.VERTICAL,
    paddings: DivEdgeInsets? = null,
    selectedActions: List<DivAction>? = null,
    separator: DivContainer.Separator? = null,
    transitionOut: DivAppearanceTransition? = null,
    variables: List<DivVariable>? = null,
    visibility: Expression<DivVisibility> = constant(DivVisibility.VISIBLE),
    width: DivSize = DivSize.MatchParent(DivMatchParentSize()),
    transitionChange: DivChangeTransition? = null,
): Div.Container {
    return Div.Container(
        value = DivContainer(
            accessibility = accessibility,
            action = action,
            alignmentHorizontal = alignmentHorizontal?.let(::constant),
            alignmentVertical = alignmentVertical?.let(::constant),
            animators = animators,
            aspect = aspect,
            background = backgrounds,
            border = border,
            clipToBounds = clipToBounds,
            extensions = extensions,
            focus = focus,
            functions = functions,
            height = height,
            id = id,
            itemBuilder = itemBuilder,
            itemSpacing = constant(itemSpacing),
            items = items,
            layoutMode = constant(layoutMode),
            layoutProvider = layoutProvider,
            longtapActions = longTapActions,
            margins = margins,
            orientation = constant(orientation),
            paddings = paddings,
            selectedActions = selectedActions,
            separator = separator,
            transitionChange = transitionChange,
            transitionOut = transitionOut,
            variables = variables,
            visibility = visibility,
            width = width
        )
    )
}

public fun containerSeparator(
    width: Expression<Long>,
    height: Int = 0,
    showBetween: Boolean = true,
    showAtEnd: Boolean = false,
): DivContainer.Separator = DivContainer.Separator(
    showBetween = constant(showBetween),
    showAtEnd = constant(showAtEnd),
    style = DivDrawable.Shape(
        DivShapeDrawable(
            shape = DivShape.RoundedRectangle(
                DivRoundedRectangleShape(
                    backgroundColor = constant(Color.rgb(0, 0, 0)),
                    itemWidth = DivFixedSize(value = width),
                    itemHeight = DivFixedSize(value = constant(height.toLong())),
                )
            )
        )
    )
)
