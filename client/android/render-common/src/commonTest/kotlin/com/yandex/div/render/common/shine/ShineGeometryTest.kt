package com.yandex.div.render.common.shine

import kotlin.test.Test
import kotlin.test.assertEquals

class ShineGeometryTest {

    @Test
    fun `shine starts outside the image`() {
        offsetCases.forEach { case ->
            assertOffset(case, progress = 0f, case.startX, case.startY)
        }
    }

    @Test
    fun `shine passes the center in the middle of the cycle`() {
        offsetCases.forEach { case ->
            assertOffset(case, progress = 0.5f, 0f, 0f)
        }
    }

    @Test
    fun `shine ends on the opposite side`() {
        offsetCases.forEach { case ->
            assertOffset(case, progress = 1f, -case.startX, -case.startY)
        }
    }

    @Test
    fun `horizontal gradient spans the width`() {
        assertEndpoints(gradientAngle = 0.0, 0f, 0f, WIDTH, 0f)
    }

    @Test
    fun `vertical gradient spans the height`() {
        assertEndpoints(gradientAngle = 90.0, 0f, 0f, 0f, HEIGHT)
    }

    @Test
    fun `diagonal gradient is rotated around the center`() {
        assertEndpoints(gradientAngle = 45.0, -3.033f, 42.678f, 32.322f, 78.033f)
    }

    private fun assertOffset(case: OffsetCase, progress: Float, x: Float, y: Float) {
        ShineGeometry(case.gradientAngle).offset(WIDTH, HEIGHT, progress) { actualX, actualY ->
            assertEquals(x, actualX, TOLERANCE, "x for ${case.gradientAngle} at $progress")
            assertEquals(y, actualY, TOLERANCE, "y for ${case.gradientAngle} at $progress")
        }
    }

    private fun assertEndpoints(
        gradientAngle: Double,
        startX: Float,
        startY: Float,
        endX: Float,
        endY: Float,
    ) {
        ShineGeometry(gradientAngle).gradientEndpoints(WIDTH, HEIGHT) { x0, y0, x1, y1 ->
            assertEquals(startX, x0, TOLERANCE)
            assertEquals(startY, y0, TOLERANCE)
            assertEquals(endX, x1, TOLERANCE)
            assertEquals(endY, y1, TOLERANCE)
        }
    }

    private class OffsetCase(val gradientAngle: Double, val startX: Float, val startY: Float)

    private companion object {
        const val WIDTH = 100f
        const val HEIGHT = 50f
        const val TOLERANCE = 0.01f
        const val DIAGONAL = 106.066f

        val offsetCases = listOf(
            OffsetCase(gradientAngle = 0.0, startX = -WIDTH, startY = 0f),
            OffsetCase(gradientAngle = 45.0, startX = -DIAGONAL, startY = -DIAGONAL),
            OffsetCase(gradientAngle = 90.0, startX = 0f, startY = -HEIGHT),
            OffsetCase(gradientAngle = 135.0, startX = DIAGONAL, startY = -DIAGONAL),
            OffsetCase(gradientAngle = 180.0, startX = WIDTH, startY = 0f),
            OffsetCase(gradientAngle = 270.0, startX = 0f, startY = HEIGHT),
            OffsetCase(gradientAngle = -90.0, startX = 0f, startY = HEIGHT),
        )
    }
}
