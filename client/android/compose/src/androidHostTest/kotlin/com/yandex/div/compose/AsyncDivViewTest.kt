package com.yandex.div.compose

import android.os.Looper
import androidx.activity.ComponentActivity
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.yandex.div.compose.async.AsyncDivViewBinding
import com.yandex.div.compose.async.BindingState
import com.yandex.div.compose.async.DivRenderPreparation
import com.yandex.div.compose.internal.DivDebugConfiguration
import com.yandex.div.core.annotations.ExperimentalApi
import com.yandex.div.core.annotations.InternalApi
import com.yandex.div.core.expression.variables.DivVariableController
import com.yandex.div.data.Variable
import com.yandex.div.test.data.constant
import com.yandex.div.test.data.container
import com.yandex.div.test.data.data
import com.yandex.div.test.data.expression
import com.yandex.div.test.data.state
import com.yandex.div.test.data.text
import com.yandex.div2.DivData
import com.yandex.div2.DivVariable
import com.yandex.div2.DivVisibility
import com.yandex.div2.StrVariable
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.asCoroutineDispatcher
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.Rule
import org.junit.runner.RunWith
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicInteger
import kotlin.coroutines.ContinuationInterceptor
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNotEquals
import kotlin.test.assertNull
import kotlin.test.assertSame
import kotlin.test.assertTrue

@OptIn(ExperimentalApi::class)
@RunWith(AndroidJUnit4::class)
class AsyncDivViewTest {

    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    @Test
    fun `ready data prepares expressions before rendering`() {
        val card = data(text(text = expression("@{title}")))
        val context = contextWithVariable(Variable.StringVariable("title", "Prepared title"))
        val applied = CompletableDeferred<Unit>()

        composeRule.setContent {
            CompositionLocalProvider(LocalDivContext provides context) {
                AsyncDivView(data = card, onContentApplied = { applied.complete(Unit) })
            }
        }

        composeRule.waitUntil { applied.isCompleted }
        composeRule.onNodeWithText("Prepared title").assertIsDisplayed()
        composeRule.runOnIdle {
            val resolver = context.getViewContext(card).rootLocalComponent.expressionResolver
            assertEquals("Prepared title", resolver.findPreparedExpression("@{title}")?.value)
        }
    }

    @Test
    fun `provider data prepares expressions before rendering`() {
        val card = data(text(text = expression("@{title}")))
        val context = contextWithVariable(Variable.StringVariable("title", "Loaded title"))
        val applied = CompletableDeferred<Unit>()

        composeRule.setContent {
            CompositionLocalProvider(LocalDivContext provides context) {
                AsyncDivView(loadData = { card }, onContentApplied = { applied.complete(Unit) })
            }
        }

        composeRule.waitUntil { applied.isCompleted }
        composeRule.onNodeWithText("Loaded title").assertIsDisplayed()
        composeRule.runOnIdle {
            val resolver = context.getViewContext(card).rootLocalComponent.expressionResolver
            assertEquals("Loaded title", resolver.findPreparedExpression("@{title}")?.value)
        }
    }

    @Test
    fun `ordinary DivView renders without preparing expressions`() {
        val card = data(text(text = expression("@{title}")))
        val context = contextWithVariable(Variable.StringVariable("title", "Unprepared title"))

        composeRule.setContent {
            CompositionLocalProvider(LocalDivContext provides context) { DivView(card) }
        }

        composeRule.onNodeWithText("Unprepared title").assertIsDisplayed()
        composeRule.runOnIdle {
            val resolver = context.getViewContext(card).rootLocalComponent.expressionResolver
            assertNull(resolver.findPreparedExpression("@{title}"))
        }
    }

