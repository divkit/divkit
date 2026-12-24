package com.yandex.div

import android.view.ViewGroup
import androidx.test.espresso.Espresso
import androidx.test.espresso.Espresso.onView
import androidx.test.espresso.matcher.ViewMatchers.isAssignableFrom
import androidx.test.espresso.matcher.ViewMatchers.isDisplayed
import androidx.test.espresso.matcher.ViewMatchers.withText
import androidx.test.espresso.util.TreeIterables
import androidx.test.rule.ActivityTestRule
import androidx.viewpager2.widget.ViewPager2
import com.yandex.div.core.view2.divs.dpToPx
import com.yandex.div.internal.widget.EllipsizedTextView
import com.yandex.div.rule.uiTestRule
import com.yandex.div.steps.ellipsizedTextView
import com.yandex.div.steps.pager
import com.yandex.div.utils.runOnView
import com.yandex.divkit.demo.DummyActivity
import com.yandex.test.idling.SimpleIdlingResource
import com.yandex.test.idling.waitForIdlingResource
import com.yandex.test.util.performOnMain
import org.hamcrest.Matchers.allOf
import org.hamcrest.Matchers.startsWith
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

class EllipsizedTextViewTest {

    private val activityRule = ActivityTestRule(DummyActivity::class.java)

    @get:Rule
    val rule = uiTestRule { activityRule }

    @Test
    fun galleryTopMultilineKeepsExpandAfterReturningToFirstPage() {
        pager {
            testAsset = "regression_test_data/gallery/gallery-top-multiline.json"
            val metrics = activityRule.activity.resources.displayMetrics
            val width = minOf(GALLERY_WIDTH_DP.dpToPx(metrics), metrics.widthPixels)
            activityRule.buildContainer(width, ViewGroup.LayoutParams.MATCH_PARENT)

            checkGalleryDescription(0)
            for (page in 1..3) {
                swipeLeft()
                checkGalleryDescription(page)
            }
            for (page in 2 downTo 0) {
                swipeRight()
                checkGalleryDescription(page)
            }
            swipeLeft()
            checkGalleryDescription(1)
            swipeRight()
            checkGalleryDescription(0)
        }
    }

    private fun checkGalleryDescription(page: Int) {
        val prefix = listOf(
            "The cat is similar",
            "Cat communication includes",
            "It was long thought",
            "Vizslas are very energetic",
        )[page]
        val descriptionMatcher = allOf(
            isAssignableFrom(EllipsizedTextView::class.java),
            withText(startsWith(prefix)),
            isDisplayed(),
        )
        val pagerView = requireNotNull(onView(isAssignableFrom(ViewPager2::class.java))
            .runOnView<ViewPager2, ViewPager2> { it })
        waitForIdlingResource(object : SimpleIdlingResource() {
            override fun checkIdle(): Boolean = performOnMain {
                pagerView.scrollState == ViewPager2.SCROLL_STATE_IDLE &&
                    !pagerView.isLayoutRequested &&
                    TreeIterables.breadthFirstViewTraversal(pagerView.rootView).any {
                        descriptionMatcher.matches(it) && !it.isLayoutRequested
                    }
            }
        })
        onView(isAssignableFrom(ViewPager2::class.java)).check { view, error ->
            if (error != null) throw error
            assertEquals("Selected gallery page", page, (view as ViewPager2).currentItem)
        }
        onView(descriptionMatcher)
            .check { view, error ->
                if (error != null) throw error
                val textView = view as EllipsizedTextView
                val layout = textView.layout
                val diagnostic = "page=$page, width=${textView.width}, " +
                    "height=${textView.height}, " +
                    "lines=${layout.lineCount}, displayed=${layout.text}"
                assertEquals(diagnostic, 2, layout.lineCount)
                val lastLine = layout.lineCount - 1
                val visibleText = layout.text.subSequence(
                    layout.getLineStart(lastLine), layout.getLineEnd(lastLine)
                )
                assertEquals(diagnostic, 0, layout.getEllipsisCount(lastLine))
                assertTrue(diagnostic, visibleText.trimEnd().endsWith("… Expand"))
                assertTrue(
                    diagnostic,
                    layout.getLineBottom(lastLine) <= textView.height -
                        textView.compoundPaddingTop - textView.compoundPaddingBottom
                )
            }
    }

