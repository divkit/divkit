package com.yandex.div.compose.scroll

import com.yandex.div.compose.actions.ActionTarget
import com.yandex.div.model.Div
import com.yandex.div.model.DivActionScrollBy
import com.yandex.div.model.DivBase
import com.yandex.div.runtime.expression.ExpressionResolver

internal class ScrollTarget(
    val items: List<Div>,
    val scrollTo: (index: Int, animated: Boolean, toEnd: Boolean, duration: Int?) -> Unit,
    val scrollToOffset: (offset: Int, animated: Boolean, duration: Int?) -> Unit,
    val scrollBy: (
        step: Int,
        offset: Int,
        overflow: DivActionScrollBy.Overflow,
        animated: Boolean,
        duration: Int?,
    ) -> Unit,
    override val model: DivBase,
    override val resolver: ExpressionResolver,
    override val namespace: String?,
) : ActionTarget