    @Test
    @OptIn(InternalApi::class)
    fun `ready card with an existing context is shown without a placeholder`() {
        val card = data(text(text = "Existing card"))
        val useAsync = mutableStateOf(false)
        val applied = mutableListOf<DivData>()
        val context = DivContext(
            composeRule.activity,
            divConfiguration {},
            DivDebugConfiguration(defaultDispatcher = StandardTestDispatcher()),
        )

        composeRule.setContent {
            CompositionLocalProvider(LocalDivContext provides context) {
                if (useAsync.value) {
                    AsyncDivView(
                        data = card,
                        placeholder = { BasicText("Loading card") },
                        onContentApplied = { applied += it },
                    )
                } else {
                    DivView(card)
                }
            }
        }
        composeRule.onNodeWithText("Existing card").assertIsDisplayed()

        composeRule.runOnIdle { useAsync.value = true }

        composeRule.onNodeWithText("Loading card").assertDoesNotExist()
        composeRule.onNodeWithText("Existing card").assertIsDisplayed()
        composeRule.runOnIdle { assertEquals(listOf(card), applied) }
    }

    @Test
    fun `malformed text expression does not prevent applying the card`() {
        val malformed = text(text = expression("@{(1}", failOnError = false))
        val card = data(container(items = listOf(malformed, text(text = "Visible text"))))
        val applied = CompletableDeferred<DivData>()

        composeRule.setContentWithDivContext(divConfiguration {}) {
            AsyncDivView(card, onContentApplied = { applied.complete(it) })
        }

        composeRule.waitUntil { applied.isCompleted }
        composeRule.onNodeWithText("Visible text").assertIsDisplayed()
    }

    @Test
    fun `empty card is not reported as applied`() {
        val card = DivData(logId = "empty", states = emptyList())
        val reported = CompletableDeferred<Unit>()
        val applied = mutableListOf<DivData>()
        val configuration = divConfiguration {
            reporter = object : DivReporter() {
                override fun reportError(message: String) {
                    if (message == "Empty data") reported.complete(Unit)
                }
            }
        }
        composeRule.setContentWithDivContext(configuration) {
            AsyncDivView(card, onContentApplied = { applied += it })
        }

        composeRule.waitUntil { reported.isCompleted }

        composeRule.runOnIdle { assertEquals(emptyList(), applied) }
    }

    @Test
    fun `replacing ready data binds the new card`() {
        val original = data(text(text = "Original card"), logId = "original")
        val replacement = data(text(text = "Replacement card"), logId = "replacement")
        val card = mutableStateOf(original)
        val originalApplied = CompletableDeferred<Unit>()
        val replacementApplied = CompletableDeferred<Unit>()
        composeRule.setContentWithDivContext(divConfiguration {}) {
            AsyncDivView(card.value, onContentApplied = {
                if (it === original) originalApplied.complete(Unit)
                if (it === replacement) replacementApplied.complete(Unit)
            })
        }
        composeRule.waitUntil { originalApplied.isCompleted }

        composeRule.runOnIdle { card.value = replacement }
        composeRule.waitForIdle()
        composeRule.waitUntil { replacementApplied.isCompleted }
        composeRule.onNodeWithText("Replacement card").assertIsDisplayed()
    }

    @Test
    fun `the provider runs on a worker once for the same binding`() = runTest {
        val card = data(text(text = "Loaded card"))
        val loads = AtomicInteger()
        val loaderLooper = CompletableDeferred<Looper?>()
        val applied = mutableListOf<DivData>()
        val firstApplied = CompletableDeferred<Unit>()
        val modifier = mutableStateOf<Modifier>(Modifier)
        val loadData: suspend () -> DivData = {
            loads.incrementAndGet()
            loaderLooper.complete(Looper.myLooper())
            card
        }

        composeRule.setContentWithDivContext(divConfiguration {}) {
            AsyncDivView(loadData, modifier.value, onContentApplied = {
                applied += it
                firstApplied.complete(Unit)
            })
        }

        composeRule.waitUntil { firstApplied.isCompleted }
        composeRule.runOnIdle { modifier.value = Modifier.testTag("recomposed") }
        composeRule.onNodeWithText("Loaded card").assertIsDisplayed()
        composeRule.runOnIdle {
            assertEquals(1, loads.get())
            assertEquals(listOf(card), applied)
        }
        assertNotEquals(Looper.getMainLooper(), loaderLooper.await())
    }

