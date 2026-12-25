package com.yandex.div.compose

import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.state.ToggleableState
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.SemanticsMatcher.Companion.keyIsDefined
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.v2.runComposeUiTest
import com.yandex.div.model.DivAccessibility.Mode
import com.yandex.div.model.DivAccessibility.Type
import com.yandex.div.test.model.accessibility
import com.yandex.div.test.model.container
import com.yandex.div.test.model.image
import com.yandex.div.test.model.text
import kotlin.test.Test

@OptIn(ExperimentalTestApi::class)
class DivViewAccessibilityTest : ComposeTestBase() {
    private val configuration = divConfiguration { reporter = TestReporter() }
    private val tag = "tag"

    @Test
    fun `description is set as content description`() = runComposeUiTest {
        setDivContent(
            configuration,
            text(
                id = tag,
                text = "Test",
                accessibility = accessibility(description = "Photo of a cat")
            )
        )

        onNodeWithTag(tag).assert(hasContentDescription("Photo of a cat"))
    }

    @Test
    fun `hint is set as content description when no description`() = runComposeUiTest {
        setDivContent(
            configuration,
            text(
                id = tag,
                text = "Test",
                accessibility = accessibility(hint = "Tap to open")
            )
        )

        onNodeWithTag(tag).assert(hasContentDescription("Tap to open"))
    }

    @Test
    fun `description and hint are combined with newline`() = runComposeUiTest {
        setDivContent(
            configuration,
            text(
                id = tag,
                text = "Test",
                accessibility = accessibility(
                    description = "Submit",
                    hint = "Tap to submit"
                )
            )
        )

        onNodeWithTag(tag).assert(hasContentDescription("Submit\nTap to submit"))
    }

    @Test
    fun `identical description and hint are not duplicated`() = runComposeUiTest {
        setDivContent(
            configuration,
            text(
                id = tag,
                text = "Test",
                accessibility = accessibility(
                    description = "Submit",
                    hint = "Submit"
                )
            )
        )

        onNodeWithTag(tag).assert(hasContentDescription("Submit"))
    }

    @Test
    fun `state description is applied`() = runComposeUiTest {
        setDivContent(
            configuration,
            text(
                id = tag,
                text = "Test",
                accessibility = accessibility(
                    description = "Loading",
                    stateDescription = "50% complete"
                )
            )
        )

        onNodeWithTag(tag).assert(hasStateDescription("50% complete"))
    }

    @Test
    fun `type button sets Button role`() = runComposeUiTest {
        setDivContent(
            configuration,
            text(
                id = tag,
                text = "Test",
                accessibility = accessibility(type = Type.BUTTON)
            )
        )

        onNodeWithTag(tag).assert(hasRole(Role.Button))
    }

    @Test
    fun `type image sets Image role`() = runComposeUiTest {
        setDivContent(
            configuration,
            text(
                id = tag,
                text = "Test",
                accessibility = accessibility(type = Type.IMAGE)
            )
        )

        onNodeWithTag(tag).assert(hasRole(Role.Image))
    }

    @Test
    fun `type checkbox sets Checkbox role`() = runComposeUiTest {
        setDivContent(
            configuration,
            text(
                id = tag,
                text = "Test",
                accessibility = accessibility(type = Type.CHECKBOX)
            )
        )

        onNodeWithTag(tag).assert(hasRole(Role.Checkbox))
    }

    @Test
    fun `type radio sets RadioButton role`() = runComposeUiTest {
        setDivContent(
            configuration,
            text(
                id = tag,
                text = "Test",
                accessibility = accessibility(type = Type.RADIO)
            )
        )

        onNodeWithTag(tag).assert(hasRole(Role.RadioButton))
    }

    @Test
    fun `type tab_bar sets Tab role`() = runComposeUiTest {
        setDivContent(
            configuration,
            text(
                id = tag,
                text = "Test",
                accessibility = accessibility(type = Type.TAB_BAR)
            )
        )

        onNodeWithTag(tag).assert(hasRole(Role.Tab))
    }

    @Test
    fun `type select sets DropdownList role`() = runComposeUiTest {
        setDivContent(
            configuration,
            text(
                id = tag,
                text = "Test",
                accessibility = accessibility(type = Type.SELECT)
            )
        )

        onNodeWithTag(tag).assert(hasRole(Role.DropdownList))
    }

    @Test
    fun `type header sets heading`() = runComposeUiTest {
        setDivContent(
            configuration,
            text(
                id = tag,
                text = "Test",
                accessibility = accessibility(type = Type.HEADER)
            )
        )

        onNodeWithTag(tag).assert(keyIsDefined(SemanticsProperties.Heading))
    }

    @Test
    fun `checkbox with is_checked true has toggleable state on`() = runComposeUiTest {
        setDivContent(
            configuration,
            text(
                id = tag,
                text = "Test",
                accessibility = accessibility(
                    type = Type.CHECKBOX,
                    isChecked = true
                )
            )
        )

        onNodeWithTag(tag).assert(hasToggleableState(ToggleableState.On))
    }

    @Test
    fun `checkbox with is_checked false has toggleable state off`() = runComposeUiTest {
        setDivContent(
            configuration,
            text(
                id = tag,
                text = "Test",
                accessibility = accessibility(
                    type = Type.CHECKBOX,
                    isChecked = false
                )
            )
        )

        onNodeWithTag(tag).assert(hasToggleableState(ToggleableState.Off))
    }

