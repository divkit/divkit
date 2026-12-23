package com.yandex.div.compose.patch

import android.view.View
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.yandex.div.compose.TestReporter
import com.yandex.div.compose.actions.DivActionHandler
import com.yandex.div.compose.actions.DivActionHandlingContext
import com.yandex.div.compose.actions.DivActionSource
import com.yandex.div.compose.collection.CollectionItemScopeStorage
import com.yandex.div.compose.context.CompositionKeyStorage
import com.yandex.div.compose.context.DivLocalComponentStorage
import com.yandex.div.compose.createExpressionResolver
import com.yandex.div.compose.di.DivLocalComponent
import com.yandex.div.compose.pager.DivPagerStateStorage
import com.yandex.div.compose.visibility.VisibilityTransitionStorage
import com.yandex.div.model.Div
import com.yandex.div.model.DivAction
import com.yandex.div.model.DivPatch
import com.yandex.div.test.model.action
import com.yandex.div.test.model.change
import com.yandex.div.test.model.constant
import com.yandex.div.test.model.container
import com.yandex.div.test.model.data
import com.yandex.div.test.model.tabItem
import com.yandex.div.test.model.tabs
import com.yandex.div.test.model.text
import com.yandex.div.test.model.variable
import org.junit.runner.RunWith
import org.mockito.kotlin.doReturn
import org.mockito.kotlin.inOrder
import org.mockito.kotlin.mock
import org.mockito.kotlin.verifyNoInteractions
import org.mockito.kotlin.verifyNoMoreInteractions
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertSame
import kotlin.test.assertTrue

@RunWith(AndroidJUnit4::class)
class DivPatchCoordinatorTest {

    private val actionHandler = mock<DivActionHandler>()
    private val actionHandlingContext = mock<DivActionHandlingContext>()
    private val reporter = TestReporter()
    private val expressionResolver = createExpressionResolver(reporter)
    private val rootComponent = mock<DivLocalComponent> {
        on { actionHandler } doReturn this@DivPatchCoordinatorTest.actionHandler
        on { actionHandlingContext } doReturn this@DivPatchCoordinatorTest.actionHandlingContext
        on { expressionResolver } doReturn this@DivPatchCoordinatorTest.expressionResolver
        on { reporter } doReturn this@DivPatchCoordinatorTest.reporter
    }
    private val states = mutableStateOf(data(text(id = "target", text = "Before")).states)
    private val localComponentStorage = DivLocalComponentStorage()

    private val coordinator = DivPatchCoordinator(
        collectionItemScopeStorage = CollectionItemScopeStorage(),
        compositionKeyStorage = CompositionKeyStorage(),
        localComponentStorage = localComponentStorage,
        pagerStateStorage = DivPagerStateStorage(),
        rootLocalComponent = lazyOf(rootComponent),
        states = states,
        visibilityTransitionStorage = VisibilityTransitionStorage(),
    )

    @Test
    fun `patches complete in order when a stale layout signal arrives before the latest layout`() {
        val firstAction = action(id = "first")
        val secondAction = action(id = "second")
        val firstPatch = replaceTarget(text(id = "target", text = "First"), firstAction)
        val secondPatch = replaceTarget(text(text = "Second"), secondAction)
        val firstCallback = mock<Runnable>()
        val secondCallback = mock<Runnable>()

        coordinator.applyPatch(firstPatch, firstCallback::run)
        val staleRevision = coordinator.revision
        coordinator.applyPatch(secondPatch, secondCallback::run)

        coordinator.onLayoutApplied(staleRevision)
        verifyNoInteractions(actionHandler, firstCallback, secondCallback)

        coordinator.onLayoutApplied(coordinator.revision)

        inOrder(actionHandler, firstCallback, secondCallback) {
            verify(actionHandler).handle(
                actionHandlingContext, listOf(firstAction), DivActionSource.PATCH,
            )
            verify(firstCallback).run()
            verify(actionHandler).handle(
                actionHandlingContext, listOf(secondAction), DivActionSource.PATCH,
            )
            verify(secondCallback).run()
        }
        verifyNoMoreInteractions(actionHandler, firstCallback, secondCallback)
    }

    @OptIn(ExperimentalTestApi::class)
    @Test
    fun `only the latest wait completes when the layout revision changes`() = runComposeUiTest {
        val completedPatches = mutableListOf<String>()
        val firstPatch = replaceTarget(text(id = "target", text = "First"))
        val secondPatch = replaceTarget(text(text = "Second"))
        val layoutCallbacks = mutableListOf<() -> Unit>()
        val layoutObserver = PatchLayoutObserver<View> { _, onLayoutApplied ->
            layoutCallbacks.add(onLayoutApplied)
            AutoCloseable { layoutCallbacks.remove(onLayoutApplied) }
        }
        setContent { coordinator.onComposition(LocalView.current, layoutObserver) }

        runOnIdle { coordinator.applyPatch(firstPatch) { completedPatches.add("first") } }
        val firstWait = runOnIdle { layoutCallbacks.single() }

        runOnIdle { coordinator.applyPatch(secondPatch) { completedPatches.add("second") } }

        runOnIdle {
            assertTrue(firstWait !in layoutCallbacks)
            layoutCallbacks.single().invoke()
            assertEquals(listOf("first", "second"), completedPatches)
        }
    }

    @Test
    fun `obsolete aliases are released when the latest layout replaces the old tree`() {
        val root = container(
            items = listOf(text(id = "target", text = "Before")),
            variables = listOf(variable("local", 1)),
        )
        val patch = replaceTarget(text(id = "target", text = "After"))
        val originalComponent = mock<DivLocalComponent> {
            on { expressionResolver } doReturn this@DivPatchCoordinatorTest.expressionResolver
            on { triggerStorage } doReturn mock()
        }
        states.value = data(root).states
        localComponentStorage.put(root.value(), originalComponent)

        coordinator.applyPatch(patch)
        val staleRevision = coordinator.revision
        coordinator.applyPatch(patch)

        coordinator.onLayoutApplied(staleRevision)
        assertSame(originalComponent, localComponentStorage.get(root.value()))

        coordinator.onLayoutApplied(coordinator.revision)

        val currentRoot = states.value.single().div.value()
        assertNull(localComponentStorage.get(root.value()))
        assertSame(originalComponent, localComponentStorage.get(currentRoot))
    }

    @Test
    fun `invalid tab replacement reports an error without dropping valid sibling changes`() {
        reporter.failOnError = false

        val original = text(id = "first", text = "Keep")
        val tabs = tabs(items = listOf(
            tabItem(original, title = "First"),
            tabItem(text(id = "second", text = "Before"), title = "Second"),
        ))
        states.value = data(tabs).states
        val patch = DivPatch(
            changes = listOf(
                change("first", listOf(text(text = "One"), text(text = "Two"))),
                change("second", listOf(text(id = "replacement", text = "After"))),
            ),
            mode = constant(DivPatch.Mode.PARTIAL),
        )

        assertTrue(coordinator.applyPatch(patch))

        val items = (states.value.single().div as Div.Tabs).value.items
        assertSame(original, items.first().div)
        assertEquals("replacement", items.last().div.value().id)
        assertEquals(
            "Cannot patch tab content 'first'. Expected exactly one replacement div, got 2.",
            reporter.errors.single(),
        )
        assertTrue(reporter.warnings.isEmpty())
    }

    private fun replaceTarget(replacement: Div, vararg onAppliedActions: DivAction) = DivPatch(
        changes = listOf(change("target", listOf(replacement))),
        onAppliedActions = onAppliedActions.toList(),
    )
}
