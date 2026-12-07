package com.yandex.div

import android.animation.ValueAnimator
import android.os.Build
import android.view.View
import android.view.ViewGroup.LayoutParams.MATCH_PARENT
import android.view.ViewTreeObserver
import android.widget.TextView
import androidx.core.view.allViews
import androidx.test.rule.ActivityTestRule
import androidx.transition.R
import com.yandex.div.steps.DivViewSteps
import com.yandex.div.steps.divView
import com.yandex.divkit.demo.DummyActivity
import com.yandex.test.idling.SimpleIdlingResource
import com.yandex.test.idling.waitForIdlingResource
import com.yandex.test.util.performOnMain
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

class DivVisibilityTransitionTest {

    @get:Rule
    val activityRule = ActivityTestRule(DummyActivity::class.java)

    @Test
    fun invisibleDuringStateTransitionStaysInvisible() = divView {
        val (stateButton, invisibleButton) = prepareTransitionScenario()

        hideSecondStateDuringFade(stateButton, invisibleButton)

        val visibility = performOnMain { div2View.findViewWithTag<View>("item_two").visibility }
        assertEquals("State two visibility after the fade", View.INVISIBLE, visibility)
    }

    private fun DivViewSteps.prepareTransitionScenario(): Pair<TextView, TextView> {
        testAsset =
            "regression_test_data/animations/transition/transition_triggers_complex_src.json"
        activityRule.buildContainer(MATCH_PARENT, MATCH_PARENT)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            waitForAnimation("System animator duration scale is nonzero") {
                ValueAnimator.getDurationScale() > 0f
            }
        }
        return performOnMain {
            val textViews = div2View.allViews.filterIsInstance<TextView>().toList()
            textViews.single { it.text.toString() == "To state two" } to
                textViews.single { it.text.toString() == "Invisible" }
        }
    }

    private fun DivViewSteps.hideSecondStateDuringFade(stateButton: View, invisibleButton: View) {
        var invisibleClickHandled: Boolean? = null
        val transitionObserver = ViewTreeObserver.OnPreDrawListener {
            val item = div2View.findViewWithTag<View>("item_two")
            if (invisibleClickHandled == null && item?.getTag(R.id.save_overlay_view) != null) {
                invisibleClickHandled = invisibleButton.performClick()
            }
            true
        }
        try {
            val stateClickHandled = performOnMain {
                val handled = stateButton.performClick()
                div2View.viewTreeObserver.addOnPreDrawListener(transitionObserver)
                handled
            }
            assertTrue("To state two click is handled", stateClickHandled)
            waitForAnimation("Invisible is pressed during the fade") {
                invisibleClickHandled != null
            }
            val hideClickHandled = performOnMain { invisibleClickHandled == true }
            assertTrue("Invisible click is handled", hideClickHandled)
            waitForAnimation("State two fade completes") {
                div2View.findViewWithTag<View>("item_two").getTag(R.id.save_overlay_view) == null
            }
        } finally {
            performOnMain {
                div2View.viewTreeObserver.removeOnPreDrawListener(transitionObserver)
            }
        }
    }

    private fun waitForAnimation(description: String, condition: () -> Boolean) {
        waitForIdlingResource(object : SimpleIdlingResource(16L, description) {
            override fun checkIdle() = performOnMain(condition)
        })
    }
}
