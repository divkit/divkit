package com.yandex.div.compose.images

import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.unit.dp
import coil3.transform.Transformation
import com.yandex.div.compose.LocalComponentTestBase
import com.yandex.div.compose.images.transformations.BlurTransformation
import org.robolectric.annotation.Config
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs

@OptIn(ExperimentalTestApi::class)
class ImageFiltersAndroidTest : LocalComponentTestBase() {

    @Test
    @Config(sdk = [30])
    fun `blur falls back to a transformation below Android 12`() = runComposeUiTest {
        val transformation = observedFallbackTransformations().single()

        assertIs<BlurTransformation>(transformation)
        val expected = localComponent.transformationFactory.createBlur(12, density.density)
        assertEquals(expected.cacheKey, transformation.cacheKey)
    }

    @Test
    @Config(sdk = [31])
    fun `blur needs no transformation since Android 12`() = runComposeUiTest {
        assertEquals(emptyList(), observedFallbackTransformations())
    }

    private fun ComposeUiTest.observedFallbackTransformations(): List<Transformation> {
        var transformations = emptyList<Transformation>()
        setContentWithLocalComponent {
            transformations = ImageFilters(blurRadius = 12.dp).observedFallbackTransformations()
        }
        return runOnIdle { transformations }
    }
}
