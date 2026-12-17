package com.yandex.div.compose

import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.yandex.div.compose.custom.DivCustomEnvironment
import com.yandex.div.compose.custom.DivCustomViewFactory
import com.yandex.div.model.Div
import com.yandex.div.test.model.custom
import com.yandex.div.test.model.data
import com.yandex.div.test.model.jsonObject
import org.junit.Rule
import org.junit.runner.RunWith
import kotlin.test.Test
import kotlin.test.assertEquals

@RunWith(AndroidJUnit4::class)
class DivViewWithCustomTest {

    @get:Rule
    val rule = createComposeRule()

    private val reporter = TestReporter()

    private val configuration = divConfiguration {
        customViewFactories = mapOf("custom_text" to CustomTextViewFactory())
        reporter = this@DivViewWithCustomTest.reporter
    }

    @Test
    fun `error is reported if factory not found`() {
        reporter.failOnError = false

        setContent(
            custom(type = "unknown")
        )

        assertEquals("No custom view factory for custom_type: unknown", reporter.lastError)
    }

    @Test
    fun `custom is composed`() {
        setContent(
            custom(
                type = "custom_text",
                customProps = jsonObject("text" to "Hello!")
            )
        )

        rule.onNodeWithText("Hello!").assertIsDisplayed()
    }

    private fun setContent(content: Div) {
        rule.setContent(
            configuration = configuration,
            data = data(content)
        )
    }
}

private class CustomTextViewFactory : DivCustomViewFactory {
    @Composable
    override fun Content(modifier: Modifier, environment: DivCustomEnvironment) {
        Text(text = environment.data.customProps?.getString("text") ?: "")
    }
}
