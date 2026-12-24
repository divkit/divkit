package com.yandex.div.compose.patch

import android.view.View
import android.widget.FrameLayout
import androidx.activity.ComponentActivity
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.ViewCompositionStrategy
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.unit.dp
import androidx.test.core.app.ApplicationProvider.getApplicationContext
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.yandex.div.compose.DivContext
import com.yandex.div.compose.DivView
import com.yandex.div.compose.LocalDivContext
import com.yandex.div.compose.TestExternalActionHandler
import com.yandex.div.compose.actionData
import com.yandex.div.compose.actions.DivActionSource
import com.yandex.div.compose.divConfiguration
import com.yandex.div.compose.getViewContext
import com.yandex.div.model.Div
import com.yandex.div.model.DivAction
import com.yandex.div.model.DivData
import com.yandex.div.model.DivPatch
import com.yandex.div.test.model.action
import com.yandex.div.test.model.change
import com.yandex.div.test.model.constant
import com.yandex.div.test.model.container
import com.yandex.div.test.model.data
import com.yandex.div.test.model.fixed
import com.yandex.div.test.model.gallery
import com.yandex.div.test.model.text
import com.yandex.div.test.model.trigger
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.shadows.ShadowLooper
import kotlin.test.Test
import kotlin.test.assertEquals

@OptIn(ExperimentalTestApi::class)
@RunWith(AndroidJUnit4::class)
class DivPatchLayoutLifecycleTest {
    private val card = data(text(id = "target", text = "Before"))
    private val patch = replaceTarget(text(text = "After"))
    private val actionHandler = TestExternalActionHandler()
    private val divContext = DivContext(
        getApplicationContext(),
        divConfiguration { actionHandler = this@DivPatchLayoutLifecycleTest.actionHandler },
    )

    @Test
    fun `callback sees the new width when the patched layout is positioned`() = runComposeUiTest {
        val data = data(text(id = "target", text = constant("Before"), width = fixed(50)))
        val patch = replaceTarget(text(text = constant("After"), width = fixed(100)))
        val expectedWidth = with(density) { 100.dp.roundToPx() }
        val widthsAtCompletion = mutableListOf<Int>()
        var positionedWidth = 0
        setContent {
            CardContent(divContext, data, Modifier.onGloballyPositioned {
                positionedWidth = it.size.width
            })
        }

        runOnIdle {
            divContext.patchCoordinator(data).applyPatch(patch) {
                widthsAtCompletion.add(positionedWidth)
            }
        }

        runOnIdle { assertEquals(listOf(expectedWidth), widthsAtCompletion) }
    }

    @Test
    fun `success actions follow item triggers when a lazy gallery item is patched`() =
        runComposeUiTest {
            val item = container(items = listOf(text(id = "target", text = "Before")))
            val data = data(gallery(items = listOf(item)))
            val replacement = text(
                text = "After",
                triggers = listOf(trigger(action(id = "item trigger"), condition = "@{true}")),
            )
            val patch = replaceTarget(replacement, action(id = "applied"))
            setContent { CardContent(divContext, data) }

            runOnIdle { divContext.patchCoordinator(data).applyPatch(patch) }

            runOnIdle {
                assertEquals(
                    listOf(
                        actionData(id = "item trigger", source = DivActionSource.TRIGGER),
                        actionData(id = "applied", source = DivActionSource.PATCH),
                    ),
                    actionHandler.handledActions,
                )
            }
        }

    @Test
    fun `switching cards with the same revision completes the second patch`() = runComposeUiTest {
        val first = data(text(id = "target", text = "Before A"), logId = "a")
        val second = data(text(id = "target", text = "Before B"), logId = "b")
        val firstPatch = replaceTarget(text(text = "After A"), action(id = "first"))
        val secondPatch = replaceTarget(text(text = "After B"), action(id = "second"))
        val current = mutableStateOf(first)
        val firstAction = actionData(id = "first", source = DivActionSource.PATCH)
        val secondAction = actionData(id = "second", source = DivActionSource.PATCH)
        setContent { CardContent(divContext, current.value) }

        runOnIdle {
            divContext.patchCoordinator(first).applyPatch(firstPatch)
            divContext.patchCoordinator(second).applyPatch(secondPatch)
        }

        runOnIdle {
            assertEquals(listOf(firstAction), actionHandler.handledActions)
            current.value = second
        }

        onNodeWithText("After B").assertIsDisplayed()
        runOnIdle { assertEquals(listOf(firstAction, secondAction), actionHandler.handledActions) }
    }