    @Test
    @OptIn(InternalApi::class)
    fun `the provider uses the injected background dispatcher`() = runTest {
        val card = data(text(text = "Loaded card"))
        val usedDispatcher = CompletableDeferred<ContinuationInterceptor?>()
        val applied = CompletableDeferred<Unit>()
        Executors.newSingleThreadExecutor().asCoroutineDispatcher().use { dispatcher ->
            val context = DivContext(
                baseContext = composeRule.activity,
                configuration = divConfiguration {},
                debugConfiguration = DivDebugConfiguration(defaultDispatcher = dispatcher),
            )

            composeRule.setContent {
                CompositionLocalProvider(LocalDivContext provides context) {
                    AsyncDivView(
                        loadData = {
                            usedDispatcher.complete(currentCoroutineContext()[ContinuationInterceptor])
                            card
                        },
                        onContentApplied = { applied.complete(Unit) },
                    )
                }
            }

            composeRule.waitUntil { applied.isCompleted }
            assertSame(dispatcher, usedDispatcher.await())
        }
    }

    @Test
    fun `preparing expression values for a binding leaves the context unpublished`() = runTest {
        val variable = Variable.StringVariable("title", "Prepared title")
        val card = data(text(text = expression("@{title}")))
        val context = DivContext(composeRule.activity, divConfiguration {
            variableController = DivVariableController().apply { declare(variable) }
        })

        val prepared = assertNotNull(context.component.viewContextFactory.prepare(card))
        DivRenderPreparation.prepare(context, card, prepared)

        composeRule.runOnIdle { assertNull(context.getVariableController(card.logId)) }
        composeRule.setContent {
            CompositionLocalProvider(LocalDivContext provides context) { DivView(card, Modifier, prepared) }
        }
        composeRule.onNodeWithText("Prepared title").assertIsDisplayed()
        composeRule.runOnIdle {
            val resolver = context.getViewContext(card).rootLocalComponent.expressionResolver
            assertEquals("Prepared title", resolver.findPreparedExpression("@{title}")?.value)
        }
    }

    @Test
    fun `an initializer uses host variables at binding after preparing expression values`() = runTest {
        val title = Variable.StringVariable("title", "Before preparation")
        val card = data(
            text(text = expression("@{initialTitle}")),
            variables = listOf(DivVariable.Str(StrVariable(name = "initialTitle", value = expression("@{title}")))),
        )
        val context = DivContext(composeRule.activity, divConfiguration {
            variableController = DivVariableController().apply { declare(title) }
        })
        val prepared = assertNotNull(context.component.viewContextFactory.prepare(card))
        DivRenderPreparation.prepare(context, card, prepared)

        composeRule.runOnUiThread { title.set("Before rendering") }
        composeRule.setContent {
            CompositionLocalProvider(LocalDivContext provides context) { DivView(card, Modifier, prepared) }
        }

        composeRule.onNodeWithText("Before rendering").assertIsDisplayed()
    }

    @Test
    fun `pending preparation hides the previous card without a placeholder`() {
        val original = data(text(text = "Original card"), logId = "original")
        val replacement = data(text(text = "Replacement card"), logId = "replacement")
        val provider = mutableStateOf<suspend () -> DivData>({ original })
        val prepared = CompletableDeferred<DivData>()
        val originalApplied = CompletableDeferred<Unit>()
        val replacementApplied = CompletableDeferred<Unit>()
        val applied = mutableListOf<DivData>()
        composeRule.setContentWithDivContext(divConfiguration {}) {
            AsyncDivView(provider.value, onContentApplied = {
                applied += it
                if (it === original) originalApplied.complete(Unit)
                if (it === replacement) replacementApplied.complete(Unit)
            })
        }

        composeRule.waitUntil { originalApplied.isCompleted }
        composeRule.onNodeWithText("Original card").assertIsDisplayed()
        composeRule.runOnIdle {
            provider.value = { prepared.await() }
        }
        composeRule.onNodeWithText("Original card").assertDoesNotExist()
        composeRule.onNodeWithText("Replacement card").assertDoesNotExist()
        prepared.complete(replacement)
        composeRule.waitUntil { replacementApplied.isCompleted }

        composeRule.onNodeWithText("Replacement card").assertIsDisplayed()
        composeRule.runOnIdle { assertEquals(listOf(original, replacement), applied) }
    }

