package com.yandex.div.compose

import android.view.View
import androidx.activity.ComponentActivity
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.State
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.yandex.div.model.DivData
import com.yandex.div.test.model.action
import com.yandex.div.test.model.container
import com.yandex.div.test.model.data
import com.yandex.div.test.model.expression
import com.yandex.div.test.model.setStateAction
import com.yandex.div.test.model.setVariableAction
import com.yandex.div.test.model.state
import com.yandex.div.test.model.text
import com.yandex.div.test.model.typedValue
import com.yandex.div.test.model.variable
import org.junit.Rule
import org.junit.runner.RunWith
import kotlin.test.BeforeTest
import kotlin.test.Test

@RunWith(AndroidJUnit4::class)
class DivViewRecompositionTest {

    @get:Rule
    val rule = createAndroidComposeRule<ComponentActivity>()

    private val mutableData = mutableStateOf(data(text(text = "")))

    private val activity: ComponentActivity
        get() = rule.activity

    private lateinit var divContext: DivContext

    @BeforeTest
    fun setUp() {
        divContext = DivContext(
            baseContext = activity,
            configuration = divConfiguration {
                reporter = TestReporter()
            }
        )
    }

    @Test
    fun `content changes when data is updated`() {
        mutableData.value = data(text(text = "Data 1"))

        setContent(mutableData)

        rule.onNodeWithText("Data 1").assertIsDisplayed()

        mutableData.value = data(text(text = "Data 2"))

        rule.onNodeWithText("Data 2").assertIsDisplayed()
    }

    @Test
    fun `new variables are used when data is updated`() {
        mutableData.value = data(
            text(text = expression("Data @{counter}")),
            variables = listOf(variable("counter", 1))
        )

        setContent(mutableData)

        rule.onNodeWithText("Data 1").assertIsDisplayed()

        mutableData.value = data(
            text(text = expression("Data @{counter}")),
            variables = listOf(variable("counter", 2))
        )

        rule.onNodeWithText("Data 2").assertIsDisplayed()
    }

    @Test
    fun `variable values are restored when data is switched back`() {
        val data = data(
            text(
                action = action(
                    typed = setVariableAction(name = "counter", value = typedValue(5))
                ),
                id = "button",
                text = expression("counter = @{counter}")
            ),
            variables = listOf(variable("counter", 1))
        )
        mutableData.value = data

        setContent(mutableData)

        rule.onNodeWithTag("button").apply {
            assertTextEquals("counter = 1")
            performClick()
            assertTextEquals("counter = 5")
        }

        mutableData.value = data(text(text = "New Data"))

        rule.onNodeWithText("New Data").assertIsDisplayed()

        mutableData.value = data

        rule.onNodeWithTag("button").assertTextEquals("counter = 5")
    }

    @Test
    fun `variable values are restored when ComposeView is recreated with the same context`() {
        val data = data(
            text(
                action = action(
                    typed = setVariableAction(name = "counter", value = typedValue(5))
                ),
                id = "button",
                text = expression("counter = @{counter}")
            ),
            variables = listOf(variable("counter", 1))
        )

        setContent(data)

        rule.onNodeWithTag("button").apply {
            assertTextEquals("counter = 1")
            performClick()
            assertTextEquals("counter = 5")
        }

        activity.setContentView(View(activity))
        setContent(data)

        rule.onNodeWithTag("button").assertTextEquals("counter = 5")
    }

    @Test
    fun `variable values are not restored when ComposeView is recreated and context is cleared`() {
        val data = data(
            text(
                action = action(
                    typed = setVariableAction(name = "counter", value = typedValue(5))
                ),
                id = "button",
                text = expression("counter = @{counter}")
            ),
            variables = listOf(variable("counter", 1))
        )

        setContent(data)

        rule.onNodeWithTag("button").apply {
            assertTextEquals("counter = 1")
            performClick()
            assertTextEquals("counter = 5")
        }

        activity.setContentView(View(activity))
        divContext.clearViewContext(data)
        setContent(data)

        rule.onNodeWithTag("button").assertTextEquals("counter = 1")
    }

    @Test
    fun `permanent state is restored when ComposeView is recreated and context is cleared`() {
        val data = stateCard(temporary = false)

        setContent(data)

        rule.onNodeWithTag("button").performClick()
        rule.onNodeWithText("Second").assertIsDisplayed()

        activity.setContentView(View(activity))
        divContext.clearViewContext(data)
        setContent(data)

        rule.onNodeWithText("Second").assertIsDisplayed()
    }

    @Test
    fun `permanent state is not applied to another data with the same log id`() {
        setContent(stateCard(temporary = false))

        rule.onNodeWithTag("button").performClick()
        rule.onNodeWithText("Second").assertIsDisplayed()

        activity.setContentView(View(activity))
        setContent(stateCard(temporary = false))

        rule.onNodeWithText("First").assertIsDisplayed()
    }