    @Test
    fun `a pending callback runs only after a disposed card is laid out again`() {
        withAttachedComposeView { parent, view ->
            val divContext = DivContext(view.context, divConfiguration {})
            val coordinator = divContext.patchCoordinator(card)
            val positionedAtCompletion = mutableListOf<Boolean>()
            var replacementPositioned = false

            coordinator.applyPatch(patch) { positionedAtCompletion.add(replacementPositioned) }
            view.setCardContent(divContext)
            parent.layoutFrame()

            view.setContent {}
            view.disposeComposition()
            ShadowLooper.idleMainLooper()
            assertEquals(emptyList(), positionedAtCompletion)

            parent.removeView(view)
            val replacement = ComposeView(view.context).also(parent::addView)
            replacement.setCardContent(
                divContext,
                Modifier.onGloballyPositioned { replacementPositioned = true },
            )
            parent.layoutFrame()
            ShadowLooper.idleMainLooper()

            assertEquals(listOf(true), positionedAtCompletion)
        }
    }

    @Test
    fun `a retained composition completes only after a fresh layout when reattached`() {
        withAttachedComposeView { parent, view ->
            view.setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnViewTreeLifecycleDestroyed)
            val divContext = DivContext(view.context, divConfiguration {})
            val coordinator = divContext.patchCoordinator(card)
            val positionedAtCompletion = mutableListOf<Boolean>()
            var positioned = false

            coordinator.applyPatch(patch) { positionedAtCompletion.add(positioned) }
            view.setCardContent(divContext, Modifier.onGloballyPositioned { positioned = true })

            parent.removeView(view)
            view.visibility = View.GONE
            parent.addView(view)
            parent.layoutFrame()
            ShadowLooper.idleMainLooper()

            assertEquals(emptyList(), positionedAtCompletion)

            view.visibility = View.VISIBLE
            parent.layoutFrame()
            ShadowLooper.idleMainLooper()
            parent.layoutFrame()
            ShadowLooper.idleMainLooper()

            assertEquals(listOf(true), positionedAtCompletion)
        }
    }

    private fun ComposeView.setCardContent(
        divContext: DivContext,
        modifier: Modifier = Modifier,
    ) = setContent {
        CardContent(divContext, card, modifier)
    }

    @Composable
    private fun CardContent(divContext: DivContext, data: DivData, modifier: Modifier = Modifier) {
        CompositionLocalProvider(LocalDivContext provides divContext) { DivView(data, modifier) }
    }

    private fun DivContext.patchCoordinator(data: DivData) =
        getViewContext(data).component.patchCoordinator

    private fun replaceTarget(replacement: Div, vararg onAppliedActions: DivAction) = DivPatch(
        changes = listOf(change("target", listOf(replacement))),
        onAppliedActions = onAppliedActions.toList(),
    )

    private fun FrameLayout.layoutFrame() {
        val size = 200
        val measureSpec = View.MeasureSpec.makeMeasureSpec(size, View.MeasureSpec.EXACTLY)
        measure(measureSpec, measureSpec)
        layout(0, 0, size, size)
        viewTreeObserver.dispatchOnPreDraw()
    }

    private fun withAttachedComposeView(test: (FrameLayout, ComposeView) -> Unit) {
        Robolectric.buildActivity(ComponentActivity::class.java).setup().use { controller ->
            val activity = controller.get()
            val parent = FrameLayout(activity)
            activity.setContentView(parent)
            val view = ComposeView(activity).also(parent::addView)
            test(parent, view)
        }
    }
}
