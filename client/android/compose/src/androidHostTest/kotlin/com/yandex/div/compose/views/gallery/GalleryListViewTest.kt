package com.yandex.div.compose.views.gallery

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.yandex.div.compose.TestReporter
import com.yandex.div.compose.divConfiguration
import com.yandex.div.compose.setContent
import com.yandex.div.model.DivContainer
import com.yandex.div.test.model.container
import com.yandex.div.test.model.data
import com.yandex.div.test.model.fixed
import com.yandex.div.test.model.gallery
import com.yandex.div.test.model.matchParent
import com.yandex.div.test.model.text
import org.junit.Rule
import org.junit.runner.RunWith
import kotlin.test.Test

@RunWith(AndroidJUnit4::class)
class GalleryListViewTest {

    @get:Rule
    val composeRule = createComposeRule()

    private val configuration = divConfiguration { reporter = TestReporter() }

    @Test
    fun `gallery in wrap content container with match parent sibling shows items`() {
        composeRule.setContent(
            configuration = configuration,
            data = data(
                container(
                    items = listOf(
                        text(height = matchParent(), text = "stretched"),
                        text(height = fixed(100), text = "sizing"),
                        gallery(items = listOf(text(text = "item"))),
                    ),
                    orientation = DivContainer.Orientation.HORIZONTAL,
                )
            ),
        )

        composeRule.onNodeWithText("item").assertIsDisplayed()
    }
}
