package com.yandex.div.compose.images

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import coil3.transform.Transformation
import com.yandex.div.compose.di.LocalComponent
import com.yandex.div.compose.divConfiguration
import com.yandex.div.compose.images.transformations.TransformationFactory
import com.yandex.div.compose.mockLocalComponent
import com.yandex.div.compose.setContentWithDivContext
import com.yandex.div.test.model.rtlMirrorFilter
import org.junit.Rule
import org.junit.runner.RunWith
import org.mockito.kotlin.any
import org.mockito.kotlin.doReturn
import org.mockito.kotlin.eq
import org.mockito.kotlin.mock
import org.robolectric.annotation.Config
import kotlin.test.Test
import kotlin.test.assertEquals

@RunWith(AndroidJUnit4::class)
class ImageFiltersTest {

    @get:Rule
    val composeRule = createComposeRule()

    private val blurTransformation = mock<Transformation>()
    private val transformationFactory = mock<TransformationFactory> {
        on { createBlur(eq(12), any()) } doReturn blurTransformation
    }

    @Test
    fun `mirror follows the layout direction`() {
        var layoutDirection by mutableStateOf(LayoutDirection.Ltr)
        var filters = ImageFilters.None

        setContent(layoutDirection = { layoutDirection }) {
            filters = listOf(rtlMirrorFilter()).observedImageFilters()
        }

        composeRule.runOnIdle {
            assertEquals(ImageFilters.None, filters)
            layoutDirection = LayoutDirection.Rtl
        }
        composeRule.runOnIdle {
            assertEquals(ImageFilters(mirror = true), filters)
            layoutDirection = LayoutDirection.Ltr
        }
        composeRule.runOnIdle {
            assertEquals(ImageFilters.None, filters)
        }
    }

    @Test
    @Config(sdk = [30])
    fun `blur falls back to a transformation below Android 12`() {
        assertEquals(listOf(blurTransformation), observedFallbackTransformations())
    }

    @Test
    @Config(sdk = [31])
    fun `blur needs no transformation since Android 12`() {
        assertEquals(emptyList(), observedFallbackTransformations())
    }

    private fun observedFallbackTransformations(): List<Transformation> {
        var transformations = emptyList<Transformation>()
        setContent {
            transformations = ImageFilters(blurRadius = 12.dp).observedFallbackTransformations()
        }
        return composeRule.runOnIdle { transformations }
    }

    private fun setContent(
        layoutDirection: () -> LayoutDirection = { LayoutDirection.Ltr },
        content: @Composable () -> Unit,
    ) {
        composeRule.setContentWithDivContext(divConfiguration { }) {
            CompositionLocalProvider(
                LocalComponent provides mockLocalComponent(
                    transformationFactory = transformationFactory,
                ),
                LocalLayoutDirection provides layoutDirection(),
                content = content,
            )
        }
    }
}
