package com.yandex.div.compose

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.v2.runComposeUiTest
import com.yandex.div.test.model.data
import com.yandex.div.test.model.text
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNotSame
import kotlin.test.assertNull
import kotlin.test.assertSame
import kotlin.test.assertTrue

@OptIn(ExperimentalTestApi::class)
class DivViewCoroutineScopeTest : ComposeTestBase() {
    private val card = data(text(text = "Card"))
    private val isVisible = mutableStateOf(true)

    private val divContext = createDivContext(
        divConfiguration {
            reporter = TestReporter()
        },
    )

    private val coroutineScopeProvider = divContext
        .getViewContext(card)
        .component
        .coroutineScopeProvider

    @Test
    fun `scope is unavailable before entering composition`() {
        assertNull(coroutineScopeProvider.get())
    }

    @Test
    fun `scope is available after entering composition`() = runComposeUiTest {
        setCardContent()

        assertNotNull(coroutineScopeProvider.get())
    }

    @Test
    fun `scope is unavailable after leaving composition`() = runComposeUiTest {
        setCardContent()
        hideCard()

        assertNull(coroutineScopeProvider.get())
    }

    @Test
    fun `leaving composition cancels in-flight work and unregisters scope`() = runComposeUiTest {
        setCardContent()

        val scope = assertNotNull(coroutineScopeProvider.get())
        val job = scope.launch { awaitCancellation() }

        hideCard()

        assertTrue(job.isCancelled)
        assertTrue(job.isCompleted)
        assertFalse(scope.isActive)
    }

    @Test
    fun `new scope is created after the same card returns to composition`() = runComposeUiTest {
        setCardContent()

        val previousScope = assertNotNull(coroutineScopeProvider.get())
        val previousJob = previousScope.launch { awaitCancellation() }

        hideCard()
        showCard()

        val scope = assertNotNull(coroutineScopeProvider.get())

        assertTrue(previousJob.isCancelled)
        assertNotSame(previousScope, scope)
    }

    @Test
    fun `recomposition preserves scope and in-flight work`() = runComposeUiTest {
        val recompose = mutableStateOf(false)
        setContent {
            CompositionLocalProvider(LocalDivContext provides divContext) {
                DivView(
                    data = card,
                    modifier = Modifier.testTag(if (recompose.value) "After" else "Before"),
                )
            }
        }

        val scope = assertNotNull(coroutineScopeProvider.get())
        val job = scope.launch { awaitCancellation() }

        runOnIdle { recompose.value = true }
        waitForIdle()

        assertSame(scope, coroutineScopeProvider.get())
        assertTrue(job.isActive)
    }

    private fun ComposeUiTest.setCardContent() {
        setContent {
            CompositionLocalProvider(LocalDivContext provides divContext) {
                if (isVisible.value) {
                    DivView(card)
                }
            }
        }
        waitForIdle()
    }

    private fun ComposeUiTest.hideCard() {
        runOnIdle { isVisible.value = false }
        waitForIdle()
    }

    private fun ComposeUiTest.showCard() {
        runOnIdle { isVisible.value = true }
        waitForIdle()
    }
}
