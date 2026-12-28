package com.yandex.div.compose.views.container

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertHeightIsEqualTo
import androidx.compose.ui.test.assertLeftPositionInRootIsEqualTo
import androidx.compose.ui.test.assertTopPositionInRootIsEqualTo
import androidx.compose.ui.test.assertWidthIsEqualTo
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.hasScrollToIndexAction
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performScrollToIndex
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import com.yandex.div.compose.ComposeTestBase
import com.yandex.div.compose.DivContext
import com.yandex.div.compose.DivView
import com.yandex.div.compose.TestReporter
import com.yandex.div.compose.createDivContext
import com.yandex.div.compose.divConfiguration
import com.yandex.div.compose.setContentWithDivContext
import com.yandex.div.compose.setDivContent
import com.yandex.div.model.Div
import com.yandex.div.model.DivContainer
import com.yandex.div.model.DivData
import com.yandex.div.model.DivGallery
import com.yandex.div.model.DivPatch
import com.yandex.div.model.DivSize
import com.yandex.div.runtime.variable.DivVariableController
import com.yandex.div.runtime.variable.Variable
import com.yandex.div.test.model.arrayExpression
import com.yandex.div.test.model.aspect
import com.yandex.div.test.model.booleanExpression
import com.yandex.div.test.model.constant
import com.yandex.div.test.model.container
import com.yandex.div.test.model.containerSeparator
import com.yandex.div.test.model.custom
import com.yandex.div.test.model.data
import com.yandex.div.test.model.fixed
import com.yandex.div.test.model.gallery
import com.yandex.div.test.model.insets
import com.yandex.div.test.model.intExpression
import com.yandex.div.test.model.itemBuilder
import com.yandex.div.test.model.jsonArray
import com.yandex.div.test.model.jsonObject
import com.yandex.div.test.model.matchParent
import com.yandex.div.test.model.prototype
import com.yandex.div.test.model.variable
import com.yandex.div.test.model.visibilityExpression
import com.yandex.div.test.model.wrapContent
import kotlinx.coroutines.runBlocking
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

@OptIn(ExperimentalTestApi::class)
class DivContainerMatchParentTest : ComposeTestBase() {
    private val size = Variable.IntegerVariable("size", 20L)
    private val visibility = Variable.StringVariable("visibility", "visible")
    private val elements = Variable.ArrayVariable(
        "elements",
        jsonArray(jsonObject("kind" to "gallery")),
    )

    private val testReporter = TestReporter()

    private val configuration = divConfiguration {
        reporter = testReporter
        variableController = DivVariableController().apply {
            declare(size)
            declare(visibility)
            declare(elements)
        }
    }

    @Test
    fun `spaced children that overflow the container keep their places instead of piling up at its end`() =
        runComposeUiTest {
            setContainerContent(
                container(
                    height = fixed(100),
                    itemSpacing = 10,
                    items = listOf(
                        verticalChild("first", matchParent(minSize = 80)),
                        verticalChild("second", matchParent(minSize = 80)),
                    ),
                )
            )

            onNodeWithTag("first").assertTopPositionInRootIsEqualTo(0.dp)
            onNodeWithTag("second").assertTopPositionInRootIsEqualTo(90.dp)
        }

    @Test
    fun `overlap match_parent child keeps its min_size in the wrap_content width its sibling defines`() =
        runComposeUiTest {
            setContainerContent(
                container(
                    id = "overlap",
                    width = wrapContent(),
                    orientation = DivContainer.Orientation.OVERLAP,
                    items = listOf(
                        fixedBox(100, 40),
                        container(
                            id = "minimum",
                            width = matchParent(minSize = 160),
                            items = listOf(fixedBox(300, 10)),
                        ),
                    ),
                )
            )

            onNodeWithTag("overlap").assertWidthIsEqualTo(160.dp)
            onNodeWithTag("minimum").assertWidthIsEqualTo(160.dp)
        }

    @Test
    fun `horizontal match_parent children keep distinct minima beside a constrained sibling`() =
        runComposeUiTest {
            setContainerContent(
                container(
                    width = fixed(120),
                    orientation = DivContainer.Orientation.HORIZONTAL,
                    items = listOf(
                        container(
                            id = "constrained",
                            width = wrapContent(constrained = true),
                            items = listOf(fixedBox(200, 20)),
                        ),
                        container(id = "larger", width = matchParent(minSize = 60)),
                        container(id = "smaller", width = matchParent(minSize = 20)),
                    ),
                )
            )

            onNodeWithTag("constrained").assertWidthIsEqualTo(40.dp)
            onNodeWithTag("larger").assertWidthIsEqualTo(60.dp)
            onNodeWithTag("smaller").assertWidthIsEqualTo(20.dp)
        }