    @Test
    fun `replacing a provider cancels its pending loader`() {
        val started = CompletableDeferred<Unit>()
        val cancelled = CompletableDeferred<Unit>()
        val provider = mutableStateOf<suspend () -> DivData>({
            started.complete(Unit)
            try {
                awaitCancellation()
            } finally {
                cancelled.complete(Unit)
            }
        })
        val applied = mutableListOf<DivData>()
        val replacement = data(text(text = "Current card"))
        val replacementApplied = CompletableDeferred<Unit>()
        composeRule.setContentWithDivContext(divConfiguration {}) {
            AsyncDivView(provider.value, onContentApplied = {
                applied += it
                replacementApplied.complete(Unit)
            })
        }

        composeRule.waitUntil { started.isCompleted }
        composeRule.runOnIdle { provider.value = { replacement } }
        composeRule.waitForIdle()
        composeRule.waitUntil { cancelled.isCompleted && replacementApplied.isCompleted }
        composeRule.onNodeWithText("Current card").assertIsDisplayed()
        composeRule.runOnIdle { assertEquals(listOf(replacement), applied) }
    }

    @Test
    fun `removing the card clears the loading placeholder and cancels its loader`() {
        val started = CompletableDeferred<Unit>()
        val cancelled = CompletableDeferred<Unit>()
        val provider = mutableStateOf<(suspend () -> DivData)?>({
            started.complete(Unit)
            try {
                awaitCancellation()
            } finally {
                cancelled.complete(Unit)
            }
        })
        composeRule.setContentWithDivContext(divConfiguration {}) {
            provider.value?.let { AsyncDivView(it, placeholder = { BasicText("Loading card") }) }
        }

        composeRule.onNodeWithText("Loading card").assertIsDisplayed()
        composeRule.waitUntil { started.isCompleted }
        composeRule.runOnIdle { provider.value = null }
        composeRule.onNodeWithText("Loading card").assertDoesNotExist()
        composeRule.waitUntil { cancelled.isCompleted }
    }

    @Test
    fun `returning to a previous provider signals application again`() {
        val card = data(text(text = "Card"))
        val ready: suspend () -> DivData = { card }
        val provider = mutableStateOf(ready)
        val applied = mutableListOf<DivData>()
        val firstApplied = CompletableDeferred<Unit>()
        val reapplied = CompletableDeferred<Unit>()
        composeRule.setContentWithDivContext(divConfiguration {}) {
            AsyncDivView(
                provider.value,
                placeholder = { BasicText("Loading card") },
                onContentApplied = {
                    applied += it
                    if (!firstApplied.complete(Unit)) reapplied.complete(Unit)
                },
            )
        }

        composeRule.waitUntil { firstApplied.isCompleted }
        composeRule.runOnIdle { provider.value = { awaitCancellation() } }
        composeRule.onNodeWithText("Loading card").assertIsDisplayed()
        composeRule.onNodeWithText("Card").assertDoesNotExist()
        composeRule.runOnIdle { provider.value = ready }
        composeRule.waitForIdle()

        composeRule.waitUntil { reapplied.isCompleted }
        composeRule.onNodeWithText("Card").assertIsDisplayed()
        composeRule.runOnIdle { assertEquals(listOf(card, card), applied) }
    }

