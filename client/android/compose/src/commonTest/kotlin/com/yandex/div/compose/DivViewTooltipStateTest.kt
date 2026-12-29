package com.yandex.div.compose

import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.v2.runComposeUiTest
import com.yandex.div.model.Div
import com.yandex.div.model.DivTooltip
import com.yandex.div.test.model.action
import com.yandex.div.test.model.constant
import com.yandex.div.test.model.container
import com.yandex.div.test.model.itemBuilder
import com.yandex.div.test.model.jsonArray
import com.yandex.div.test.model.jsonObject
import com.yandex.div.test.model.prototype
import com.yandex.div.test.model.setStateAction
import com.yandex.div.test.model.showTooltipAction
import com.yandex.div.test.model.state
import com.yandex.div.test.model.text
import kotlin.test.Test
import kotlin.test.assertEquals

@OptIn(ExperimentalTestApi::class)
class DivViewTooltipStateTest : ComposeTestBase() {
    private val reporter = TestReporter()
    private val openMenu = text(
        id = "open_menu",
        text = "Open menu",
        action = action(typed = setStateAction("menu/open")),
    )

    @Test
    fun `relative path switches a state built by item_builder in a tooltip`() = runComposeUiTest {
        val items = container(itemBuilder = itemBuilder(
            data = jsonArray(jsonObject()),
            prototypes = listOf(prototype(div = menu(textId = "menu_text"))),
        ))
        showTooltip(content = container(items = listOf(openMenu, items)))

        onNodeWithTag("open_menu").performClick()

        onNodeWithTag("menu_text").assertTextEquals("open")
    }

    @Test
    fun `relative path switches a state in the substrate of a tooltip`() = runComposeUiTest {
        showTooltip(content = openMenu, substrate = menu(textId = "substrate_text"))

        onNodeWithTag("open_menu").performClick()

        onNodeWithTag("substrate_text").assertTextEquals("open")
    }

    @Test
    fun `relative path is rejected when the content and the substrate of a tooltip both have the state`() = runComposeUiTest {
        reporter.failOnError = false
        showTooltip(
            content = container(items = listOf(openMenu, menu(textId = "content_text"))),
            substrate = menu(textId = "substrate_text"),
        )

        onNodeWithTag("open_menu").performClick()

        runOnIdle {
            assertEquals("State 'menu/open' is ambiguous in shown tooltips", reporter.lastError)
        }
        onNodeWithTag("content_text").assertTextEquals("closed")
        onNodeWithTag("substrate_text").assertTextEquals("closed")
    }

    @Test
    fun `relative path with an empty state id keeps the selected state`() = runComposeUiTest {
        reporter.failOnError = false
        val clearMenu = text(
            id = "clear_menu",
            text = "Clear menu",
            action = action(typed = setStateAction("menu/")),
        )
        showTooltip(content = container(items = listOf(openMenu, clearMenu, menu(textId = "menu_text"))))
        onNodeWithTag("open_menu").performClick()

        onNodeWithTag("clear_menu").performClick()

        runOnIdle {
            assertEquals("Empty state id in set_state path: menu/", reporter.lastError)
        }
        onNodeWithTag("menu_text").assertTextEquals("open")
    }

    private fun menu(textId: String): Div = state(
        id = "menu",
        states = listOf(
            state(stateId = "closed", div = text(id = textId, text = "closed")),
            state(stateId = "open", div = text(id = textId, text = "open")),
        ),
    )

    private fun ComposeUiTest.showTooltip(content: Div, substrate: Div? = null) {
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
        setDivContent(
            configuration = divConfiguration { reporter = this@DivViewTooltipStateTest.reporter },
            content = anchor,
        )
        onNodeWithText("Show tooltip").performClick()
    }
}