    @Test
    fun `horizontal children share surplus by weight after applying minimum bounds`() =
        runComposeUiTest {
            setContainerContent(
                container(
                    width = fixed(120),
                    orientation = DivContainer.Orientation.HORIZONTAL,
                    items = listOf(
                        container(
                            id = "constrained",
                            width = wrapContent(constrained = true),
                            items = listOf(fixedBox(30, 20)),
                        ),
                        container(id = "larger", width = matchParent(minSize = 60)),
                        container(id = "smaller", width = matchParent(minSize = 20)),
                    ),
                )
            )

            onNodeWithTag("constrained").assertWidthIsEqualTo(30.dp)
            onNodeWithTag("larger").assertWidthIsEqualTo(60.dp)
            onNodeWithTag("smaller").assertWidthIsEqualTo(30.dp)
        }

    @Test
    fun `horizontal minimum resolves in the child scope`() = runComposeUiTest {
        setContainerContent(
            container(
                width = fixed(100),
                orientation = DivContainer.Orientation.HORIZONTAL,
                items = listOf(
                    container(
                        id = "constrained",
                        width = wrapContent(constrained = true),
                        items = listOf(fixedBox(200, 20)),
                    ),
                    container(
                        id = "minimum",
                        width = matchParent(minSize = intExpression("@{size}")),
                        variables = listOf(variable("size", 60L)),
                    ),
                ),
            )
        )

        onNodeWithTag("constrained").assertWidthIsEqualTo(40.dp)
        onNodeWithTag("minimum").assertWidthIsEqualTo(60.dp)
    }

    @Test
    fun `horizontal constrained child leaves room for the minimum and end separator`() =
        runComposeUiTest {
            setContainerContent(
                container(
                    width = fixed(100),
                    orientation = DivContainer.Orientation.HORIZONTAL,
                    separator = containerSeparator(
                        constant(10),
                        showBetween = false,
                        showAtEnd = true,
                    ),
                    items = listOf(
                        container(
                            id = "constrained",
                            width = wrapContent(constrained = true),
                            items = listOf(fixedBox(200, 20)),
                        ),
                        container(id = "minimum", width = matchParent(minSize = 40)),
                    ),
                )
            )

            onNodeWithTag("constrained").assertWidthIsEqualTo(50.dp)
            onNodeWithTag("minimum").assertWidthIsEqualTo(40.dp)
        }

    @Test
    fun `vertical constrained child leaves room for the minimum and end separator`() =
        runComposeUiTest {
            setContainerContent(
                container(
                    height = fixed(100),
                    separator = containerSeparator(
                        constant(10),
                        height = 10,
                        showBetween = false,
                        showAtEnd = true,
                    ),
                    items = listOf(
                        container(
                            id = "constrained",
                            height = wrapContent(constrained = true),
                            items = listOf(fixedBox(200, 200)),
                        ),
                        verticalChild("minimum", matchParent(minSize = 40)),
                    ),
                )
            )

            onNodeWithTag("constrained").assertHeightIsEqualTo(50.dp)
            onNodeWithTag("minimum").assertHeightIsEqualTo(40.dp)
        }

    @Test
    fun `horizontal constrained sibling yields to match_parent minimum`() = runComposeUiTest {
        setContainerContent(
            container(
                width = fixed(320),
                orientation = DivContainer.Orientation.HORIZONTAL,
                paddings = insets(start = 16, end = 16),
                itemSpacing = 4,
                items = listOf(
                    container(
                        id = "constrained",
                        width = wrapContent(constrained = true),
                        items = listOf(fixedBox(400, 20)),
                    ),
                    container(id = "minimum", width = matchParent(minSize = 90)),
                ),
            )
        )

        onNodeWithTag("constrained").assertWidthIsEqualTo(194.dp)
        onNodeWithTag("minimum").assertWidthIsEqualTo(90.dp)
    }

    @Test
    fun `vertical constrained sibling yields to match_parent minimum`() = runComposeUiTest {
        setContainerContent(
            container(
                height = fixed(120),
                paddings = insets(top = 16, bottom = 16),
                itemSpacing = 4,
                items = listOf(
                    container(
                        id = "constrained",
                        height = wrapContent(constrained = true),
                        items = listOf(fixedBox(200, 200)),
                    ),
                    verticalChild("minimum", matchParent(minSize = 40)),
                ),
            )
        )

        onNodeWithTag("constrained").assertHeightIsEqualTo(44.dp)
        onNodeWithTag("minimum").assertHeightIsEqualTo(40.dp)
    }

