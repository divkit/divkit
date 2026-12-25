package com.yandex.div.compose.extensions.pinchtozoom

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class PinchToZoomStateTest {

    private val initialState = PinchToZoomState(
        bounds = Rect(0f, 0f, 120f, 100f),
        pivot = Offset(40f, 30f),
        dimColor = Color.Black,
        animationsEnabled = true,
    )
    private val gesture = PinchToZoomGesture().apply { state = initialState }

    @Test
    fun `pinching out cannot enlarge the image beyond four times its size`() {
        val zoom = initialState.updated(zoom = 10f, pan = Offset(5f, -2f))

        assertEquals(4f, zoom.scale)
    }

    @Test
    fun `pinching in clamps to the original size without losing accumulated pan`() {
        val enlarged = initialState.updated(zoom = 10f, pan = Offset(5f, -2f))

        val zoom = enlarged.updated(zoom = 0.1f, pan = Offset(8f, 4f))

        assertEquals(1f, zoom.scale)
        assertEquals(Offset(13f, 2f), zoom.translation)
    }

    @Test
    fun `a returning image ignores subsequent scale and pan updates`() {
        val returning = assertNotNull(initialState.finishing())

        val updated = returning.updated(zoom = 2f, pan = Offset(20f, -5f))

        assertEquals(returning, updated)
    }

    @Test
    fun `popup placement hides only its own source image`() {
        val other = PinchToZoomGesture().apply { state = initialState }
        assertTrue(gesture.sourceVisible)

        gesture.onPopupReady()

        assertFalse(gesture.sourceVisible)
        assertTrue(other.sourceVisible)
    }

    @Test
    fun `the source stays hidden while the popup returns to its original bounds`() {
        gesture.onPopupReady()
        gesture.update(scale = 3f, pan = Offset(40f, -20f))

        gesture.finish()

        assertTrue(assertNotNull(gesture.state).isFinishing)
        assertFalse(gesture.sourceVisible)
    }

    @Test
    fun `the return animation restores half the distance and scale at its midpoint`() {
        val halfway = returningZoom().returning(0.5f)

        assertEquals(2f, halfway.scale)
        assertEquals(Offset(20f, -10f), halfway.translation)
    }

    @Test
    fun `the return animation ends at the original scale and position`() {
        val end = returningZoom().returning(1f)

        assertEquals(1f, end.scale)
        assertEquals(0f, end.translation.getDistance())
    }

    @Test
    fun `removing the popup during a gesture restores the source`() {
        gesture.onPopupReady()
        assertFalse(gesture.sourceVisible)

        gesture.onPopupDisposed()

        assertTrue(gesture.sourceVisible)
    }

    @Test
    fun `finishing after popup replacement restores the source`() {
        gesture.state = initialState.copy(animationsEnabled = false)
        gesture.onPopupReady()
        gesture.onPopupDisposed()
        gesture.onPopupReady()
        assertFalse(gesture.sourceVisible)

        gesture.finish()

        assertTrue(gesture.sourceVisible)
        assertNull(gesture.state)
    }

    @Test
    fun `finishing without animations releases the popup and restores the source`() {
        val immediate = PinchToZoomGesture().apply {
            state = initialState.copy(animationsEnabled = false)
        }
        immediate.onPopupReady()
        immediate.update(scale = 2f, pan = Offset(10f, 10f))
        assertFalse(immediate.sourceVisible)

        immediate.finish()

        assertNull(immediate.state)
        assertTrue(immediate.sourceVisible)
    }

    private fun returningZoom(): PinchToZoomState {
        val enlarged = initialState.updated(zoom = 3f, pan = Offset(40f, -20f))
        return assertNotNull(enlarged.finishing())
    }
}
