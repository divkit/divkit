package com.yandex.div.compose.views.gallery

import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.v2.runComposeUiTest
import com.yandex.div.compose.ComposeTestBase
import com.yandex.div.compose.TestReporter
import com.yandex.div.compose.divConfiguration
import com.yandex.div.compose.setDivContent
import com.yandex.div.model.DivContainer
import com.yandex.div.test.model.container
import com.yandex.div.test.model.fixed
import com.yandex.div.test.model.gallery
import com.yandex.div.test.model.matchParent
import com.yandex.div.test.model.text
import kotlin.test.Test

@OptIn(ExperimentalTestApi::class)
class GalleryListViewTest : ComposeTestBase() {
    private val configuration = divConfiguration { reporter = TestReporter() }

    @Test
    fun `gallery in wrap content container with match parent sibling shows items`() =
        runComposeUiTest {
            setDivContent(
                configuration,
                container(
                    items = listOf(
                        text(height = matchParent(), text = "stretched"),
                        text(height = fixed(100), text = "sizing"),
                        gallery(items = listOf(text(text = "item"))),
                    ),
                    orientation = DivContainer.Orientation.HORIZONTAL,
                ),
            )

            onNodeWithText("item").assertIsDisplayed()
        }
}