    @Test
    fun `constrained siblings shrink when match_parent minimum grows`() = runComposeUiTest {
        setContainerContent(
            container(
                width = fixed(100),
                items = listOf(
                    container(
                        orientation = DivContainer.Orientation.HORIZONTAL,
                        items = listOf(
                            container(
                                id = "horizontalConstrained",
                                width = wrapContent(constrained = true),
                                items = listOf(fixedBox(200, 20)),
                            ),
                            container(
                                id = "horizontalMinimum",
                                width = matchParent(minSize = intExpression("@{size}")),
                            ),
                        ),
                    ),
                    container(
                        height = fixed(100),
                        items = listOf(
                            container(
                                id = "verticalConstrained",
                                height = wrapContent(constrained = true),
                                items = listOf(fixedBox(100, 200)),
                            ),
                            verticalChild(
                                "verticalMinimum",
                                matchParent(minSize = intExpression("@{size}")),
                            ),
                        ),
                    ),
                ),
            )
        )

        size.set(70L)
        waitForIdle()

        onNodeWithTag("horizontalConstrained").assertWidthIsEqualTo(30.dp)
        onNodeWithTag("horizontalMinimum").assertWidthIsEqualTo(70.dp)
        onNodeWithTag("verticalConstrained").assertHeightIsEqualTo(30.dp)
        onNodeWithTag("verticalMinimum").assertHeightIsEqualTo(70.dp)
    }

    @Test
    fun `space a max_size leaves goes to the other match_parent children of an aspect container`() =
        runComposeUiTest {
            setContainerContent(
                container(
                    width = wrapContent(),
                    aspect = aspect(2.0),
                    items = listOf(
                        verticalChild("bounded", matchParent(maxSize = 20)),
                        verticalChild("rest", matchParent()),
                    ),
                )
            )

            onNodeWithTag("bounded").assertHeightIsEqualTo(20.dp)
            onNodeWithTag("rest").assertHeightIsEqualTo(80.dp)
        }

    @Test
    fun `space a max_size leaves goes to the other match_parent children of a fixed container`() =
        runComposeUiTest {
            setContainerContent(
                column(
                    verticalChild("bounded", matchParent(maxSize = 20)),
                    verticalChild("rest", matchParent()),
                )
            )

            onNodeWithTag("bounded").assertHeightIsEqualTo(20.dp)
            onNodeWithTag("rest").assertHeightIsEqualTo(80.dp)
        }

    @Test
    fun `min_size of a match_parent child takes space from its siblings`() = runComposeUiTest {
        setContainerContent(
            column(
                verticalChild("bounded", matchParent(minSize = 70)),
                verticalChild("rest", matchParent()),
            )
        )

        onNodeWithTag("bounded").assertHeightIsEqualTo(70.dp)
        onNodeWithTag("rest").assertHeightIsEqualTo(30.dp)
    }

    @Test
    fun `weights share the space the other children leave`() = runComposeUiTest {
        setContainerContent(
            column(
                fixedBox(200, 20),
                verticalChild("light", matchParent(weight = constant(1.0))),
                verticalChild("heavy", matchParent(weight = constant(3.0))),
            )
        )

        onNodeWithTag("light").assertHeightIsEqualTo(20.dp)
        onNodeWithTag("heavy").assertHeightIsEqualTo(60.dp)
    }

    @Test
    fun `constrained sibling keeps its content and the match_parent child takes the rest`() =
        runComposeUiTest {
            setContainerContent(
                column(
                    container(
                        id = "constrained",
                        width = fixed(200),
                        height = wrapContent(constrained = true),
                        items = listOf(fixedBox(200, 60)),
                    ),
                    verticalChild("rest", matchParent()),
                )
            )

            onNodeWithTag("constrained").assertHeightIsEqualTo(60.dp)
            onNodeWithTag("rest").assertHeightIsEqualTo(40.dp)
        }

    @Test
    fun `margins of a match_parent child stay outside its share`() = runComposeUiTest {
        setContainerContent(
            column(
                container(width = fixed(200), height = fixed(30)),
                container(
                    id = "rest",
                    width = fixed(200),
                    height = matchParent(),
                    margins = insets(top = 10, bottom = 20),
                ),
            )
        )

        onNodeWithTag("rest").assertHeightIsEqualTo(40.dp)
    }

