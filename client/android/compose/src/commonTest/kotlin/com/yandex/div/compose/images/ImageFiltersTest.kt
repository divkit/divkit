package com.yandex.div.compose.images

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.unit.LayoutDirection
import com.yandex.div.compose.ComposeTestBase
import com.yandex.div.test.model.rtlMirrorFilter
import kotlin.test.Test
import kotlin.test.assertEquals

@OptIn(ExperimentalTestApi::class)
class ImageFiltersTest : ComposeTestBase() {

    @Test
    fun `mirror follows the layout direction`() = runComposeUiTest {
        var layoutDirection by mutableStateOf(LayoutDirection.Ltr)
        var filters = ImageFilters.None

        setContent {
            CompositionLocalProvider(LocalLayoutDirection provides layoutDirection) {
                filters = listOf(rtlMirrorFilter()).observedImageFilters()
            }
        }

        runOnIdle {
            assertEquals(ImageFilters.None, filters)
            layoutDirection = LayoutDirection.Rtl
        }
        runOnIdle {
            assertEquals(ImageFilters(mirror = true), filters)
            layoutDirection = LayoutDirection.Ltr
        }
        runOnIdle {
            assertEquals(ImageFilters.None, filters)
        }
    }
}
