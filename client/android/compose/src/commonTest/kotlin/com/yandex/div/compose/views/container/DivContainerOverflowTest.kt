package com.yandex.div.compose.views.container

import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertTopPositionInRootIsEqualTo
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.unit.dp
import com.yandex.div.compose.ComposeTestBase
import com.yandex.div.compose.TestReporter
import com.yandex.div.compose.divConfiguration
import com.yandex.div.compose.setDivContent
import com.yandex.div.model.Div
import com.yandex.div.model.DivContainer
import com.yandex.div.model.DivContentAlignmentVertical
import com.yandex.div.test.model.constant
import com.yandex.div.test.model.fixed
import com.yandex.div.test.model.insets
import com.yandex.div.test.model.text
import com.yandex.div.test.model.wrapContent
import kotlin.test.Test

@OptIn(ExperimentalTestApi::class)
class DivContainerOverflowTest : ComposeTestBase() {
    private val configuration = divConfiguration {
        reporter = TestReporter()
    }

    @Test
    fun `baseline row taller than the container starts at the top padding`() = runComposeUiTest {
        val container = DivContainer(
            contentAlignmentVertical = constant(DivContentAlignmentVertical.BASELINE),
            height = fixed(100),
            orientation = constant(DivContainer.Orientation.HORIZONTAL),
            paddings = insets(top = 20),
            items = listOf(
                baselineText("lowered", topMargin = 60),
                baselineText("raised", topMargin = 0),
            ),
        )
        setDivContent(configuration, Div.Container(container))

        // The baselines match, so the row is 140 dp tall and "raised" starts 60 dp below its top.
        onNodeWithTag("raised").assertTopPositionInRootIsEqualTo(80.dp)
    }

    private fun baselineText(id: String, topMargin: Int): Div = text(
        id = id,
        text = constant("Text"),
        width = wrapContent(),
        height = fixed(80),
        margins = insets(top = topMargin),
    )
}
