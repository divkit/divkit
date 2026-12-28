package com.yandex.div.compose.views.pager

import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.v2.runComposeUiTest
import com.yandex.div.compose.ComposeTestBase
import com.yandex.div.compose.TestReporter
import com.yandex.div.compose.divConfiguration
import com.yandex.div.compose.setDivContent
import com.yandex.div.test.model.container
import com.yandex.div.test.model.pager
import com.yandex.div.test.model.text
import com.yandex.div.test.model.wrapContent
import kotlin.test.Test

@OptIn(ExperimentalTestApi::class)
class DivPagerViewTest : ComposeTestBase() {
    private val configuration = divConfiguration { reporter = TestReporter() }

    @Test
    fun `match parent pager in wrap content container settles`() = runComposeUiTest {
        setDivContent(
            configuration = configuration,
            content = container(
                items = listOf(pager(id = "pager", items = listOf(text(text = "page")))),
                width = wrapContent(),
            ),
        )

        onNodeWithTag("pager").assertExists()
    }
}
