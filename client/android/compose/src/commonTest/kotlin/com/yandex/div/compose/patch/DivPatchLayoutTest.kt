package com.yandex.div.compose.patch

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.unit.dp
import com.yandex.div.compose.ComposeTestBase
import com.yandex.div.compose.DivContext
import com.yandex.div.compose.DivView
import com.yandex.div.compose.LocalDivContext
import com.yandex.div.compose.TestExternalActionHandler
import com.yandex.div.compose.actionData
import com.yandex.div.compose.actions.DivActionSource
import com.yandex.div.compose.createDivContext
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
import kotlin.test.Test
import kotlin.test.assertEquals

@OptIn(ExperimentalTestApi::class)
class DivPatchLayoutTest : ComposeTestBase() {
    private val actionHandler = TestExternalActionHandler()

    private val divContext = createDivContext(
        divConfiguration {
            actionHandler = this@DivPatchLayoutTest.actionHandler
        },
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
}

@Composable
internal fun CardContent(divContext: DivContext, data: DivData, modifier: Modifier = Modifier) {
    CompositionLocalProvider(LocalDivContext provides divContext) { DivView(data, modifier) }
}

internal fun DivContext.patchCoordinator(data: DivData) =
    getViewContext(data).component.patchCoordinator

internal fun replaceTarget(replacement: Div, vararg onAppliedActions: DivAction) = DivPatch(
    changes = listOf(change("target", listOf(replacement))),
    onAppliedActions = onAppliedActions.toList(),
)
