package com.yandex.div.compose.views.text

import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.v2.runComposeUiTest
import com.yandex.div.compose.ComposeTestBase
import com.yandex.div.compose.TestReporter
import com.yandex.div.compose.createDivContext
import com.yandex.div.compose.divConfiguration
import com.yandex.div.compose.setDivContent
import com.yandex.div.core.type.Color
import com.yandex.div.model.Div
import com.yandex.div.model.expression.Expression.Companion.constant
import com.yandex.div.test.model.container
import com.yandex.div.test.model.data
import com.yandex.div.test.model.text
import kotlin.test.Test
import kotlin.test.assertEquals

@OptIn(ExperimentalTestApi::class)
class DivTextFontMeasurementTest : ComposeTestBase() {
    private val configuration = divConfiguration {
        reporter = TestReporter()
    }

    private val divContext = createDivContext(configuration)
    private val cache = divContext.component.lineMetricsCache

    @Test
    fun `texts that differ only in color share a single measurement`() = runComposeUiTest {
        setContainerContent(
            (0 until 10).map { index ->
                text(
                    fontSize = 13,
                    lineHeight = 16,
                    text = constant("Sample"),
                    textColor = Color.create(0xFF000000.toInt() + index),
                )
            }
        )

        assertEquals(1, cache.size)
    }

    @Test
    fun `texts with different font sizes are measured separately`() = runComposeUiTest {
        setContainerContent(
            listOf(
                text(fontSize = 13, lineHeight = 16, text = constant("Sample")),
                text(fontSize = 13, lineHeight = 16, text = constant("Sample")),
                text(fontSize = 18, lineHeight = 22, text = constant("Sample")),
                text(fontSize = 18, lineHeight = 22, text = constant("Sample")),
            )
        )

        assertEquals(2, cache.size)
    }

    @Test
    fun `text without line height is not measured`() = runComposeUiTest {
        setContainerContent(listOf(text(fontSize = 13, text = constant("Sample"))))

        assertEquals(0, cache.size)
    }

    @Test
    fun `non positive line height is not measured`() = runComposeUiTest {
        setContainerContent(listOf(text(fontSize = 13, lineHeight = 0, text = constant("Sample"))))

        assertEquals(0, cache.size)
    }

    private fun ComposeUiTest.setContainerContent(items: List<Div>) {
        setDivContent(divContext, data(container(items = items)))
        waitForIdle()
    }
}
