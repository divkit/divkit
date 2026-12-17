package com.yandex.div.compose

import androidx.activity.ComponentActivity
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.assertIsNotFocused
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.yandex.div.model.DivData
import com.yandex.div.model.DivFocus
import com.yandex.div.model.DivTooltip
import com.yandex.div.model.DivTooltipMode
import com.yandex.div.model.DivTooltipModeModal
import com.yandex.div.model.DivTooltipModeNonModal
import com.yandex.div.test.model.action
import com.yandex.div.test.model.constant
import com.yandex.div.test.model.container
import com.yandex.div.test.model.data
import com.yandex.div.test.model.focusElementAction
import com.yandex.div.test.model.showTooltipAction
import com.yandex.div.test.model.state
import com.yandex.div.test.model.text
import org.junit.Rule
import org.junit.runner.RunWith
import kotlin.test.Test
import kotlin.test.assertEquals

@RunWith(AndroidJUnit4::class)
class DivViewWithScopedTooltipsTest {
    @get:Rule
    val rule = createAndroidComposeRule<ComponentActivity>()

    private val reporter = TestReporter()
    private val divContext by lazy {
        DivContext(rule.activity, divConfiguration { reporter = this@DivViewWithScopedTooltipsTest.reporter })
    }

    @Test
    fun `a show action can open a tooltip anchored inside an open tooltip`() {
        val details = tooltip("details", "Details")
        val help = DivTooltip(
            id = "help",
            position = constant(DivTooltip.Position.BOTTOM),
            duration = constant(0L),
            div = text(
                text = "Show details",
                tooltips = listOf(details),
                action = action(typed = showTooltipAction("details")),
            ),
        )
        setContent(data(text(
            text = "Show help",
            tooltips = listOf(help),
            action = action(typed = showTooltipAction("help")),
        )))
        rule.onNodeWithText("Show help").performClick()

        rule.onNodeWithText("Show details").performClick()

        rule.onNodeWithText("Details").assertExists()
    }

    @Test
    fun `focus prefers the target in the card when an open tooltip repeats the scope id`() {
        val popup = DivTooltip(
            id = "help",
            position = constant(DivTooltip.Position.BOTTOM),
            duration = constant(0L),
            mode = DivTooltipMode.NonModal(DivTooltipModeNonModal()),
            div = container(id = "scope", items = listOf(
                text(id = "target", text = "Popup target", focus = DivFocus()),
            )),
        )
        val card = data(container(id = "scope", items = listOf(
            text(id = "target", text = "Card target", focus = DivFocus()),
            text(
                text = "Show help",
                tooltips = listOf(popup),
                action = action(typed = showTooltipAction("help")),
            ),
        )))
        setContent(card)
        rule.onNodeWithText("Show help").performClick()
        rule.onNodeWithText("Popup target").assertExists()

        rule.runOnIdle {
            divContext.debugFeatures.performAction(card, action(
                scopeId = "scope",
                typed = focusElementAction("target"),
            ))
        }

        rule.onNodeWithText("Card target").assertIsFocused()
    }

    @Test
    fun `focus finds a scope inside an open tooltip`() {
        val popup = DivTooltip(
            id = "help",
            position = constant(DivTooltip.Position.BOTTOM),
            duration = constant(0L),
            mode = DivTooltipMode.Modal(DivTooltipModeModal()),
            div = container(id = "popup_scope", items = listOf(
                text(id = "target", text = "Popup target", focus = DivFocus()),
            )),
        )
        val card = data(container(items = listOf(
            text(id = "target", text = "Card target", focus = DivFocus()),
            text(text = "Show help", tooltips = listOf(popup), action = action(typed = showTooltipAction("help"))),
        )))
        setContent(card)
        rule.onNodeWithText("Show help").performClick()

        rule.runOnIdle {
            divContext.debugFeatures.performAction(card, action(
                scopeId = "popup_scope",
                typed = focusElementAction("target"),
            ))
        }

        rule.onNodeWithText("Popup target").assertIsFocused()
    }