    @Test
    fun `item_spacing is not added around the margins of a match_parent child`() =
        runComposeUiTest {
            setContainerContent(
                container(
                    width = fixed(200),
                    orientation = DivContainer.Orientation.HORIZONTAL,
                    itemSpacing = 4,
                    items = listOf(
                        fixedBox(50, 20),
                        container(
                            id = "rest",
                            width = matchParent(),
                            margins = insets(start = 10, end = 10),
                        ),
                        fixedBox(50, 20),
                    ),
                )
            )

            onNodeWithTag("rest").assertLeftPositionInRootIsEqualTo(64.dp)
            onNodeWithTag("rest").assertWidthIsEqualTo(72.dp)
        }

    @Test
    fun `margins of a match_parent child are reserved once for a constrained sibling`() =
        runComposeUiTest {
            setContainerContent(
                column(
                    container(
                        id = "rest",
                        width = fixed(200),
                        height = matchParent(),
                        margins = insets(top = 10, bottom = 10),
                    ),
                    container(
                        id = "constrained",
                        width = fixed(200),
                        height = wrapContent(constrained = true),
                        items = listOf(fixedBox(200, 100)),
                    ),
                )
            )

            onNodeWithTag("constrained").assertHeightIsEqualTo(80.dp)
            onNodeWithTag("rest").assertHeightIsEqualTo(0.dp)
        }

    @Test
    fun `min_size of one child and max_size of another hold together when they fit`() =
        runComposeUiTest {
            setContainerContent(
                column(
                    verticalChild("min", matchParent(minSize = 80)),
                    verticalChild("max", matchParent(maxSize = 40)),
                )
            )

            onNodeWithTag("min").assertHeightIsEqualTo(80.dp)
            onNodeWithTag("max").assertHeightIsEqualTo(20.dp)
        }

    @Test
    fun `rounding leaves a pixel free instead of exceeding max_size`() = runComposeUiTest {
        setContainerContent(
            column(
                verticalChild("first", matchParent(maxSize = 50)),
                verticalChild("second", matchParent(maxSize = 50)),
                height = 101,
            )
        )

        onNodeWithTag("first").assertHeightIsEqualTo(50.dp)
        onNodeWithTag("second").assertHeightIsEqualTo(50.dp)
    }

    @Test
    fun `rounding overflows by a pixel instead of shrinking below min_size`() = runComposeUiTest {
        setContainerContent(
            column(
                verticalChild("first", matchParent(minSize = 50)),
                verticalChild("second", matchParent(minSize = 51)),
            )
        )

        onNodeWithTag("first").assertHeightIsEqualTo(50.dp)
        onNodeWithTag("second").assertHeightIsEqualTo(51.dp)
    }

    @Test
    fun `unknown custom child is reported without crashing its fixed height parent`() =
        runComposeUiTest {
            testReporter.failOnError = false

            setContainerContent(
                container(
                    id = "column",
                    width = fixed(200),
                    height = fixed(100),
                    items = listOf(custom(type = "unknown", height = matchParent())),
                )
            )

            onNodeWithTag("column").assertHeightIsEqualTo(100.dp)
            assertEquals("No custom view factory for custom_type: unknown", testReporter.lastError)
        }

    @Test
    fun `sibling size change reallocates the match_parent child`() = runComposeUiTest {
        setContainerContent(
            column(
                container(width = fixed(200), height = fixed(intExpression("@{size}"))),
                verticalChild("rest", matchParent()),
            )
        )
        onNodeWithTag("rest").assertHeightIsEqualTo(80.dp)

        size.set(50L)
        waitForIdle()

        onNodeWithTag("rest").assertHeightIsEqualTo(50.dp)
    }

    @Test
    fun `gone sibling returns its space to the match_parent child`() = runComposeUiTest {
        setContainerContent(
            column(
                container(
                    width = fixed(200),
                    height = fixed(30),
                    visibility = visibilityExpression("@{visibility}"),
                ),
                verticalChild("rest", matchParent()),
            )
        )
        onNodeWithTag("rest").assertHeightIsEqualTo(70.dp)

        visibility.set("gone")
        waitForIdle()

        onNodeWithTag("rest").assertHeightIsEqualTo(100.dp)
    }

