package com.yandex.div.compose.views.container

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertHeightIsEqualTo
import androidx.compose.ui.test.assertWidthIsEqualTo
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.unit.dp
import com.yandex.div.compose.ComposeTestBase
import com.yandex.div.compose.TestReporter
import com.yandex.div.compose.custom.DivCustomEnvironment
import com.yandex.div.compose.custom.DivCustomViewFactory
import com.yandex.div.compose.divConfiguration
import com.yandex.div.compose.setDivContent
import com.yandex.div.model.Div
import com.yandex.div.model.DivContainer
import com.yandex.div.model.DivSize
import com.yandex.div.test.model.container
import com.yandex.div.test.model.custom
import com.yandex.div.test.model.fixed
import com.yandex.div.test.model.gallery
import com.yandex.div.test.model.intExpression
import com.yandex.div.test.model.matchParent
import com.yandex.div.test.model.variable
import com.yandex.div.test.model.wrapContent
import kotlin.test.Test

@OptIn(ExperimentalTestApi::class)
class DivContainerOverlapTest : ComposeTestBase() {
    private val configuration = divConfiguration {
        customViewFactories = mapOf("constrained_box" to ConstrainedBoxFactory())
        reporter = TestReporter()
    }

    @Test
    fun `custom child built on BoxWithConstraints defines the wrap_content width`() =
        runComposeUiTest {
            setDivContent(
                configuration,
                overlap(
                    width = wrapContent(),
                    items = listOf(
                        custom(
                            type = "constrained_box",
                            width = wrapContent(),
                            height = wrapContent(),
                        ),
                        container(id = "fill", width = matchParent(), height = fixed(10)),
                    ),
                )
            )

            onNodeWithTag("overlap").assertWidthIsEqualTo(120.dp)
            onNodeWithTag("fill").assertWidthIsEqualTo(120.dp)
        }

    @Test
    fun `gallery child defines the wrap_content height next to a match_parent sibling`() =
        runComposeUiTest {
            setDivContent(
                configuration,
                overlap(
                    width = fixed(200),
                    height = wrapContent(),
                    items = listOf(
                        gallery(height = wrapContent(), items = listOf(fixedBox(50, 40))),
                        container(id = "fill", width = fixed(10), height = matchParent()),
                    ),
                )
            )

            onNodeWithTag("overlap").assertHeightIsEqualTo(40.dp)
            onNodeWithTag("fill").assertHeightIsEqualTo(40.dp)
        }

    @Test
    fun `min_size of a match_parent child is resolved with the variables of the child`() =
        runComposeUiTest {
            setDivContent(
                configuration,
                container(
                    id = "overlap",
                    width = wrapContent(),
                    orientation = DivContainer.Orientation.OVERLAP,
                    variables = listOf(variable("size", 40L)),
                    items = listOf(
                        fixedBox(100, 40),
                        container(
                            id = "minimum",
                            width = matchParent(minSize = intExpression("@{size}")),
                            variables = listOf(variable("size", 160L)),
                        ),
                    ),
                )
            )

            onNodeWithTag("overlap").assertWidthIsEqualTo(160.dp)
            onNodeWithTag("minimum").assertWidthIsEqualTo(160.dp)
        }

    @Test
    fun `match_parent child defines the wrap_content width when its sibling has no width`() =
        runComposeUiTest {
            setDivContent(
                configuration,
                overlap(
                    width = wrapContent(),
                    height = fixed(50),
                    items = listOf(
                        container(width = fixed(0), height = fixed(10)),
                        container(
                            id = "fill",
                            width = matchParent(),
                            items = listOf(fixedBox(120, 10)),
                        ),
                    ),
                )
            )

            onNodeWithTag("overlap").assertWidthIsEqualTo(120.dp)
            onNodeWithTag("fill").assertWidthIsEqualTo(120.dp)
        }

    private fun overlap(width: DivSize, height: DivSize = wrapContent(), items: List<Div>): Div =
        container(
            id = "overlap",
            width = width,
            height = height,
            orientation = DivContainer.Orientation.OVERLAP,
            items = items,
        )

    private fun fixedBox(width: Int, height: Int): Div =
        container(width = fixed(width), height = fixed(height))
}

/** A custom element whose content cannot answer intrinsic size queries. */
private class ConstrainedBoxFactory : DivCustomViewFactory {
    @Composable
    override fun Content(modifier: Modifier, environment: DivCustomEnvironment) {
        BoxWithConstraints(modifier) {
            Box(Modifier.size(width = minOf(maxWidth, 120.dp), height = 30.dp))
        }
    }
}
