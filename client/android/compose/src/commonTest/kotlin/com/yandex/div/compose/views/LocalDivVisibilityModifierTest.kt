package com.yandex.div.compose.views

import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.v2.runComposeUiTest
import com.yandex.div.compose.ComposeTestBase
import com.yandex.div.model.DivVisibility
import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

@OptIn(ExperimentalTestApi::class)
class LocalDivVisibilityModifierTest : ComposeTestBase() {
    private val boundary = DivVisibilityState()
    private var observedVisibility: Boolean? = null

    @Test
    fun `attached boundary is initially visible`() = runComposeUiTest {
        setContent { Boundary() }

        runOnIdle { assertTrue(requireNotNull(observedVisibility)) }
    }

    @Test
    fun `own invisible modifier hides boundary`() = runComposeUiTest {
        setContent { Boundary(Modifier.divVisibility(DivVisibility.INVISIBLE)) }

        runOnIdle { assertFalse(requireNotNull(observedVisibility)) }
    }

    @Test
    fun `wrappers preserve hidden ancestor`() = runComposeUiTest {
        setContent {
            Box(Modifier.divVisibility(DivVisibility.INVISIBLE)) {
                Box { Box { Boundary() } }
            }
        }

        runOnIdle { assertFalse(requireNotNull(observedVisibility)) }
    }

    @Test
    fun `adding hidden ancestry invalidates boundary`() = runComposeUiTest {
        val visibility = mutableStateOf(DivVisibility.VISIBLE)
        setContent {
            Box(Modifier.divVisibility(visibility.value)) { Boundary() }
        }

        runOnIdle { visibility.value = DivVisibility.INVISIBLE }

        runOnIdle { assertFalse(requireNotNull(observedVisibility)) }
    }

    @Test
    fun `removing hidden ancestry invalidates boundary`() = runComposeUiTest {
        val visibility = mutableStateOf(DivVisibility.INVISIBLE)
        setContent {
            Box(Modifier.divVisibility(visibility.value)) { Boundary() }
        }

        runOnIdle { visibility.value = DivVisibility.VISIBLE }

        runOnIdle { assertTrue(requireNotNull(observedVisibility)) }
    }

    @Test
    fun `detached boundary has unknown visibility`() = runComposeUiTest {
        val attached = mutableStateOf(true)
        setContent { if (attached.value) Boundary() }

        runOnIdle { attached.value = false }

        runOnIdle { assertNull(boundary.currentVisibility()) }
    }

    @Test
    fun `reattached boundary queries its new ancestry`() = runComposeUiTest {
        val attached = mutableStateOf(true)
        setContent {
            Box(Modifier.divVisibility(DivVisibility.INVISIBLE)) {
                if (attached.value) Boundary()
            }
        }
        runOnIdle { attached.value = false }

        runOnIdle { attached.value = true }

        runOnIdle { assertFalse(requireNotNull(observedVisibility)) }
    }

    @Test
    fun `independent boundaries keep separate visibility`() = runComposeUiTest {
        val otherBoundary = DivVisibilityState()
        setContent {
            Box {
                Boundary(Modifier.divVisibility(DivVisibility.INVISIBLE))
                Box(Modifier.observeDivVisibility(otherBoundary))
            }
        }

        runOnIdle {
            assertFalse(requireNotNull(boundary.currentVisibility()))
            assertTrue(requireNotNull(otherBoundary.currentVisibility()))
        }
    }

    @Composable
    private fun Boundary(modifier: Modifier = Modifier) {
        boundary.invalidation
        SideEffect { observedVisibility = boundary.currentVisibility() }
        Box(modifier.observeDivVisibility(boundary))
    }
}
