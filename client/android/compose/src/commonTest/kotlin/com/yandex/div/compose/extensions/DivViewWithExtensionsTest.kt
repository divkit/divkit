package com.yandex.div.compose.extensions

import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.onChild
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.v2.runComposeUiTest
import com.yandex.div.compose.ComposeTestBase
import com.yandex.div.compose.TestReporter
import com.yandex.div.compose.divConfiguration
import com.yandex.div.compose.setDivContent
import com.yandex.div.model.DivExtension
import com.yandex.div.test.model.constant
import com.yandex.div.test.model.jsonObject
import com.yandex.div.test.model.text
import kotlin.test.Test
import kotlin.test.assertEquals

@OptIn(ExperimentalTestApi::class)
class DivViewWithExtensionsTest : ComposeTestBase() {
    private val reporter = TestReporter()

    private val configuration = divConfiguration {
        extensionHandlers = mapOf("wrapper" to WrapperExtensionHandler())
        reporter = this@DivViewWithExtensionsTest.reporter
    }

    private val wildcardConfiguration = divConfiguration {
        extensionHandlers = mapOf(
            "wrapper" to WrapperExtensionHandler(),
            "replacement" to ReplacementExtensionHandler(),
        )
        wildcardExtensionHandlers = mapOf("wildcard" to WrapperExtensionHandler())
        reporter = this@DivViewWithExtensionsTest.reporter
    }

    @Test
    fun `error is reported if handler not found`() = runComposeUiTest {
        reporter.failOnError = false

        setDivContent(
            configuration,
            text(
                extensions = listOf(DivExtension(id = "unknown")),
                text = constant("Hello!")
            )
        )

        assertEquals("No handler for extension: unknown", reporter.lastError)
    }

    @Test
    fun `other extensions are applied if handler not found`() = runComposeUiTest {
        reporter.failOnError = false

        setDivContent(
            configuration,
            text(
                extensions = listOf(
                    DivExtension(id = "unknown"),
                    DivExtension(
                        id = "wrapper",
                        params = jsonObject("id" to "wrapper1")
                    )
                ),
                text = constant("Hello!")
            )
        )

        onNodeWithTag("wrapper1").assertIsDisplayed()
    }

    @Test
    fun `multiple wrapper extensions are applied`() = runComposeUiTest {
        setDivContent(
            configuration,
            text(
                extensions = listOf(
                    DivExtension(
                        id = "wrapper",
                        params = jsonObject("id" to "wrapper1")
                    ),
                    DivExtension(
                        id = "wrapper",
                        params = jsonObject("id" to "wrapper2")
                    )
                ),
                text = constant("Hello!")
            )
        )

        onNodeWithTag("wrapper1").apply {
            assertIsDisplayed()
            onChild().apply {
                assert(hasTestTag("wrapper2"))
                onChild().assertTextEquals("Hello!")
            }
        }
    }

    @Test
    fun `wildcard extension wraps element without extensions`() = runComposeUiTest {
        setDivContent(wildcardConfiguration, text(text = constant("Hello!")))

        onNodeWithTag("wildcard").onChild().assertTextEquals("Hello!")
    }

    @Test
    fun `wildcard extension wraps declared extensions`() = runComposeUiTest {
        setDivContent(
            wildcardConfiguration,
            text(
                extensions = listOf(
                    DivExtension(
                        id = "wrapper",
                        params = jsonObject("id" to "wrapper1")
                    )
                ),
                text = constant("Hello!")
            )
        )

        onNodeWithTag("wildcard").onChild().apply {
            assert(hasTestTag("wrapper1"))
            onChild().assertTextEquals("Hello!")
        }
    }

    @Test
    fun `wildcard extension wraps declared extension that replaces content`() = runComposeUiTest {
        setDivContent(
            wildcardConfiguration,
            text(
                extensions = listOf(DivExtension(id = "replacement")),
                text = constant("Hello!")
            )
        )

        onNodeWithTag("wildcard").onChild().assert(hasTestTag("replacement"))
    }

    @Test
    fun `wildcard extension is applied when declared extensions are disabled`() = runComposeUiTest {
        setDivContent(
            wildcardConfiguration,
            text(
                extensions = listOf(
                    DivExtension(
                        id = "wrapper",
                        isEnabled = constant(false),
                        params = jsonObject("id" to "wrapper1")
                    )
                ),
                text = constant("Hello!")
            )
        )

        onNodeWithTag("wrapper1").assertDoesNotExist()
        onNodeWithTag("wildcard").onChild().assertTextEquals("Hello!")
    }
}

private class WrapperExtensionHandler : DivExtensionHandler {

    @Composable
    override fun Content(
        modifier: Modifier,
        environment: DivExtensionEnvironment,
        content: @Composable (modifier: Modifier) -> Unit
    ) {
        val id = environment.extension.params?.getString("id") ?: environment.extension.id
        Box(modifier = modifier.testTag(id)) {
            content(Modifier)
        }
    }
}

private class ReplacementExtensionHandler : DivExtensionHandler {

    @Composable
    override fun Content(
        modifier: Modifier,
        environment: DivExtensionEnvironment,
        content: @Composable (modifier: Modifier) -> Unit
    ) {
        Box(modifier = modifier.testTag("replacement"))
    }
}
