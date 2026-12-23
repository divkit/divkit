package com.yandex.div.compose.views.background

import androidx.compose.ui.unit.IntRect
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals

class NinePatchGeometryTest {

    @Test
    fun `asymmetric insets determine the stretch bounds`() {
        val insets = NinePatchInsets(left = 12, top = 3, right = 4, bottom = 8)

        assertEquals(IntRect(12, 3, 36, 12), insets.stretchBounds(width = 40, height = 20))
    }

    @Test
    fun `the whole image stretches when the center has zero width`() {
        val insets = NinePatchInsets(left = 12, top = 3, right = 28, bottom = 8)

        assertEquals(IntRect(0, 0, 40, 20), insets.stretchBounds(width = 40, height = 20))
    }

    @Test
    fun `the whole image stretches when the vertical insets overlap`() {
        val insets = NinePatchInsets(left = 12, top = 3, right = 4, bottom = 18)

        assertEquals(IntRect(0, 0, 40, 20), insets.stretchBounds(width = 40, height = 20))
    }

    @Test
    fun `the whole image stretches when an inset is negative`() {
        val insets = NinePatchInsets(left = -1, top = 3, right = 4, bottom = 8)

        assertEquals(IntRect(0, 0, 40, 20), insets.stretchBounds(width = 40, height = 20))
    }

    @Test
    fun `fixed edges take their density scaled size when they fit`() {
        val destination = FloatArray(4)

        intArrayOf(0, 12, 36, 40).updateNinePatchDestination(destination, target = 50, scale = 1.5f)

        assertContentEquals(floatArrayOf(0f, 18f, 44f, 50f), destination)
    }

    @Test
    fun `edges that fit before scaling shrink when their scaled widths exceed the target`() {
        val destination = FloatArray(4)

        intArrayOf(0, 12, 36, 40).updateNinePatchDestination(destination, target = 20, scale = 1.5f)

        assertContentEquals(floatArrayOf(0f, 15f, 15f, 20f), destination)
    }

    @Test
    fun `small containers shrink unequal fixed edges proportionally`() {
        val destination = FloatArray(4)

        intArrayOf(0, 12, 36, 40).updateNinePatchDestination(destination, target = 10, scale = 1.5f)

        assertContentEquals(floatArrayOf(0f, 7.5f, 7.5f, 10f), destination)
    }

    @Test
    fun `unknown image density leaves edge sizes unchanged`() {
        assertEquals(1f, ninePatchDensityScale(source = 0, target = 240))
    }

    @Test
    fun `unknown canvas density leaves edge sizes unchanged`() {
        assertEquals(1f, ninePatchDensityScale(source = 160, target = 0))
    }

    @Test
    fun `known densities scale edges by the ratio of canvas to image density`() {
        assertEquals(1.5f, ninePatchDensityScale(source = 160, target = 240))
    }
}