    @Test
    fun `is_checked is ignored for non-checkable type`() = runComposeUiTest {
        setDivContent(
            configuration,
            text(
                id = tag,
                text = "Test",
                accessibility = accessibility(
                    type = Type.BUTTON,
                    isChecked = true
                )
            )
        )

        onNodeWithTag(tag)
            .assert(hasRole(Role.Button))
            .assert(!hasToggleableState(ToggleableState.On))
    }

    @Test
    fun `accessibility is ignored for elements with mode=exclude`() = runComposeUiTest {
        setDivContent(
            configuration,
            text(
                text = "Test",
                accessibility = accessibility(
                    description = "Hidden text",
                    mode = Mode.EXCLUDE
                )
            )
        )

        onNode(hasContentDescription("Hidden text")).assertDoesNotExist()
    }

    @Test
    fun `accessibility is ignored for elements inside container with mode=exclude`() =
        runComposeUiTest {
            setDivContent(
                configuration,
                container(
                    items = listOf(
                        text(
                            text = "Item 1",
                            accessibility = accessibility(description = "Item description")
                        )
                    ),
                    accessibility = accessibility(mode = Mode.EXCLUDE)
                )
            )

            onNode(hasContentDescription("Item description")).assertDoesNotExist()
        }

    @Test
    fun `testTag is preserved for elements with mode=exclude`() = runComposeUiTest {
        setDivContent(
            configuration,
            text(
                id = tag,
                text = "Test",
                accessibility = accessibility(mode = Mode.EXCLUDE)
            )
        )

        onNodeWithTag(tag).assertIsDisplayed()
    }

    @Test
    fun `element inside container with mode=exclude is available by testTag`() = runComposeUiTest {
        setDivContent(
            configuration,
            container(
                items = listOf(
                    text(id = "item", text = "Item 1")
                ),
                accessibility = accessibility(mode = Mode.EXCLUDE)
            )
        )

        onNodeWithTag("item", useUnmergedTree = true).assertExists()
    }

    @Test
    fun `content description is preserved for elements with mode=merge`() = runComposeUiTest {
        setDivContent(
            configuration,
            container(
                id = tag,
                items = listOf(text(text = "Item 1")),
                accessibility = accessibility(
                    description = "Container description",
                    mode = Mode.MERGE
                )
            )
        )

        onNodeWithTag(tag).assert(hasContentDescription("Container description"))
    }

    @Test
    fun `accessibility is ignored for elements inside container with mode=merge`() =
        runComposeUiTest {
            setDivContent(
                configuration,
                container(
                    items = listOf(
                        text(
                            text = "Item 1",
                            accessibility = accessibility(description = "Item description")
                        )
                    ),
                    accessibility = accessibility(
                        description = "Container description",
                        mode = Mode.MERGE
                    )
                )
            )

            onNode(hasContentDescription("Item description")).assertDoesNotExist()
        }

    @Test
    fun `element inside container with mode=merge is available by testTag`() = runComposeUiTest {
        setDivContent(
            configuration,
            container(
                items = listOf(
                    text(id = "item", text = "Item 1")
                ),
                accessibility = accessibility(
                    description = "Container description",
                    mode = Mode.MERGE
                )
            )
        )

        onNodeWithTag("item", useUnmergedTree = true).assertIsDisplayed()
    }

    @Test
    fun `element without accessibility has no content description`() = runComposeUiTest {
        setDivContent(
            configuration,
            text(id = tag, text = "Test")
        )

        onNodeWithTag(tag).assert(!keyIsDefined(SemanticsProperties.ContentDescription))
    }

    @Test
    fun `auto mode resolves no role for text`() = runComposeUiTest {
        setDivContent(
            configuration,
            text(
                id = tag,
                text = "Test",
                accessibility = accessibility(type = Type.AUTO)
            )
        )

        onNodeWithTag(tag).assert(!keyIsDefined(SemanticsProperties.Role))
    }

    @Test
    fun `auto mode resolves Image role for image`() = runComposeUiTest {
        setDivContent(
            configuration,
            image(
                id = tag,
                accessibility = accessibility(type = Type.AUTO)
            )
        )

        onNodeWithTag(tag).assert(hasRole(Role.Image))
    }

    @Test
    fun `auto mode resolves no role for container`() = runComposeUiTest {
        setDivContent(
            configuration,
            container(
                id = tag,
                items = listOf(text(text = "Item")),
                accessibility = accessibility(
                    description = "Container",
                    type = Type.AUTO
                )
            )
        )

        onNodeWithTag(tag)
            .assert(hasContentDescription("Container"))
            .assert(!keyIsDefined(SemanticsProperties.Role))
    }
}

private fun hasRole(role: Role) =
    SemanticsMatcher.expectValue(SemanticsProperties.Role, role)

private fun hasToggleableState(state: ToggleableState) =
    SemanticsMatcher.expectValue(SemanticsProperties.ToggleableState, state)

private fun hasStateDescription(value: String) =
    SemanticsMatcher.expectValue(SemanticsProperties.StateDescription, value)
