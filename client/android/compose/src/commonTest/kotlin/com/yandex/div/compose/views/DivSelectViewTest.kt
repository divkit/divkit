package com.yandex.div.compose.views

import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.v2.runComposeUiTest
import com.yandex.div.compose.ComposeTestBase
import com.yandex.div.compose.TestReporter
import com.yandex.div.compose.divConfiguration
import com.yandex.div.compose.setDivContent
import com.yandex.div.model.DivAccessibility
import com.yandex.div.model.DivAccessibility.Mode
import com.yandex.div.model.DivAccessibility.Type
import com.yandex.div.runtime.variable.DivVariableController
import com.yandex.div.runtime.variable.Variable
import com.yandex.div.test.model.accessibility
import com.yandex.div.test.model.select
import com.yandex.div.test.model.selectOption
import kotlin.test.Test
import kotlin.test.assertEquals

@OptIn(ExperimentalTestApi::class)
class DivSelectViewTest : ComposeTestBase() {
    private val value = Variable.StringVariable("choice", "first")
    private val testReporter = TestReporter()
    private val configuration = divConfiguration {
        reporter = testReporter
        variableController = DivVariableController().apply { declare(value) }
    }

    @Test
    fun `empty value does not report warnings`() = runComposeUiTest {
        value.set("")
        setSelectContent()
        waitForIdle()

        assertEquals(emptyList(), testReporter.warnings)
    }

    @Test
    fun `known value with empty text does not report warnings`() = runComposeUiTest {
        value.set("empty")
        setSelectContent()
        waitForIdle()

        assertEquals(emptyList(), testReporter.warnings)
    }

    @Test
    fun `warning is reported when value becomes unknown`() = runComposeUiTest {
        setSelectContent()

        runOnIdle { value.set("unknown_country") }
        waitForIdle()

        assertEquals(
            listOf("No option found with value = \"unknown_country\""),
            testReporter.warnings,
        )
    }

    @Test
    fun `select has dropdown role without accessibility block`() = runComposeUiTest {
        setSelectContent()

        onNodeWithTag("select")
            .assert(SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.DropdownList))
    }

    @Test
    fun `auto accessibility type preserves dropdown role`() = runComposeUiTest {
        setSelectContent(accessibility(type = Type.AUTO))

        onNodeWithTag("select")
            .assert(SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.DropdownList))
    }

    @Test
    fun `explicit accessibility type overrides dropdown role`() = runComposeUiTest {
        setSelectContent(accessibility(type = Type.BUTTON))

        onNodeWithTag("select")
            .assert(SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Button))
    }

    @Test
    fun `explicit text accessibility type has no dropdown role`() = runComposeUiTest {
        setSelectContent(accessibility(type = Type.TEXT))

        onNodeWithTag("select").assert(SemanticsMatcher.keyNotDefined(SemanticsProperties.Role))
    }

    @Test
    fun `accessibility click opens regular select popup`() = runComposeUiTest {
        setSelectContent()

        onNodeWithTag("select").performSemanticsAction(SemanticsActions.OnClick) { it() }

        onNodeWithText("Second").assertIsDisplayed()
    }

    @Test
    fun `accessibility click opens merged select popup`() = runComposeUiTest {
        setSelectContent(accessibility(mode = Mode.MERGE))

        onNodeWithTag("select").performSemanticsAction(SemanticsActions.OnClick) { it() }

        onNodeWithText("Second").assertIsDisplayed()
    }

    @Test
    fun `merged select exposes current value`() = runComposeUiTest {
        setSelectContent(accessibility(mode = Mode.MERGE))

        onNodeWithTag("select").assertTextEquals("First")
    }

    @Test
    fun `merged select exposes changed value`() = runComposeUiTest {
        setSelectContent(accessibility(mode = Mode.MERGE))

        runOnIdle { value.set("second") }

        onNodeWithTag("select").assertTextEquals("Second")
    }

    @Test
    fun `merged select exposes hint when selected option is empty`() = runComposeUiTest {
        value.set("empty")
        setSelectContent(accessibility(mode = Mode.MERGE))

        onNodeWithTag("select").assertTextEquals("Choose an option")
    }

    @Test
    fun `choosing merged select option updates variable`() = runComposeUiTest {
        setSelectContent(accessibility(mode = Mode.MERGE))
        onNodeWithTag("select").performSemanticsAction(SemanticsActions.OnClick) { it() }

        onNodeWithText("Second").performSemanticsAction(SemanticsActions.OnClick) { it() }

        assertEquals("second", value.getValue())
    }

    @Test
    fun `excluded select has no accessibility click action`() = runComposeUiTest {
        setSelectContent(accessibility(mode = Mode.EXCLUDE))

        onNodeWithTag("select").assert(SemanticsMatcher.keyNotDefined(SemanticsActions.OnClick))
    }

    @Test
    fun `excluded select has no accessibility role`() = runComposeUiTest {
        setSelectContent(accessibility(mode = Mode.EXCLUDE))

        onNodeWithTag("select").assert(SemanticsMatcher.keyNotDefined(SemanticsProperties.Role))
    }

    private fun ComposeUiTest.setSelectContent(accessibility: DivAccessibility? = null) {
        setDivContent(
            configuration = configuration,
            content = select(
                accessibility = accessibility,
                hintText = "Choose an option",
                id = "select",
                options = listOf(
                    selectOption("first", "First"),
                    selectOption("second", "Second"),
                    selectOption("empty", ""),
                ),
                valueVariable = value.name,
            ),
        )
    }
}
