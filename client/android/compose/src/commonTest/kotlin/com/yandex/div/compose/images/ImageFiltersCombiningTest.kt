package com.yandex.div.compose.images

import androidx.compose.ui.unit.dp
import com.yandex.div.core.annotations.InternalApi
import com.yandex.div.model.DivBlur
import com.yandex.div.model.DivFilter
import com.yandex.div.model.DivFilterRtlMirror
import com.yandex.div.model.expression.Expression
import kotlin.test.Test
import kotlin.test.assertEquals

@OptIn(InternalApi::class)
class ImageFiltersCombiningTest {

    @Test
    fun `repeated filters are combined`() {
        val filters = listOf(blur(3), rtlMirror(), blur(4), rtlMirror())

        assertEquals(
            ImageFilters(blurRadius = 5.dp, mirror = false),
            filters.toImageFilters(isRtl = true) { blur -> (blur.radius.rawValue as Long).toInt() },
        )
    }

    private fun blur(radius: Long): DivFilter {
        return DivFilter.Blur(DivBlur(radius = Expression.constant(radius)))
    }

    private fun rtlMirror(): DivFilter = DivFilter.RtlMirror(DivFilterRtlMirror())
}
