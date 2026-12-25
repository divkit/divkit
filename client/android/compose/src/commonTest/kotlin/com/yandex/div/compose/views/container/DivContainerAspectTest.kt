package com.yandex.div.compose.views.container

import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertHeightIsEqualTo
import androidx.compose.ui.test.assertWidthIsEqualTo
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.hasScrollToIndexAction
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performScrollToIndex
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.unit.dp
import com.yandex.div.compose.ComposeTestBase
import com.yandex.div.compose.TestReporter
import com.yandex.div.compose.divConfiguration
import com.yandex.div.compose.setDivContent
import com.yandex.div.model.Div
import com.yandex.div.model.DivContainer
import com.yandex.div.model.DivGallery
import com.yandex.div.model.DivVisibility
import com.yandex.div.runtime.variable.DivVariableController
import com.yandex.div.runtime.variable.Variable
import com.yandex.div.test.model.aspect
import com.yandex.div.test.model.constant
import com.yandex.div.test.model.container
import com.yandex.div.test.model.doubleExpression
import com.yandex.div.test.model.fixed
import com.yandex.div.test.model.gallery
import com.yandex.div.test.model.matchParent
import com.yandex.div.test.model.tabItem
import com.yandex.div.test.model.tabs
import com.yandex.div.test.model.wrapContent
import kotlin.test.Test
import kotlin.test.assertEquals

@OptIn(ExperimentalTestApi::class)
class DivContainerAspectTest : ComposeTestBase() {
    private val ratio = Variable.DoubleVariable("ratio", 2.0)
    private val invalidRatio = Variable.DoubleVariable("invalid_ratio", 0.0)

    private val configuration = divConfiguration {
        reporter = TestReporter()
        variableController = DivVariableController().apply {
            declare(ratio)
            declare(invalidRatio)
        }
    }

    @Test
    fun `wrap_content width is the content width and the height follows the ratio`() =
        runComposeUiTest {
            setDivContent(
                configuration,
                container(
                    id = "aspect",
                    width = wrapContent(),
                    aspect = aspect(2.0),
                    items = listOf(fixedBox(200, 40), fixedBox(150, 60)),
                )
            )

            onNodeWithTag("aspect").assertWidthIsEqualTo(200.dp)
            onNodeWithTag("aspect").assertHeightIsEqualTo(100.dp)
        }

    @Test
    fun `match_parent children define the wrap_content width and share the height it gives`() =
        runComposeUiTest {
            setDivContent(
                configuration,
                container(
                    id = "aspect",
                    width = wrapContent(),
                    aspect = aspect(2.0),
                    items = listOf(
                        filling("first", fixedBox(120, 10)),
                        filling("second", fixedBox(80, 10)),
                    ),
                )
            )

            onNodeWithTag("aspect").assertWidthIsEqualTo(120.dp)
            onNodeWithTag("aspect").assertHeightIsEqualTo(60.dp)
            onNodeWithTag("first").assertHeightIsEqualTo(30.dp)
            onNodeWithTag("second").assertHeightIsEqualTo(30.dp)
        }

    @Test
    fun `match_parent child takes the height its siblings leave`() = runComposeUiTest {
        setDivContent(
            configuration,
            container(
                width = wrapContent(),
                aspect = aspect(2.0),
                items = listOf(
                    fixedBox(300, 40),
                    container(id = "stretched", width = fixed(300), height = matchParent()),
                    fixedBox(150, 60),
                ),
            )
        )

        onNodeWithTag("stretched").assertHeightIsEqualTo(50.dp)
    }

    @Test
    fun `constrained child shrinks to the height its siblings leave`() = runComposeUiTest {
        setDivContent(
            configuration,
            container(
                width = wrapContent(),
                aspect = aspect(2.0),
                items = listOf(
                    fixedBox(200, 40),
                    container(
                        id = "shrunk",
                        width = fixed(200),
                        height = wrapContent(constrained = true),
                        items = listOf(fixedBox(200, 50)),
                    ),
                    fixedBox(150, 30),
                ),
            )
        )

        onNodeWithTag("shrunk").assertHeightIsEqualTo(30.dp)
    }

