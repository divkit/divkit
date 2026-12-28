package com.yandex.div.compose.views.pager

import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.verticalScroll
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeLeft
import androidx.compose.ui.test.swipeUp
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.unit.dp
import com.yandex.div.compose.ComposeTestBase
import com.yandex.div.compose.DivView
import com.yandex.div.compose.TestReporter
import com.yandex.div.compose.divConfiguration
import com.yandex.div.compose.setContentWithDivContext
import com.yandex.div.test.model.constant
import com.yandex.div.test.model.data
import com.yandex.div.test.model.fixed
import com.yandex.div.test.model.pager
import com.yandex.div.test.model.text
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

@OptIn(ExperimentalTestApi::class)
class PagerNestedScrollTest : ComposeTestBase() {
    private val configuration = divConfiguration { reporter = TestReporter() }
    private val parentScroll = ScrollState(0)

    @Test
    fun `unrestricted pager claims a horizontal drag before its horizontal parent`() =
        runComposeUiTest {
            setPager(isParentHorizontal = true, isRestricted = false)

            onNodeWithTag("pager").performTouchInput {
                swipeLeft(durationMillis = 1000)
            }
            waitForIdle()

            onNodeWithText("Second").assertIsDisplayed()
            assertEquals(0, parentScroll.value)
        }

    @Test
    fun `restricted pager still turns pages inside a horizontal parent`() = runComposeUiTest {
        setPager(isParentHorizontal = true, isRestricted = true)

        onNodeWithTag("pager").performTouchInput {
            swipeLeft(durationMillis = 1000)
        }
        waitForIdle()

        onNodeWithText("Second").assertIsDisplayed()
        assertEquals(0, parentScroll.value)
    }

    @Test
    fun `unrestricted horizontal pager passes vertical drags to its parent`() = runComposeUiTest {
        setPager(isParentHorizontal = false, isRestricted = false)

        onNodeWithTag("pager").performTouchInput {
            swipeUp()
        }
        waitForIdle()

        assertTrue(parentScroll.value > 0)
    }

    @Test
    fun `restricted horizontal pager keeps vertical drags from its parent`() = runComposeUiTest {
        setPager(isParentHorizontal = false, isRestricted = true)

        onNodeWithTag("pager").performTouchInput {
            swipeUp()
        }
        waitForIdle()

        assertEquals(0, parentScroll.value)
    }

    @Test
    fun `unrestricted pager passes edge overflow to its horizontal parent`() = runComposeUiTest {
        setPager(isParentHorizontal = true, isRestricted = false, defaultItem = 1)

        onNodeWithTag("pager").performTouchInput {
            swipeLeft()
        }
        waitForIdle()

        assertTrue(parentScroll.value > 0)
    }

    @Test
    fun `restricted pager keeps edge overflow from its horizontal parent`() = runComposeUiTest {
        setPager(isParentHorizontal = true, isRestricted = true, defaultItem = 1)

        onNodeWithTag("pager").performTouchInput {
            swipeLeft()
        }
        waitForIdle()

        assertEquals(0, parentScroll.value)
    }

    private fun ComposeUiTest.setPager(
        isParentHorizontal: Boolean,
        isRestricted: Boolean,
        defaultItem: Long = 0
    ) {
        val data = data(
            pager(
                id = "pager",
                defaultItem = defaultItem,
                width = fixed(200),
                height = fixed(200),
                items = listOf(
                    text(text = constant("First"), width = fixed(200)),
                    text(text = constant("Second"), width = fixed(200)),
                ),
                restrictParentScroll = constant(isRestricted),
            )
        )
        setContentWithDivContext(configuration) {
            if (isParentHorizontal) {
                Row(
                    modifier = Modifier
                        .size(200.dp)
                        .horizontalScroll(parentScroll)
                ) {
                    DivView(data)
                    Spacer(Modifier.width(1000.dp))
                }
            } else {
                Column(
                    modifier = Modifier
                        .size(200.dp)
                        .verticalScroll(parentScroll)
                ) {
                    DivView(data)
                    Spacer(Modifier.height(1000.dp))
                }
            }
        }
        waitForIdle()
    }
}
