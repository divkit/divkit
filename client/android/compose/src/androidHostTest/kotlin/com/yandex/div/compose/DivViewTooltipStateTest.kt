package com.yandex.div.compose

import androidx.activity.ComponentActivity
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.yandex.div.model.Div
import com.yandex.div.model.DivTooltip
import com.yandex.div.test.model.action
import com.yandex.div.test.model.constant
import com.yandex.div.test.model.container
import com.yandex.div.test.model.data
import com.yandex.div.test.model.itemBuilder
import com.yandex.div.test.model.jsonArray
import com.yandex.div.test.model.jsonObject
import com.yandex.div.test.model.prototype
import com.yandex.div.test.model.setStateAction
import com.yandex.div.test.model.showTooltipAction
import com.yandex.div.test.model.state
import com.yandex.div.test.model.text
import org.junit.Rule
import org.junit.runner.RunWith
import kotlin.test.Test
import kotlin.test.assertEquals

@RunWith(AndroidJUnit4::class)
class DivViewTooltipStateTest {

    @get:Rule
    val rule = createAndroidComposeRule<ComponentActivity>()

    private val reporter = TestReporter()
    private val openMenu = text(
        id = "open_menu",
        text = "Open menu",
        action = action(typed = setStateAction("menu/open")),
    )

    @Test
    fun `relative path switches a state built by item_builder in a tooltip`() {
        val items = container(itemBuilder = itemBuilder(
            data = jsonArray(jsonObject()),
            prototypes = listOf(prototype(div = menu(textId = "menu_text"))),
        ))
        showTooltip(content = container(items = listOf(openMenu, items)))

        rule.onNodeWithTag("open_menu").performClick()

        rule.onNodeWithTag("menu_text").assertTextEquals("open")
    }

    @Test
    fun `relative path switches a state in the substrate of a tooltip`() {
        showTooltip(content = openMenu, substrate = menu(textId = "substrate_text"))

        rule.onNodeWithTag("open_menu").performClick()

        rule.onNodeWithTag("substrate_text").assertTextEquals("open")
    }

    @Test
    fun `relative path is rejected when the content and the substrate of a tooltip both have the state`() {
        reporter.failOnError = false
        showTooltip(
            content = container(items = listOf(openMenu, menu(textId = "content_text"))),
            substrate = menu(textId = "substrate_text"),
        )

        rule.onNodeWithTag("open_menu").performClick()

        rule.runOnIdle {
            assertEquals("State 'menu/open' is ambiguous in shown tooltips", reporter.lastError)
        }
        rule.onNodeWithTag("content_text").assertTextEquals("closed")
        rule.onNodeWithTag("substrate_text").assertTextEquals("closed")
    }

    @Test
    fun `relative path with an empty state id keeps the selected state`() {
        reporter.failOnError = false
        val clearMenu = text(
            id = "clear_menu",
            text = "Clear menu",
            action = action(typed = setStateAction("menu/")),
        )
        showTooltip(content = container(items = listOf(openMenu, clearMenu, menu(textId = "menu_text"))))
        rule.onNodeWithTag("open_menu").performClick()

        rule.onNodeWithTag("clear_menu").performClick()

        rule.runOnIdle {
            assertEquals("Empty state id in set_state path: menu/", reporter.lastError)
        }
        rule.onNodeWithTag("menu_text").assertTextEquals("open")
    }

    private fun menu(textId: String): Div = state(
        id = "menu",
        states = listOf(
            state(stateId = "closed", div = text(id = textId, text = "closed")),
            state(stateId = "open", div = text(id = textId, text = "open")),
        ),
    )

    private fun showTooltip(content: Div, substrate: Div? = null) {
        val anchor = text(
            text = "Show tooltip",
            action = action(typed = showTooltipAction(id = "tooltip")),
            tooltips = listOf(
                DivTooltip(
                    id = "tooltip",
                    position = constant(DivTooltip.Position.CENTER),
                    duration = constant(0L),
                    div = content,
                    substrateDiv = substrate,
                )
            ),
        )
        val divContext = DivContext(
            baseContext = rule.activity,
            configuration = divConfiguration { reporter = this@DivViewTooltipStateTest.reporter },
        )
        val divData = data(anchor)
        rule.activity.setContentView(
            ComposeView(context = divContext.component.baseContext).apply {
                setContent {
                    CompositionLocalProvider(LocalDivContext provides divContext) {
                        DivView(divData)
                    }
                }
            }
        )
        rule.onNodeWithText("Show tooltip").performClick()
    }
}
