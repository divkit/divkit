package com.yandex.div.compose.views.transition

import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.v2.runComposeUiTest
import com.yandex.div.compose.ComposeTestBase
import com.yandex.div.model.DivVisibility
import com.yandex.div.test.model.text
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertSame

@OptIn(ExperimentalTestApi::class)
class StateChangeTransitionContentTest : ComposeTestBase() {
    private val data = text(text = "Content", id = "content")
    private var token: Any? = null
    private var disposals = 0
    private var transitionModifier: StateChangeTransitionModifier? = null

    @Test
    fun `null scope supplies neutral transition and preserves context`() = runComposeUiTest {
        val context = StateChangeTransitionContext(contentVisible = false)
        var providedContext: StateChangeTransitionContext? = null
        setContent {
            CompositionLocalProvider(LocalStateChangeTransitionContext provides context) {
                WithStateChangeTransition(data, DivVisibility.INVISIBLE) {
                    val currentContext = LocalStateChangeTransitionContext.current
                    SideEffect {
                        transitionModifier = it
                        providedContext = currentContext
                    }
                    Box(it.modifier)
                }
            }
        }

        assertEquals(StateChangeTransitionModifier(), transitionModifier)
        assertSame(context, providedContext)
    }

    @Test
    fun `becoming invisible preserves content lifetime`() = runComposeUiTest {
        val visibility = mutableStateOf(DivVisibility.VISIBLE)
        setContent { Content(visibility.value) }
        val initialToken = token

        runOnIdle { visibility.value = DivVisibility.INVISIBLE }

        runOnIdle {
            assertSame(initialToken, token)
            assertEquals(0, disposals)
        }
    }

    @Test
    fun `becoming visible preserves content lifetime`() = runComposeUiTest {
        val visibility = mutableStateOf(DivVisibility.INVISIBLE)
        setContent { Content(visibility.value) }
        val initialToken = token

        runOnIdle { visibility.value = DivVisibility.VISIBLE }

        runOnIdle {
            assertSame(initialToken, token)
            assertEquals(0, disposals)
        }
    }

    @Test
    fun `nested null scopes share neutral transition`() = runComposeUiTest {
        var outer: StateChangeTransitionModifier? = null
        setContent {
            WithStateChangeTransition(data, DivVisibility.INVISIBLE) {
                SideEffect { outer = it }
                Box { Content(DivVisibility.VISIBLE) }
            }
        }

        assertSame(outer, transitionModifier)
    }

    @Composable
    private fun Content(visibility: DivVisibility) {
        WithStateChangeTransition(data, visibility) {
            val remembered = remember { Any() }
            SideEffect {
                token = remembered
                transitionModifier = it
            }
            DisposableEffect(Unit) {
                onDispose { disposals++ }
            }
            Box(it.modifier)
        }
    }
}
