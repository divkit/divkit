package com.yandex.div.compose

import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.v2.runComposeUiTest
import com.yandex.div.compose.custom.DivCustomEnvironment
import com.yandex.div.compose.custom.DivCustomViewFactory
import com.yandex.div.test.model.custom
import com.yandex.div.test.model.jsonObject
import kotlin.test.Test
import kotlin.test.assertEquals

@OptIn(ExperimentalTestApi::class)
class DivViewWithCustomTest : ComposeTestBase() {
    private val reporter = TestReporter()

    private val configuration = divConfiguration {
        customViewFactories = mapOf("custom_text" to CustomTextViewFactory())
        reporter = this@DivViewWithCustomTest.reporter
    }

    @Test
    fun `error is reported if factory not found`() = runComposeUiTest {
        reporter.failOnError = false

        setDivContent(
            configuration,
            custom(type = "unknown")
        )

        assertEquals("No custom view factory for custom_type: unknown", reporter.lastError)
    }

    @Test
    fun `custom is composed`() = runComposeUiTest {
        setDivContent(
            configuration,
            custom(
                type = "custom_text",
                customProps = jsonObject("text" to "Hello!")
            )
        )

        onNodeWithText("Hello!").assertIsDisplayed()
    }
}

private class CustomTextViewFactory : DivCustomViewFactory {
    @Composable
    override fun Content(modifier: Modifier, environment: DivCustomEnvironment) {
        Text(text = environment.data.customProps?.getString("text") ?: "")
    }
}
