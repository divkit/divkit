package com.yandex.div.test.model

import com.yandex.div.model.Div
import com.yandex.div.model.DivFixedSize
import com.yandex.div.model.DivIndicator
import com.yandex.div.model.DivRoundedRectangleShape
import com.yandex.div.model.DivSize

public fun indicator(
    activeShape: DivRoundedRectangleShape? = null,
    id: String? = null,
    pagerId: String? = null,
    spaceBetweenCenters: DivFixedSize = DivFixedSize(value = constant(15)),
    width: DivSize = matchParent(),
): Div.Indicator = Div.Indicator(DivIndicator(
    activeShape = activeShape,
    id = id,
    pagerId = pagerId,
    spaceBetweenCenters = spaceBetweenCenters,
    width = width,
))