    @Test
    fun `permanent state of a state bound to a variable is restored when context is cleared`() {
        val data = data(
            state(
                id = "sample",
                stateIdVariable = "sample_state",
                states = listOf(
                    state(
                        div = text(
                            action = action(
                                typed = setStateAction("0/sample/second", temporary = false)
                            ),
                            id = "button",
                            text = "First"
                        ),
                        stateId = "first"
                    ),
                    state(
                        div = text(text = expression("Second, variable = @{sample_state}")),
                        stateId = "second"
                    )
                )
            ),
            variables = listOf(variable("sample_state", "first"))
        )

        setContent(data)

        rule.onNodeWithTag("button").performClick()
        rule.onNodeWithText("Second, variable = second").assertIsDisplayed()

        activity.setContentView(View(activity))
        divContext.clearViewContext(data)
        setContent(data)

        rule.onNodeWithText("Second, variable = second").assertIsDisplayed()
    }

    @Test
    fun `permanent state is kept when a later permanent action names a state that is not declared`() {
        divContext = DivContext(
            baseContext = activity,
            configuration = divConfiguration {
                reporter = TestReporter().apply { failOnError = false }
            }
        )
        val data = data(
            container(
                items = listOf(
                    text(
                        action = action(
                            typed = setStateAction("0/sample/second", temporary = false)
                        ),
                        id = "select",
                        text = "Select"
                    ),
                    text(
                        action = action(
                            typed = setStateAction("0/sample/removed", temporary = false)
                        ),
                        id = "break",
                        text = "Break"
                    ),
                    state(
                        id = "sample",
                        states = listOf(
                            state(div = text(text = "First"), stateId = "first"),
                            state(div = text(text = "Second"), stateId = "second")
                        )
                    )
                )
            )
        )

        setContent(data)

        rule.onNodeWithTag("select").performClick()
        rule.onNodeWithText("Second").assertIsDisplayed()
        rule.onNodeWithTag("break").performClick()
        rule.onNodeWithText("First").assertIsDisplayed()

        activity.setContentView(View(activity))
        divContext.clearViewContext(data)
        setContent(data)

        rule.onNodeWithText("Second").assertIsDisplayed()
    }

    @Test
    fun `temporary state of a state bound to a variable is not restored when context is cleared`() {
        val data = data(
            state(
                id = "sample",
                stateIdVariable = "sample_state",
                states = listOf(
                    state(
                        div = text(
                            action = action(typed = setStateAction("0/sample/second")),
                            id = "button",
                            text = "First"
                        ),
                        stateId = "first"
                    ),
                    state(div = text(text = "Second"), stateId = "second")
                )
            ),
            variables = listOf(variable("sample_state", "first"))
        )

        setContent(data)

        rule.onNodeWithTag("button").performClick()
        rule.onNodeWithText("Second").assertIsDisplayed()

        activity.setContentView(View(activity))
        divContext.clearViewContext(data)
        setContent(data)

        rule.onNodeWithText("First").assertIsDisplayed()
    }

    @Test
    fun `temporary state is not restored when ComposeView is recreated and context is cleared`() {
        val data = stateCard(temporary = true)

        setContent(data)

        rule.onNodeWithTag("button").performClick()
        rule.onNodeWithText("Second").assertIsDisplayed()

        activity.setContentView(View(activity))
        divContext.clearViewContext(data)
        setContent(data)

        rule.onNodeWithText("First").assertIsDisplayed()
    }

    @Test
    fun `permanent root state is restored when ComposeView is recreated and context is cleared`() {
        val data = data(
            states = listOf(
                DivData.State(
                    div = text(
                        action = action(typed = setStateAction("1", temporary = false)),
                        id = "button",
                        text = "Root 0"
                    ),
                    stateId = 0
                ),
                DivData.State(div = text(text = "Root 1"), stateId = 1)
            )
        )

        setContent(data)

        rule.onNodeWithTag("button").performClick()
        rule.onNodeWithText("Root 1").assertIsDisplayed()

        activity.setContentView(View(activity))
        divContext.clearViewContext(data)
        setContent(data)

        rule.onNodeWithText("Root 1").assertIsDisplayed()
    }

    private fun stateCard(temporary: Boolean) = data(
        state(
            id = "sample",
            states = listOf(
                state(
                    div = text(
                        action = action(
                            typed = setStateAction("0/sample/second", temporary = temporary)
                        ),
                        id = "button",
                        text = "First"
                    ),
                    stateId = "first"
                ),
                state(div = text(text = "Second"), stateId = "second")
            )
        )
    )

    private fun setContent(data: DivData) = setContent(mutableStateOf(data))

    private fun setContent(data: State<DivData>) {
        activity.setContentView(
            ComposeView(divContext.component.baseContext).apply {
                setContent {
                    CompositionLocalProvider(LocalDivContext provides divContext) {
                        DivView(data.value)
                    }
                }
            }
        )
    }
}
