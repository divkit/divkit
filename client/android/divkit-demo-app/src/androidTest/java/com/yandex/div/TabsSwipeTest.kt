package com.yandex.div

import android.os.ParcelFileDescriptor.AutoCloseInputStream
import android.view.View
import android.view.View.MeasureSpec
import android.widget.TextView
import androidx.recyclerview.widget.RecyclerView
import androidx.test.espresso.Espresso.onView
import androidx.test.espresso.assertion.ViewAssertions.matches
import androidx.test.espresso.matcher.ViewMatchers.isAssignableFrom
import androidx.test.espresso.matcher.ViewMatchers.isCompletelyDisplayed
import androidx.test.espresso.matcher.ViewMatchers.isSelected
import androidx.test.espresso.matcher.ViewMatchers.withText
import androidx.test.espresso.util.TreeIterables.breadthFirstViewTraversal
import androidx.test.platform.app.InstrumentationRegistry.getInstrumentation
import androidx.test.rule.ActivityTestRule
import androidx.viewpager2.widget.ViewPager2
import com.yandex.div.rule.uiTestRule
import com.yandex.div.steps.DivTabsSteps
import com.yandex.div.steps.divTabs
import com.yandex.div.steps.tabSwipe
import com.yandex.div.utils.runOnView
import com.yandex.divkit.demo.DummyActivity
import com.yandex.divkit.demo.div.DemoDiv2Logger
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

class TabsSwipeTest {
    private val activityTestRule = ActivityTestRule(DummyActivity::class.java)

    @get:Rule
    val rule = uiTestRule { activityTestRule }

    @Test
    fun tabChangesOnSwipe() {
        tabSwipe {
            testAsset = "regression_test_data/tabs_max_height.json"
            activityTestRule.buildContainer()
            swipeTabLeft()
            swipeTabLeft()
            swipeTabLeft()
        }
        divTabs {
            val selectedTab = selectedTab
            assert { checkSelectedTab(3, selectedTab) }
        }

        tabSwipe { swipeTabRight() }
        divTabs {
            val selectedTab = selectedTab
            assert { checkSelectedTab(2, selectedTab) }
        }
    }

    @Test
    fun secondNextTabActionFinishesWithoutAnotherAnimation() {
        withAnimatedTabActions {
            onView(isAssignableFrom(ViewPager2::class.java)).runOnView<ViewPager2, Unit> { pager ->
                val next = div2View.tabAction(">")

                assertTrue(next.performClick())
                assertEquals(2, pager.currentItem)
                assertEquals(
                    "The first click should begin an animated transition",
                    ViewPager2.SCROLL_STATE_SETTLING,
                    pager.scrollState,
                )

                assertTrue(next.performClick())
                assertEquals(3, pager.currentItem)

                pager.layoutCurrentBounds()
                assertEquals(
                    "The second click should finish on the next layout without another animation",
                    ViewPager2.SCROLL_STATE_IDLE,
                    pager.scrollState,
                )
            }
        }
        onView(withText("Item 3")).check(matches(isCompletelyDisplayed()))
        onView(withText("Tab 3")).check(matches(isSelected()))
    }

    @Test
    fun nextTabActionAnimatesAfterImmediateReversal() {
        withAnimatedTabActions {
            val pagerView = onView(isAssignableFrom(ViewPager2::class.java))
            pagerView.runOnView<ViewPager2, Unit> { pager ->
                assertTrue(div2View.tabAction(">").performClick())
                assertEquals(2, pager.currentItem)
                assertEquals(ViewPager2.SCROLL_STATE_SETTLING, pager.scrollState)

                assertTrue(div2View.tabAction("<").performClick())
                assertEquals(1, pager.currentItem)
                pager.layoutCurrentBounds()
                val pages = pager.getChildAt(0) as RecyclerView
                assertEquals(RecyclerView.SCROLL_STATE_IDLE, pages.scrollState)
            }
            onView(withText("Item 1")).check(matches(isCompletelyDisplayed()))
            onView(withText("Tab 1")).check(matches(isSelected()))

            pagerView.runOnView<ViewPager2, Unit> { pager ->
                assertTrue(div2View.tabAction(">").performClick())
                assertEquals(2, pager.currentItem)
                val pages = pager.getChildAt(0) as RecyclerView
                assertTrue(
                    "An isolated next action should animate after the reversal has finished",
                    pages.layoutManager?.isSmoothScrolling == true,
                )
            }
        }
    }

    @Test
    fun tabScrollLogging() {
        tabSwipe {
            testAsset = "regression_test_data/tabs_max_height.json"
            activityTestRule.buildContainer()

            swipeTabLeft()
            assert { checkTabPageChangedLogged("card", 1, DemoDiv2Logger.logActions) }

            swipeTabLeft()
            assert { checkTabPageChangedLogged("card", 2, DemoDiv2Logger.logActions) }
        }
    }

    @Test
    fun tabTitlesScrollLogging() {
        tabSwipe {
            testAsset = "regression_test_data/tabs_max_height.json"
            activityTestRule.buildContainer()

            swipeHeadersLeft()
            assert { checkTabTitleScrollLogged("card", DemoDiv2Logger.logActions) }
        }
    }

    @Test
    fun tabSwipeRestricted() {
        tabSwipe {
            testAsset = "regression_test_data/tabs_disabled_switch_tabs_by_swipe.json"
            activityTestRule.buildContainer()

            swipeTabLeft()
            swipeTabLeft()
        }
        divTabs {
            val selectedTab = selectedTab
            assert { checkSelectedTab(0, selectedTab) }
        }
        tabSwipe { clickOnHeader("Tab 2") }
        divTabs {
            val selectedTab = selectedTab
            assert { checkSelectedTab(2, selectedTab) }
        }
    }

    private fun withAnimatedTabActions(test: DivTabsSteps.() -> Unit) {
        val animationSetting = getInstrumentation().uiAutomation
            .executeShellCommand("settings put global animator_duration_scale 1.0")
        AutoCloseInputStream(animationSetting).use { it.readBytes() }

        divTabs {
            testAsset = "regression_test_data/tabs-item-actions.json"
            activityTestRule.buildContainer()
            selectTab(tab = 1)
            test()
        }
    }

    private fun View.tabAction(label: String) =
        breadthFirstViewTraversal(this).filterIsInstance<TextView>()
            .first { it.text.toString() == label }

    private fun ViewPager2.layoutCurrentBounds() {
        measure(
            MeasureSpec.makeMeasureSpec(width, MeasureSpec.EXACTLY),
            MeasureSpec.makeMeasureSpec(height, MeasureSpec.EXACTLY),
        )
        layout(left, top, right, bottom)
    }
}
