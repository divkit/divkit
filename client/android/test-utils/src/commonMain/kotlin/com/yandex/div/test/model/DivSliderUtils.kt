package com.yandex.div.test.model

import com.yandex.div.core.type.Color
import com.yandex.div.model.Div
import com.yandex.div.model.DivAccessibility
import com.yandex.div.model.DivAction
import com.yandex.div.model.DivCircleShape
import com.yandex.div.model.DivDrawable
import com.yandex.div.model.DivFocus
import com.yandex.div.model.DivShape
import com.yandex.div.model.DivShapeDrawable
import com.yandex.div.model.DivSize
import com.yandex.div.model.DivSlider
import com.yandex.div.model.expression.Expression

public fun slider(
    id: String? = null,
    minValue: Expression<Long> = constant(0L),
    maxValue: Expression<Long> = constant(100L),
    thumbValueVariable: String? = null,
    hasTickMarks: Boolean = false,
    width: DivSize = fixed(constant(200L)),
    focus: DivFocus? = null,
    isEnabled: Expression<Boolean> = constant(true),
    accessibility: DivAccessibility? = null,
    secondaryValueAccessibility: DivAccessibility? = null,
    pressStartActions: List<DivAction>? = null,
    pressEndActions: List<DivAction>? = null,
    thumbTextStyle: DivSlider.TextStyle? = null,
    thumbSecondaryValueVariable: String? = null,
    thumbSecondaryTextStyle: DivSlider.TextStyle? = null,
    tickMarkStyle: DivDrawable? = null,
): Div.Slider {
    val drawable =
        DivDrawable.Shape(
            DivShapeDrawable(
                color = constant(Color.rgb(0, 0, 0)),
                shape = DivShape.Circle(DivCircleShape()),
            ),
        )
    val tickMark = tickMarkStyle ?: drawable.takeIf { hasTickMarks }
    return Div.Slider(
        DivSlider(
            accessibility = accessibility,
            id = id,
            focus = focus,
            isEnabled = isEnabled,
            maxValue = maxValue,
            minValue = minValue,
            pressEndActions = pressEndActions,
            pressStartActions = pressStartActions,
            secondaryValueAccessibility = secondaryValueAccessibility,
            thumbSecondaryTextStyle = thumbSecondaryTextStyle,
            thumbSecondaryValueVariable = thumbSecondaryValueVariable,
            thumbStyle = drawable,
            thumbTextStyle = thumbTextStyle,
            thumbValueVariable = thumbValueVariable,
            tickMarkActiveStyle = tickMark,
            tickMarkInactiveStyle = tickMark,
            trackActiveStyle = drawable,
            trackInactiveStyle = drawable,
            width = width,
        ),
    )
}