    @Test
    fun `unbinding a host cancels its pending request without disposing composition`() {
        val started = CompletableDeferred<Unit>()
        val cancelled = CompletableDeferred<Unit>()
        val provider: suspend () -> DivData = {
            started.complete(Unit)
            try {
                awaitCancellation()
            } finally {
                cancelled.complete(Unit)
            }
        }
        val host = composeRule.runOnUiThread {
            val activity = composeRule.activity
            DivViewHost(DivContext(activity, divConfiguration {})).also {
                it.setContent {
                    AsyncDivView(provider, placeholder = { BasicText("Loading card") })
                }
                activity.setContentView(it.composeView)
            }
        }
        composeRule.onNodeWithText("Loading card").assertIsDisplayed()
        composeRule.waitUntil { started.isCompleted }

        composeRule.runOnIdle { host.unbind() }
        composeRule.waitUntil { cancelled.isCompleted }
        composeRule.onNodeWithText("Loading card").assertIsDisplayed()
    }

    @Test
    fun `preparing a gone subtree does not evaluate its default state expression`() {
        val hidden = container(
            visibility = constant(DivVisibility.GONE),
            items = listOf(
                state(
                    defaultStateId = expression("@{missing}", failOnError = false),
                    states = listOf(state(div = text(text = expression("@{'Hidden'}")), stateId = "default")),
                ),
            ),
        )
        val card = data(container(items = listOf(text(text = "Visible"), hidden)))
        val errors = mutableListOf<Exception>()
        val applied = CompletableDeferred<Unit>()
        val configuration = divConfiguration {
            reporter = object : DivReporter() {
                override fun reportError(e: Exception) {
                    errors += e
                }
            }
        }

        composeRule.setContentWithDivContext(configuration) {
            AsyncDivView(card, onContentApplied = { applied.complete(Unit) })
        }

        composeRule.waitUntil { applied.isCompleted }
        composeRule.runOnIdle { assertEquals(emptyList(), errors) }
    }

    @Test
    @OptIn(InternalApi::class)
    fun `unbinding before attach does not start the provider`() {
        val dispatcher = StandardTestDispatcher()
        val card = data(text(text = "Card"))
        var loads = 0
        val provider: suspend () -> DivData = {
            loads++
            card
        }

        composeRule.runOnUiThread {
            val activity = composeRule.activity
            val context = DivContext(activity, divConfiguration {}, DivDebugConfiguration(defaultDispatcher = dispatcher))
            val host = DivViewHost(context)
            host.setContent { AsyncDivView(provider, placeholder = { BasicText("Loading card") }) }
            host.unbind()
            activity.setContentView(host.composeView)
        }

        composeRule.onNodeWithText("Loading card").assertIsDisplayed()
        dispatcher.scheduler.runCurrent()
        assertEquals(0, loads)
    }

    @Test
    fun `rebinding a host after unbind starts the same provider again`() {
        val card = data(text(text = "Rebound card"))
        val firstLoadStarted = CompletableDeferred<Unit>()
        val applied = CompletableDeferred<Unit>()
        val provider: suspend () -> DivData = {
            if (firstLoadStarted.complete(Unit)) awaitCancellation()
            card
        }
        val content: @Composable () -> Unit = {
            AsyncDivView(provider, onContentApplied = { applied.complete(Unit) })
        }

        val host = composeRule.runOnUiThread {
            val activity = composeRule.activity
            DivViewHost(DivContext(activity, divConfiguration {})).also {
                it.setContent(content)
                activity.setContentView(it.composeView)
            }
        }
        composeRule.waitUntil { firstLoadStarted.isCompleted }
        composeRule.runOnIdle {
            host.unbind()
            host.setContent(content)
        }

        composeRule.waitUntil { applied.isCompleted }
        composeRule.onNodeWithText("Rebound card").assertIsDisplayed()
    }

