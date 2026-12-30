package com.yandex.div.compose.container

import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.v2.runComposeUiTest
import com.yandex.div.compose.ComposeTestBase
import com.yandex.div.compose.TestReporter
import com.yandex.div.compose.divConfiguration
import com.yandex.div.compose.setDivContent
import com.yandex.div.core.json.JsonArray
import com.yandex.div.model.expression.Expression
import com.yandex.div.runtime.variable.DivVariableController
import com.yandex.div.runtime.variable.Variable
import com.yandex.div.test.model.constant
import com.yandex.div.test.model.expression
import com.yandex.div.test.model.jsonArray
import com.yandex.div.test.model.jsonObject
import kotlin.test.Test

/**
 * A built item keeps its local state while its key stays the same: a resolved id within one
 * prototype, told apart by position when the id repeats, or the data and the index of an item
 * without an id.
 */
@OptIn(ExperimentalTestApi::class)
class DivViewWithItemBuilderItemKeyTest : ComposeTestBase() {

    @Test
    fun `local state follows the same id after insertion before the item`() = checkItemState(
        elements = jsonArray(jsonObject("id" to "kept")),
        clicked = "initial kept 0",
        updatedElements = jsonArray(jsonObject("id" to "new"), jsonObject("id" to "kept")),
        expected = listOf("changed kept 1", "initial new 0"),
    )

    @Test
    fun `local state survives a data change with the same id`() = checkItemState(
        elements = jsonArray(jsonObject("id" to "kept", "version" to 1)),
        clicked = "initial kept 0",
        updatedElements = jsonArray(jsonObject("id" to "kept", "version" to 2)),
        expected = listOf("changed kept 0"),
    )

    @Test
    fun `items with a repeated id keep separate local state`() = checkItemState(
        elements = jsonArray(jsonObject("id" to "first"), jsonObject("id" to "second")),
        id = constant("repeated"),
        clicked = "initial first 0",
        expected = listOf("changed first 0", "initial second 1"),
    )

    @Test
    fun `a repeated id stays distinct from a literal id with a position suffix`() = checkItemState(
        elements = jsonArray(
            jsonObject("id" to "a"),
            jsonObject("id" to "a"),
            jsonObject("id" to "a#1")
        ),
        clicked = "initial a 1",
        expected = listOf("changed a 1", "initial a#1 2"),
    )

    @Test
    fun `local state resets without an id when the index changes`() = checkItemState(
        elements = jsonArray(jsonObject("id" to "kept")),
        id = null,
        clicked = "initial kept 0",
        updatedElements = jsonArray(jsonObject("id" to "new"), jsonObject("id" to "kept")),
        expected = listOf("initial kept 1"),
    )

    @Test
    fun `local state resets without an id when the data changes`() = checkItemState(
        elements = jsonArray(jsonObject("id" to "kept")),
        id = null,
        clicked = "initial kept 0",
        updatedElements = jsonArray(jsonObject("id" to "kept", "version" to 2)),
        expected = listOf("initial kept 0"),
    )

    private fun checkItemState(
        elements: JsonArray,
        clicked: String,
        expected: List<String>,
        updatedElements: JsonArray? = null,
        id: Expression<String>? = expression("@{it.getString('id')}"),
    ) = runComposeUiTest {
        val items = Variable.ArrayVariable("elements", elements)
        val configuration = divConfiguration {
            reporter = TestReporter()
            variableController = DivVariableController().apply { declare(items) }
        }
        setDivContent(configuration, content = editableItems(id))
        onNodeWithText(clicked).performClick()

        updatedElements?.let(items::set)

        expected.forEach { onNodeWithText(it).assertExists() }
    }
}