    @Test
    fun `match_parent child keeps its max_size below its share`() = runComposeUiTest {
        setDivContent(
            configuration,
            container(
                width = wrapContent(),
                aspect = aspect(2.0),
                items = listOf(
                    fixedBox(200, 20),
                    container(
                        id = "bounded",
                        width = fixed(200),
                        height = matchParent(maxSize = 30),
                    ),
                ),
            )
        )

        onNodeWithTag("bounded").assertHeightIsEqualTo(30.dp)
    }

    @Test
    fun `overlap match_parent child does not define the wrap_content width`() = runComposeUiTest {
        setDivContent(
            configuration,
            container(
                id = "aspect",
                width = wrapContent(),
                aspect = aspect(2.0),
                orientation = DivContainer.Orientation.OVERLAP,
                items = listOf(
                    fixedBox(100, 40),
                    container(width = matchParent(), items = listOf(fixedBox(300, 10))),
                ),
            )
        )

        onNodeWithTag("aspect").assertWidthIsEqualTo(100.dp)
    }

    @Test
    fun `overlap match_parent child defines the wrap_content width when its sibling is gone`() =
        runComposeUiTest {
            setDivContent(
                configuration,
                container(
                    id = "aspect",
                    width = wrapContent(),
                    aspect = aspect(2.0),
                    orientation = DivContainer.Orientation.OVERLAP,
                    items = listOf(
                        container(
                            width = fixed(100),
                            height = fixed(40),
                            visibility = constant(DivVisibility.GONE),
                        ),
                        container(width = matchParent(), items = listOf(fixedBox(300, 10))),
                    ),
                )
            )

            onNodeWithTag("aspect").assertWidthIsEqualTo(300.dp)
        }

    @Test
    fun `tabs child is measured without intrinsic queries`() = runComposeUiTest {
        setDivContent(
            configuration,
            container(
                id = "aspect",
                width = wrapContent(),
                aspect = aspect(2.0),
                items = listOf(
                    tabs(
                        width = wrapContent(),
                        items = listOf(tabItem(title = "Tab", div = fixedBox(120, 40))),
                    ),
                ),
            )
        )

        onNodeWithTag("aspect").assertWidthIsEqualTo(120.dp)
        onNodeWithTag("aspect").assertHeightIsEqualTo(60.dp)
    }

    @Test
    fun `overlap match_parent child does not define the wrap_content width next to an aspect sibling`() =
        runComposeUiTest {
            setDivContent(
                configuration,
                container(
                    id = "aspect",
                    width = wrapContent(),
                    aspect = aspect(2.0),
                    orientation = DivContainer.Orientation.OVERLAP,
                    items = listOf(
                        container(width = fixed(100), aspect = aspect(1.0)),
                        container(width = matchParent(), items = listOf(fixedBox(300, 10))),
                    ),
                )
            )

            onNodeWithTag("aspect").assertWidthIsEqualTo(100.dp)
        }

    @Test
    fun `ratio change resizes the container`() = runComposeUiTest {
        setDivContent(
            configuration,
            container(
                id = "aspect",
                width = wrapContent(),
                aspect = aspect(doubleExpression("@{ratio}")),
                items = listOf(fixedBox(200, 40)),
            )
        )

        ratio.set(4.0)
        waitForIdle()

        onNodeWithTag("aspect").assertHeightIsEqualTo(50.dp)
    }

    @Test
    fun `vertical gallery keeps its scroll position when the ratio changes`() = runComposeUiTest {
        setDivContent(configuration, galleryInAspectContainer())
        onNode(hasScrollToIndexAction()).performScrollToIndex(3)
        waitForIdle()

        ratio.set(4.0)
        waitForIdle()

        assertItemAtGalleryTop("item3")
    }

    @Test
    fun `vertical gallery with default_item keeps the user scroll position when the ratio changes`() =
        runComposeUiTest {
            setDivContent(configuration, galleryInAspectContainer(defaultItem = 1))
            waitForIdle()
            assertItemAtGalleryTop("item1")
            onNode(hasScrollToIndexAction()).performScrollToIndex(0)
            waitForIdle()

            ratio.set(1.0)
            waitForIdle()

            assertItemAtGalleryTop("item0")
        }

    @Test
    fun `multi-column gallery with default_item keeps the user scroll position when the ratio changes`() =
        runComposeUiTest {
            setDivContent(configuration, galleryInAspectContainer(defaultItem = 6, columnCount = 2))
            waitForIdle()
            assertItemAtGalleryTop("item6")
            onNode(hasScrollToIndexAction()).performScrollToIndex(0)
            waitForIdle()

            ratio.set(1.0)
            waitForIdle()

            assertItemAtGalleryTop("item0")
        }