    @Test
    fun `gallery keeps its scroll position when its match_parent sibling becomes gone`() =
        runComposeUiTest {
            setContainerContent(
                column(
                    gallery(
                        id = "gallery",
                        width = fixed(200),
                        height = fixed(100),
                        orientation = constant(DivGallery.Orientation.VERTICAL),
                        items = List(10) {
                            container(id = "item$it", width = fixed(200), height = fixed(60))
                        },
                    ),
                    container(
                        width = fixed(200),
                        height = matchParent(),
                        visibility = visibilityExpression("@{visibility}"),
                    ),
                    height = 200,
                )
            )
            onNode(hasScrollToIndexAction()).performScrollToIndex(3)
            waitForIdle()

            visibility.set("gone")
            waitForIdle()

            val galleryTop = onNodeWithTag("gallery").getUnclippedBoundsInRoot().top
            assertEquals(galleryTop, onNodeWithTag("item3").getUnclippedBoundsInRoot().top)
        }

    @Test
    fun `built gallery keeps its scroll position when the data adds the first match_parent child`() =
        runComposeUiTest {
            setContainerContent(
                container(
                    width = fixed(200),
                    height = fixed(200),
                    itemBuilder = itemBuilder(
                        data = arrayExpression("@{elements}"),
                        prototypes = listOf(
                            prototype(
                                selector = booleanExpression(
                                    "@{getStringFromDict(it, 'kind') == 'gallery'}"
                                ),
                                div = gallery(
                                    id = "gallery",
                                    width = fixed(200),
                                    height = fixed(100),
                                    orientation = constant(DivGallery.Orientation.VERTICAL),
                                    items = List(10) {
                                        container(
                                            id = "item$it",
                                            width = fixed(200),
                                            height = fixed(60),
                                        )
                                    },
                                ),
                            ),
                            prototype(div = verticalChild("rest", matchParent())),
                        ),
                    ),
                )
            )
            onNode(hasScrollToIndexAction()).performScrollToIndex(3)
            waitForIdle()

            elements.set(jsonArray(jsonObject("kind" to "gallery"), jsonObject("kind" to "rest")))
            waitForIdle()

            onNodeWithTag("rest").assertHeightIsEqualTo(100.dp)
            val galleryTop = onNodeWithTag("gallery").getUnclippedBoundsInRoot().top
            assertEquals(galleryTop, onNodeWithTag("item3").getUnclippedBoundsInRoot().top)
        }

    @Test
    fun `constrained sibling of a match_parent minimum keeps its content in an unbounded row`() =
        runComposeUiTest {
            setContainerContent(
                container(
                    width = wrapContent(),
                    orientation = DivContainer.Orientation.HORIZONTAL,
                    items = listOf(
                        container(
                            width = matchParent(),
                            orientation = DivContainer.Orientation.HORIZONTAL,
                            items = listOf(
                                container(
                                    id = "constrained",
                                    width = wrapContent(constrained = true),
                                    items = listOf(fixedBox(400, 20)),
                                ),
                                container(width = matchParent(minSize = 90)),
                            ),
                        ),
                    ),
                )
            )

            onNodeWithTag("constrained").assertWidthIsEqualTo(400.dp)
        }

    @Test
    fun `weighted gallery keeps its scroll when its constrained sibling becomes gone`() =
        runComposeUiTest {
            setContainerContent(
                container(
                    width = fixed(400),
                    height = fixed(100),
                    orientation = DivContainer.Orientation.HORIZONTAL,
                    items = listOf(
                        container(
                            width = wrapContent(constrained = true),
                            visibility = visibilityExpression("@{visibility}"),
                            items = listOf(fixedBox(300, 20)),
                        ),
                        gallery(
                            id = "gallery",
                            width = matchParent(minSize = 40),
                            height = fixed(100),
                            items = List(10) {
                                container(id = "item$it", width = fixed(60), height = fixed(100))
                            },
                        ),
                    ),
                )
            )
            onNodeWithTag("gallery").assertWidthIsEqualTo(100.dp)
            onNode(hasScrollToIndexAction()).performScrollToIndex(3)
            waitForIdle()

            visibility.set("gone")
            waitForIdle()

            onNodeWithTag("gallery").assertWidthIsEqualTo(400.dp)
            val galleryLeft = onNodeWithTag("gallery").getUnclippedBoundsInRoot().left
            assertEquals(galleryLeft, onNodeWithTag("item3").getUnclippedBoundsInRoot().left)
        }