    @Test
    fun `clearing context discards a pending binding for the same data`() {
        val card = data(text(text = "Cleared card"))
        val applied = mutableListOf<DivData>()
        val context = DivContext(composeRule.activity, divConfiguration {})
        val prepared = BindingState.Prepared(card, context.component.viewContextFactory.prepareOnDemand(card))
        val preparationStarted = CompletableDeferred<Unit>()
        val result = CompletableDeferred<BindingState.Prepared>()
        val preparationFinished = CompletableDeferred<Unit>()

        composeRule.setContent {
            CompositionLocalProvider(LocalDivContext provides context) {
                AsyncDivViewBinding(card, Modifier, placeholder = null, onContentApplied = { applied += it }) {
                    preparationStarted.complete(Unit)
                    result.await().also { preparationFinished.complete(Unit) }
                }
            }
        }
        composeRule.waitUntil { preparationStarted.isCompleted }

        composeRule.runOnIdle {
            context.clearViewContext(card)
            result.complete(prepared)
        }
        composeRule.waitUntil { preparationFinished.isCompleted }
        composeRule.runOnIdle { assertEquals(emptyList(), applied) }
    }

    @Test
    fun `preparing a card does not register a view context`() = runTest {
        val card = data(text(text = "Prepared"), logId = "prepare-only")
        val context = DivContext(composeRule.activity, divConfiguration {})

        context.component.viewContextFactory.prepare(card)

        composeRule.runOnIdle { assertNull(context.getVariableController("prepare-only")) }
    }

    @Test
    fun `prepared expression uses the host variable at the time of binding`() = runTest {
        val variable = Variable.StringVariable("title", "Before preparation")
        val context = contextWithVariable(variable)
        val card = data(text(text = expression("@{title}")))
        val factory = context.component.viewContextFactory
        val prepared = assertNotNull(factory.prepare(card))
        DivRenderPreparation.prepare(context, card, prepared)
        composeRule.runOnUiThread {
            val resolver = assertNotNull(prepared.getOrCreate(factory, card)).rootLocalComponent.expressionResolver
            assertEquals("Before preparation", resolver.findPreparedExpression("@{title}")?.value)
            variable.set("Before rendering")
        }

        composeRule.setContent {
            CompositionLocalProvider(LocalDivContext provides context) { DivView(card, Modifier, prepared) }
        }

        composeRule.onNodeWithText("Before rendering").assertIsDisplayed()
    }

    @Test
    fun `prepared expression still reacts to variable changes`() = runTest {
        val variable = Variable.StringVariable("title", "Initial title")
        val context = contextWithVariable(variable)
        val card = data(text(text = expression("@{title}")))
        val applied = CompletableDeferred<Unit>()
        composeRule.setContent {
            CompositionLocalProvider(LocalDivContext provides context) {
                AsyncDivView(card, onContentApplied = { applied.complete(Unit) })
            }
        }
        composeRule.waitUntil { applied.isCompleted }
        composeRule.onNodeWithText("Initial title").assertIsDisplayed()

        composeRule.runOnIdle { variable.set("Updated title") }

        composeRule.onNodeWithText("Updated title").assertIsDisplayed()
    }

    @Test
    fun `a card prepared in a different context uses the active host variables`() = runTest {
        val preparer = contextWithVariable(Variable.StringVariable("title", "Preparation context"))
        val context = contextWithVariable(Variable.StringVariable("title", "Rendering context"))
        val card = data(text(text = expression("@{title}")))
        val prepared = preparer.component.viewContextFactory.prepare(card)

        composeRule.setContent {
            CompositionLocalProvider(LocalDivContext provides context) { DivView(card, Modifier, prepared) }
        }

        composeRule.onNodeWithText("Rendering context").assertIsDisplayed()
    }

    private fun contextWithVariable(variable: Variable.StringVariable): DivContext {
        return DivContext(composeRule.activity, divConfiguration {
            variableController = DivVariableController().apply { declare(variable) }
        })
    }
}