    @Test
    fun `non-positive ratio lays the container out without aspect until the ratio turns valid`() =
        runComposeUiTest {
            setDivContent(
                configuration,
                container(
                    id = "aspect",
                    width = wrapContent(),
                    aspect = aspect(doubleExpression("@{invalid_ratio}")),
                    items = listOf(
                        fixedBox(200, 40),
                        container(
                            id = "child",
                            width = fixed(200),
                            height = matchParent(),
                            items = listOf(fixedBox(200, 30)),
                        ),
                    ),
                )
            )

            onNodeWithTag("aspect").assertHeightIsEqualTo(70.dp)
            onNodeWithTag("child").assertHeightIsEqualTo(30.dp)

            invalidRatio.set(2.0)
            waitForIdle()

            onNodeWithTag("aspect").assertHeightIsEqualTo(100.dp)
            onNodeWithTag("child").assertHeightIsEqualTo(60.dp)
        }

    @Test
    fun `aspect container defines the height of a match_parent sibling in a row`() =
        runComposeUiTest {
            setDivContent(
                configuration,
                container(
                    width = wrapContent(),
                    orientation = DivContainer.Orientation.HORIZONTAL,
                    items = listOf(
                        container(
                            width = wrapContent(),
                            aspect = aspect(2.0),
                            items = listOf(fixedBox(200, 40)),
                        ),
                        container(id = "sibling", width = fixed(50), height = matchParent()),
                    ),
                )
            )

            onNodeWithTag("sibling").assertHeightIsEqualTo(100.dp)
        }

    @Test
    fun `aspect container with min_size width defines the height of a match_parent sibling in a row`() =
        runComposeUiTest {
            setDivContent(
                configuration,
                container(
                    width = wrapContent(),
                    orientation = DivContainer.Orientation.HORIZONTAL,
                    items = listOf(
                        container(
                            id = "aspect",
                            width = wrapContent(minSize = 200),
                            aspect = aspect(2.0),
                            items = listOf(fixedBox(100, 20)),
                        ),
                        container(id = "sibling", width = fixed(50), height = matchParent()),
                    ),
                )
            )

            onNodeWithTag("aspect").assertHeightIsEqualTo(100.dp)
            onNodeWithTag("sibling").assertHeightIsEqualTo(100.dp)
        }

    @Test
    fun `nested aspect container wraps its own content`() = runComposeUiTest {
        setDivContent(
            configuration,
            container(
                id = "outer",
                width = wrapContent(),
                aspect = aspect(2.0),
                items = listOf(
                    container(
                        id = "inner",
                        width = wrapContent(),
                        aspect = aspect(4.0),
                        items = listOf(fixedBox(100, 10)),
                    ),
                ),
            )
        )

        onNodeWithTag("outer").assertHeightIsEqualTo(50.dp)
        onNodeWithTag("inner").assertHeightIsEqualTo(25.dp)
    }

    private fun galleryInAspectContainer(defaultItem: Long = 0, columnCount: Int = 1): Div =
        container(
            width = wrapContent(),
            orientation = DivContainer.Orientation.HORIZONTAL,
            aspect = aspect(doubleExpression("@{ratio}")),
            items = listOf(
                gallery(
                    id = "gallery",
                    width = fixed(200),
                    height = matchParent(),
                    orientation = constant(DivGallery.Orientation.VERTICAL),
                    columnCount = columnCount,
                    defaultItem = constant(defaultItem),
                    items = List(10) {
                        container(id = "item$it", width = fixed(200), height = fixed(60))
                    },
                ),
            ),
        )

    private fun ComposeUiTest.assertItemAtGalleryTop(tag: String) {
        val galleryTop = onNodeWithTag("gallery").getUnclippedBoundsInRoot().top
        assertEquals(galleryTop, onNodeWithTag(tag).getUnclippedBoundsInRoot().top)
    }


    private fun fixedBox(width: Int, height: Int): Div =
        container(width = fixed(width), height = fixed(height))

    private fun filling(id: String, content: Div): Div =
        container(id = id, width = matchParent(), height = matchParent(), items = listOf(content))
}