    @Test
    fun `gallery keeps its scroll when a patch adds a sibling minimum`() = runComposeUiTest {
        val card = data(horizontalGalleryWithMinimum(minimum = null))
        val divContext = createDivContext(configuration)
        setDivContent(divContext, card)
        onNodeWithTag("minimum").assertWidthIsEqualTo(0.dp)
        onNode(hasScrollToIndexAction()).performScrollToIndex(3)
        waitForIdle()
        val galleryLeft = onNodeWithTag("gallery").getUnclippedBoundsInRoot().left

        patchMinimum(divContext, card, container(id = "minimum", width = matchParent(minSize = 40)))

        onNodeWithTag("minimum").assertWidthIsEqualTo(40.dp)
        assertEquals(galleryLeft, onNodeWithTag("item3").getUnclippedBoundsInRoot().left)
    }

    @Test
    fun `gallery keeps its scroll when a patch removes a sibling minimum`() = runComposeUiTest {
        val card = data(horizontalGalleryWithMinimum(minimum = 40))
        val divContext = createDivContext(configuration)
        setDivContent(divContext, card)
        onNodeWithTag("minimum").assertWidthIsEqualTo(40.dp)
        onNode(hasScrollToIndexAction()).performScrollToIndex(3)
        waitForIdle()
        val galleryLeft = onNodeWithTag("gallery").getUnclippedBoundsInRoot().left

        patchMinimum(divContext, card, container(id = "minimum", width = matchParent()))

        onNodeWithTag("minimum").assertWidthIsEqualTo(0.dp)
        assertEquals(galleryLeft, onNodeWithTag("item3").getUnclippedBoundsInRoot().left)
    }

    @Test
    fun `minimum sizes account for separately rounded margins`() = runComposeUiTest {
        val card = data(container(
            width = fixed(100),
            items = listOf(
                container(
                    height = fixed(20),
                    orientation = DivContainer.Orientation.HORIZONTAL,
                    items = listOf(
                        container(
                            id = "horizontalConstrained",
                            width = wrapContent(constrained = true),
                            items = listOf(fixedBox(200, 20)),
                        ),
                        container(
                            id = "horizontalMinimum",
                            width = matchParent(minSize = 40),
                            margins = insets(start = 1, end = 1),
                        ),
                    ),
                ),
                container(
                    height = fixed(100),
                    items = listOf(
                        container(
                            id = "verticalConstrained",
                            height = wrapContent(constrained = true),
                            items = listOf(fixedBox(100, 200)),
                        ),
                        container(
                            id = "verticalMinimum",
                            height = matchParent(minSize = 40),
                            margins = insets(top = 1, bottom = 1),
                        ),
                    ),
                ),
            ),
        ))
        setContentWithDivContext(configuration) {
            CompositionLocalProvider(LocalDensity provides Density(1.5f)) { DivView(card) }
        }

        assertEquals(60, onNodeWithTag("horizontalMinimum").fetchSemanticsNode().size.width)
        assertEquals(86, onNodeWithTag("horizontalConstrained").fetchSemanticsNode().size.width)
        assertEquals(60, onNodeWithTag("verticalMinimum").fetchSemanticsNode().size.height)
        assertEquals(86, onNodeWithTag("verticalConstrained").fetchSemanticsNode().size.height)
    }

    private fun horizontalGalleryWithMinimum(minimum: Int?): Div = container(
        width = fixed(400),
        height = fixed(100),
        orientation = DivContainer.Orientation.HORIZONTAL,
        items = listOf(
            gallery(
                id = "gallery",
                width = fixed(200),
                height = fixed(100),
                items = List(10) {
                    container(id = "item$it", width = fixed(60), height = fixed(100))
                },
            ),
            container(
                width = wrapContent(constrained = true),
                items = listOf(fixedBox(300, 20)),
            ),
            container(id = "minimum", width = matchParent(minSize = minimum)),
        ),
    )

    private fun ComposeUiTest.patchMinimum(
        divContext: DivContext,
        card: DivData,
        replacement: Div,
    ) {
        runOnIdle {
            assertTrue(runBlocking {
                divContext.patcher.applyPatch(card, DivPatch(
                    changes = listOf(DivPatch.Change("minimum", listOf(replacement))),
                ))
            })
        }
        waitForIdle()
    }

    private fun ComposeUiTest.setContainerContent(content: Div) {
        setDivContent(configuration, content)
    }

    private fun column(vararg items: Div, height: Int = 100): Div =
        container(width = fixed(200), height = fixed(height), items = items.toList())

    private fun verticalChild(id: String, height: DivSize): Div =
        container(id = id, width = fixed(200), height = height)

    private fun fixedBox(width: Int, height: Int): Div =
        container(width = fixed(width), height = fixed(height))
}
