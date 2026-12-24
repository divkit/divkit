package com.yandex.div.compose.views.modifiers

import android.annotation.SuppressLint
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.yandex.div.compose.DivContext
import com.yandex.div.compose.LocalDivContext
import com.yandex.div.compose.TestImageLoaderConfiguration
import com.yandex.div.compose.TestReporter
import com.yandex.div.compose.actions.observedActions
import com.yandex.div.compose.context.LocalDivViewContext
import com.yandex.div.compose.di.LocalComponent
import com.yandex.div.compose.divConfiguration
import com.yandex.div.compose.expressions.observedValue
import com.yandex.div.compose.getViewContext
import com.yandex.div.compose.state.WithRootStatePath
import com.yandex.div.compose.utils.observeInsets
import com.yandex.div.compose.views.DivBlockLayoutParams
import com.yandex.div.model.Div
import com.yandex.div.model.DivAccessibility
import com.yandex.div.model.DivLayoutProvider
import com.yandex.div.model.DivTransform
import com.yandex.div.runtime.variable.Variable
import com.yandex.div.test.model.accessibility
import com.yandex.div.test.model.action
import com.yandex.div.test.model.blurFilter
import com.yandex.div.test.model.color
import com.yandex.div.test.model.constant
import com.yandex.div.test.model.container
import com.yandex.div.test.model.data
import com.yandex.div.test.model.disappearAction
import com.yandex.div.test.model.fixedPivot
import com.yandex.div.test.model.imageBackground
import com.yandex.div.test.model.insets
import com.yandex.div.test.model.linearGradientBackground
import com.yandex.div.test.model.ninePatchBackground
import com.yandex.div.test.model.radialGradientBackground
import com.yandex.div.test.model.solidBackground
import com.yandex.div.test.model.text
import com.yandex.div.test.model.visibilityAction
import org.junit.Rule
import org.junit.runner.RunWith
import kotlin.test.Test
import kotlin.test.assertEquals

/**
 * For optimal performance, we need to make sure that on recomposition equal modifiers are created
 * if the data does not change.
 */
@RunWith(AndroidJUnit4::class)
class ModifierEqualityTest {

    @get:Rule
    val composeRule = createComposeRule()

    private val configuration = divConfiguration {
        imageLoaderConfiguration = TestImageLoaderConfiguration()
        reporter = TestReporter()
    }

    @Test
    fun simple() {
        assertModifiersEqual(
            text(text = "Simple element")
        )
    }

    @Test
    fun paddings() {
        assertModifiersEqual(
            text(
                text = "Element with paddings",
                paddings = insets(
                    start = 10,
                    end = 10,
                    top = 20
                )
            )
        )
    }

    @Test
    fun margins() {
        assertModifiersEqual(
            text(
                text = "Element with margins",
                margins = insets(
                    start = 10,
                    end = 10,
                    top = 20
                )
            )
        )
    }

    @Test
    fun actions() {
        assertModifiersEqual(
            text(
                text = "Element with action",
                action = action(url = "test://")
            )
        )
    }

    @Test
    fun `visibility actions`() {
        assertModifiersEqual(
            text(
                text = "Element with action",
                visibilityActions = listOf(visibilityAction(url = "test://"))
            )
        )
    }

    @Test
    fun `disappear actions`() {
        assertModifiersEqual(
            text(
                text = "Element with action",
                disappearActions = listOf(disappearAction(url = "test://"))
            )
        )
    }

    @Test
    fun `accessibility description`() {
        assertModifiersEqual(
            text(
                text = "Element with accessibility",
                accessibility = accessibility(
                    description = "Description",
                    type = DivAccessibility.Type.HEADER
                )
            )
        )
    }

    @Test
    fun transform() {
        assertModifiersEqual(
            text(
                text = "Element with transform",
                transform = DivTransform(
                    rotation = constant(45.0),
                    pivotX = fixedPivot(100)
                )
            )
        )
    }

    @Test
    fun `solid background`() {
        assertModifiersEqual(
            container(
                backgrounds = listOf(
                    solidBackground(color = color(0xFFAABBCC))
                )
            )
        )
    }

    @Test
    fun `image background`() {
        assertModifiersEqual(
            container(
                backgrounds = listOf(
                    imageBackground(
                        filters = listOf(blurFilter(radius = 12)),
                        imageUrl = "test://"
                    )
                )
            )
        )
    }

    @Test
    fun `nine patch background`() {
        assertModifiersEqual(
            container(
                backgrounds = listOf(
                    ninePatchBackground(imageUrl = "test://")
                )
            )
        )
    }

    @Test
    fun `linear gradient background`() {
        assertModifiersEqual(
            container(
                backgrounds = listOf(
                    linearGradientBackground(
                        colors = listOf(color(0xFFAABBCC), color(0xFFBBCCDD))
                    )
                )
            )
        )
    }

    @Test
    fun `radial gradient background`() {
        assertModifiersEqual(
            container(
                backgrounds = listOf(
                    radialGradientBackground(
                        colors = listOf(color(0xFFAABBCC), color(0xFFBBCCDD))
                    )
                )
            )
        )
    }

    @Test
    fun `layout provider`() {
        configuration.variableController.declare(
            Variable.IntegerVariable("width", 0),
            Variable.IntegerVariable("height", 0)
        )

        assertModifiersEqual(
            text(
                text = constant("Element with layout provider"),
                layoutProvider = DivLayoutProvider(
                    widthVariableName = "width",
                    heightVariableName = "height",
                )
            )
        )
    }

    private fun assertModifiersEqual(div: Div) {
        var counter by mutableStateOf(0)
        var initialModifier: Modifier? = null
        var modifierOnRecomposition: Modifier? = null

        composeRule.setContent {
            val divContext = DivContext(
                baseContext = LocalContext.current,
                configuration = configuration
            )
            val viewContext = divContext.getViewContext(data(content = div))
            CompositionLocalProvider(
                LocalDivContext provides divContext,
                LocalDivViewContext provides viewContext,
                LocalComponent provides viewContext.rootLocalComponent
            ) {
                WithRootStatePath(0) {
                    val modifier = div.modifier()
                    if (counter == 0) {
                        initialModifier = modifier
                    } else {
                        modifierOnRecomposition = modifier
                    }
                }
            }
        }

        counter++
        composeRule.waitForIdle()

        assertEquals(initialModifier, modifierOnRecomposition)
    }

    @Composable
    @SuppressLint("ModifierFactoryExtensionFunction")
    private fun Div.modifier(): Modifier {
        return Modifier.apply(
            div = this,
            layoutParams = DivBlockLayoutParams(),
            actions = observedActions(),
            margins = value().margins?.observeInsets(),
            visibility = value().visibility.observedValue(),
            focusState = rememberFocusState(value()),
        )
    }
}