    @Test
    fun ellipsizeMultilineTextRegularly() {
        ellipsizedTextView {
            testAsset = "div2-test/ellipsized_text_view_long_text_default_ellipsis.json"
            activityRule.buildContainer()
            assert {
                hasDefaultEllipsis()
                hasTruncateAtEndEllipsize()
                hasHeight(lines = 2)
            }
        }
    }

    @Test
    fun ellipsizeMultilineTextCustomEllipsis() {
        ellipsizedTextView {
            testAsset = "div2-test/ellipsized_text_view_long_text_custom_ellipsis.json"
            activityRule.buildContainer()
            assert {
                hasCustomEllipsis()
                hasHeight(lines = 2)
            }
        }
    }

    /**
     * Check that custom ellipsize is applied correctly when TextView's text changes
     * but the ellipsizedText remains the same.
     */
    @Test
    fun ellipsizeAppliedWhenTextIsSlightlyChanged() {
        ellipsizedTextView {
            testAsset = "div2-test/ellipsized_text_view_long_text_custom_ellipsis.json"
            activityRule.buildContainer()
            setText(REDICULOUSLY_LONG_TEXT)
            val currentText = displayText
            setText(REDICULOUSLY_LONG_TEXT + "BLA BLA BLA")
            val newText = displayText
            assert {
                checkEllipsizedTextIsDisplayed(newText!!, currentText!!)
            }
        }
    }

    @Test
    fun ellipsizeTextWithHyphensCustomEllipsis() {
        ellipsizedTextView {
            testAsset = "div2-test/ellipsized_text_view_long_text_custom_ellipsis_with_hyphenation.json"
            activityRule.buildContainer()
            assert {
                hasCustomEllipsis("… more")
            }
        }
    }

    @Test
    fun rebindDoesNotResetEllipsizedText() {
        ellipsizedTextView {
            testAsset = "div2-test/ellipsized_text_view_long_text_custom_ellipsis.json"
            activityRule.buildContainer()
            runOnMainSync {
                activityRule.setTestData()
            }
            assert {
                hasCustomEllipsis()
                hasHeight(lines = 2)
            }
        }
    }

    @Test
    fun updateEllipsisWhenWidthChanged() {
        ellipsizedTextView {
            testAsset = "div2-test/ellipsized_text_view_long_text_custom_ellipsis.json"
            activityRule.buildContainer()
            val before = ellipsizedText
            runOnMainSync {
                container.layoutParams = container.layoutParams.also {
                    it.width = it.width * 3 / 2
                }
            }
            Espresso.onIdle()
            val after = ellipsizedText
            assert {
                checkEllipsizedTextChanged(before!!, after!!)
            }
        }
    }

    @Test
    fun changeMaxLines() {
        ellipsizedTextView {
            testAsset = "div2-test/ellipsized_text_view_long_text_custom_ellipsis.json"
            activityRule.buildContainer()
            val before = ellipsizedText
            testAsset = "div2-test/ellipsized_text_view_long_text_custom_ellipsis_3_max_lines.json"
            runOnMainSync {
                activityRule.setTestData()
            }
            val after = ellipsizedText
            val displayText = displayText
            assert {
                checkEllipsizedTextChanged(before!!, after!!)
                checkEllipsizedTextIsDisplayed(displayText!!, after)
                hasHeight(lines = 3)
            }
        }
    }

    @Test
    fun specialSymbols() {
        ellipsizedTextView {
            testAsset = "div2-test/ellipsized_text_view_special_symbols.json"
            activityRule.buildContainer(ViewGroup.LayoutParams.MATCH_PARENT)
            assert {
                hasCustomEllipsis()
                noCutOff()
            }
        }
    }

    @Test
    fun singleLine() {
        ellipsizedTextView {
            testAsset = "div2-test/ellipsized_text_view_long_text_custom_ellipsis_single_line.json"
            activityRule.buildContainer()
            assert {
                hasCustomEllipsis()
                hasHeight(lines = 1)
            }
        }
    }

    @Test
    fun noEllipsize_whenMaxLinesNotSet() {
        ellipsizedTextView {
            testAsset = "div2-test/ellipsized_text_view_long_text_no_max_lines.json"
            activityRule.buildContainer(ViewGroup.LayoutParams.MATCH_PARENT)
            assert {
                hasNullEllipsize()
            }
        }
    }

    companion object {
        private const val GALLERY_WIDTH_DP = 384

        private const val REDICULOUSLY_LONG_TEXT =
            "This is a very long text. This text should be broken into multiple lines. Very very loooong text " +
                    "As u can see it is even longer. OMG. This text should not exist! Make America Great Again!"
    }
}