    @Test
    fun `focus finds a tooltip target anchored within the requested card scope`() {
        val popup = DivTooltip(
            id = "help",
            position = constant(DivTooltip.Position.BOTTOM),
            duration = constant(0L),
            div = text(id = "target", text = "Popup target", focus = DivFocus()),
        )
        val card = data(container(id = "scope", items = listOf(
            text(text = "Show help", tooltips = listOf(popup), action = action(typed = showTooltipAction("help"))),
        )))
        setContent(card)
        rule.onNodeWithText("Show help").performClick()

        rule.runOnIdle {
            divContext.debugFeatures.performAction(card, action(
                scopeId = "scope",
                typed = focusElementAction("target"),
            ))
        }

        rule.onNodeWithText("Popup target").assertIsFocused()
    }

    @Test
    fun `equal tooltip scopes remain ambiguous under an active state`() {
        reporter.failOnError = false
        val first = focusTooltip("first", "First target")
        val second = focusTooltip("second", "Second target")
        val anchor = text(
            text = constant("Show tooltips"),
            tooltips = listOf(first, second),
            actions = listOf(action(typed = showTooltipAction("first")), action(typed = showTooltipAction("second"))),
        )
        val card = data(state(id = "switch", states = listOf(state(stateId = "shown", div = anchor))))
        setContent(card)
        rule.onNodeWithText("Show tooltips").performClick()
        rule.onNodeWithText("First target").assertExists()
        rule.onNodeWithText("Second target").assertExists()

        rule.runOnIdle {
            divContext.debugFeatures.performAction(card, action(
                scopeId = "popup_scope",
                typed = focusElementAction("target"),
            ))
        }

        assertEquals("Scope with id 'popup_scope' is ambiguous", reporter.lastError)
    }

    @Test
    fun `focus with a missing scope finds the only target in an open tooltip`() {
        val popup = DivTooltip(
            id = "help",
            position = constant(DivTooltip.Position.BOTTOM),
            duration = constant(0L),
            mode = DivTooltipMode.Modal(DivTooltipModeModal()),
            div = text(id = "target", text = "Popup target", focus = DivFocus()),
        )
        val card = data(text(
            text = "Show help",
            tooltips = listOf(popup),
            action = action(typed = showTooltipAction("help")),
        ))
        setContent(card)
        rule.onNodeWithText("Show help").performClick()

        rule.runOnIdle {
            divContext.debugFeatures.performAction(card, action(
                scopeId = "missing",
                typed = focusElementAction("target"),
            ))
        }

        rule.onNodeWithText("Popup target").assertIsFocused()
        assertEquals(listOf("Scope with id 'missing' not found"), reporter.warnings)
    }

    @Test
    fun `focus without scope rejects the same target in the card and in the tooltip`() {
        // Arrange
        reporter.failOnError = false
        val popup = DivTooltip(
            id = "help",
            position = constant(DivTooltip.Position.BOTTOM),
            duration = constant(0L),
            mode = DivTooltipMode.Modal(DivTooltipModeModal()),
            div = text(id = "target", text = "Popup target", focus = DivFocus()),
        )
        val card = data(container(id = "card", items = listOf(
            text(id = "target", text = "Card target", focus = DivFocus()),
            text(text = "Show help", tooltips = listOf(popup), action = action(typed = showTooltipAction("help"))),
        )))
        setContent(card)
        rule.onNodeWithText("Show help").performClick()
        rule.onNodeWithText("Popup target").assertExists()

        // Act
        rule.runOnIdle {
            divContext.debugFeatures.performAction(card, action(typed = focusElementAction("target")))
        }

        // Assert
        assertEquals("Element with id 'target' is ambiguous", reporter.lastError)
        rule.onNodeWithText("Card target").assertIsNotFocused()
    }

    private fun tooltip(id: String, label: String) = DivTooltip(
        id = id,
        position = constant(DivTooltip.Position.CENTER),
        div = text(text = label),
        duration = constant(0L),
    )

    private fun focusTooltip(id: String, label: String) = DivTooltip(
        id = id,
        position = constant(DivTooltip.Position.BOTTOM),
        duration = constant(0L),
        mode = DivTooltipMode.NonModal(DivTooltipModeNonModal()),
        div = container(id = "popup_scope", items = listOf(text(id = "target", text = label, focus = DivFocus()))),
    )

    private fun setContent(divData: DivData) {
        rule.activity.setContentView(ComposeView(rule.activity).apply {
            setContent {
                CompositionLocalProvider(LocalDivContext provides divContext) {
                    DivView(divData)
                }
            }
        })
    }
}
