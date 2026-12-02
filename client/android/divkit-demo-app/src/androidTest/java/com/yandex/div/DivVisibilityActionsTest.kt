package com.yandex.div

import androidx.test.espresso.IdlingRegistry
import androidx.test.espresso.IdlingResource
import androidx.test.rule.ActivityTestRule
import com.yandex.div.rule.uiTestRule
import com.yandex.div.steps.divView
import com.yandex.div.steps.gallery
import com.yandex.div.steps.includedActions
import com.yandex.div.steps.pager
import com.yandex.div.steps.visibilityActions
import com.yandex.divkit.demo.DummyActivity
import com.yandex.divkit.demo.div.DemoDiv2Logger
import com.yandex.divkit.demo.div.divContext
import com.yandex.divkit.regression.utils.AssetReader
import org.json.JSONArray
import org.json.JSONObject
import org.junit.After
import org.junit.Assert.assertFalse
import org.junit.Before
import org.junit.Ignore
import org.junit.Rule
import org.junit.Test

class VisibilityActionsTest {

    private val activityRule = ActivityTestRule(DummyActivity::class.java)

    @get:Rule
    val rule = uiTestRule { activityRule }

    @Before
    fun clearLogs() {
        DemoDiv2Logger.clearLogActions()
    }

    @After
    fun unregisterAllResources() {
        val resources: Collection<IdlingResource> = IdlingRegistry.getInstance().resources
        if (!resources.isEmpty()) {
            resources.forEach { IdlingRegistry.getInstance().unregister(it) }
        }
    }

    @Ignore("Flaky test")
    @Test
    fun galleryVisibilityActionsLog() {
        gallery {
            testAsset = "regression_test_data/gallery/gallery_swipe.json"
            activityRule.buildContainer()
        }
        visibilityActions { awaitViewShown() }
        DemoDiv2Logger.clearLogActions()

        gallery { swipeLeft() }
        visibilityActions { awaitViewShown() }
        gallery { swipeLeft() }

        visibilityActions {
            assert {
                checkGalleryScroll("card")
                checkScrollCompleted("card")
            }
        }
    }

    @Test
    fun galleryDisappearActionsLogPreviousItem() {
        gallery {
            testAsset = "regression_test_data/gallery/gallery_swipe_disappear_action.json"
            activityRule.buildContainer()
        }
        visibilityActions { awaitViewShownWithText("Last dissapered item: None") }

        gallery {
            scrollItemToVisibility(
                position = 0,
                visibilityPercentage = VISIBILITY_BELOW_DISAPPEAR_THRESHOLD_PERCENTAGE,
            )
        }
        visibilityActions {
            awaitViewShownWithText("Last dissapered item: Item_1")
        }

        gallery {
            scrollItemToVisibility(
                position = 1,
                visibilityPercentage = VISIBILITY_BELOW_DISAPPEAR_THRESHOLD_PERCENTAGE,
            )
        }
        visibilityActions {
            awaitViewShownWithText("Last dissapered item: Item_2")
        }
    }

    @Test
    fun pagerVisibilityActionsLog() {
        pager {
            testAsset = "regression_test_data/visibility_actions/pager.json"
            activityRule.buildContainer()

            swipeLeft()
        }

        visibilityActions { assert { checkViewShownLogged("gallery", "content_item_show:1") } }
    }

    @Test
    fun pagerSwipeVisibilityActionsLog() {
        pager {
            testAsset = "regression_test_data/visibility_actions/swipe_div_pager.json"
            activityRule.buildContainer()

            swipeLeft()
            swipeLeft()
        }

        visibilityActions { assert { checkViewShownLogged("gallery", "content_item_show:1") } }
        visibilityActions { assert { checkViewShownLogged("gallery", "container") } }
    }

    @Test
    fun pagerSwipeVisibilityActions() {
        pager {
            testAsset = "regression_test_data/visibility_actions/swipe_div_pager.json"
            activityRule.buildContainer()

            swipeLeft()
            swipeLeft()
        }

        visibilityActions { assert { checkViewShownLogged("gallery", "content_item_show:1") } }
    }

    @Test
    fun firstPagePagerVisibilityActions() {
        pager {
            testAsset = "regression_test_data/visibility_actions/pager.json"
            activityRule.buildContainer()
        }

        visibilityActions {
            assert {
                checkViewShownLogged("gallery","content_item_show:0")
                checkViewShownLogged("gallery","goose_shown")
            }
        }
    }

    @Test
    fun defaultItemPagerVisibilityActions() {
        pager {
            testAsset = "regression_test_data/visibility_actions/default_item.json"
            activityRule.buildContainer()
        }
        visibilityActions {
            assert {
                checkViewShownLogged("gallery","content_item_show:4")
            }
        }
    }

    @Test
    fun galleryChildOfItemVisibilityActions() {
        gallery {
            testAsset = "regression_test_data/visibility_actions/gallery_child_of_item.json"
            activityRule.buildContainer()
        }

        for (index in 0..4) {
            gallery { scrollTo(index) }
            visibilityActions {
                assert {
                    checkViewShownWithText("Last catched visibility action: item_$index")
                }
            }
        }
    }

    @Test
    fun disabledVisibilityActions() {
        gallery {
            testAsset = "regression_test_data/visibility_actions/is_enabled.json"
            activityRule.buildContainer()
        }

        visibilityActions {
            gallery { scrollTo(4) }
            assert {
                checkViewShownWithText("Last catched visibility action: none")
            }
        }
    }

    @Test
    fun enabledVisibilityActions() {
        gallery {
            testAsset = "regression_test_data/visibility_actions/is_enabled.json"
            activityRule.buildContainer()
        }

        visibilityActions {
            click("Enable actions")
            gallery { scrollTo(4) }
            assert {
                checkViewShownWithText("Last catched visibility action: item_4")
            }
        }
    }

    @Test
    fun visibilityActionsInMultipleViews() {
        val divContext = divContext(activityRule.activity)

        divView {
            testAsset = "ui_test_data/visibility_actions/visibility_action_cycle.json"
            divContext.buildContainer("test_card_tag")

            visibilityActions {
                awaitViewShownLogged("card", "second_state_is_visible")
            }

            cleanUp()
            detachFromParent()
        }

        divView {
            testAsset = "ui_test_data/visibility_actions/visibility_action_cycle.json"
            divContext.buildContainer("test_card_tag")

            visibilityActions {
                assert {
                    checkViewShownLogged("card", "fourth_state_is_visible")
                }
            }
        }
    }

    @Test
    fun includedVisibilityActions() {
        includedActions {
            activityRule.buildContainer()

            expand()
            showComments()

            visibilityActions {
                assert {
                    checkViewShownLogged("article_card", "separator")
                    checkViewShownLogged("article_card", "text")
                    checkViewShownLogged("article_card", "text2")
                    checkViewShownLogged("article_card", "comment_state")
                    checkViewShownLogged("article_card", "comment_01")
                    checkViewShownLogged("article_card", "comment_02")
                    checkViewShownLogged("article_card", "comment_03")
                    checkViewShownLogged("article_card", "comment_04")
                }
            }
        }
    }

    @Test
    fun commentsButtonLabelsSwitchAndFixturesOmitAnimations() {
        val states = commentsButtonStates("regression_test_data/visibility_actions/article.json")

        repeat(states.length()) { index ->
            val state = states.getJSONObject(index)
            val div = state.getJSONObject("div")
            assertFalse(state.has("animation_in"))
            assertFalse(state.has("animation_out"))
            assertFalse(div.has("transition_in"))
            assertFalse(div.has("transition_out"))
        }

        val animationsStates = commentsButtonStates("regression_test_data/animations/article.json")
        repeat(animationsStates.length()) { index ->
            val state = animationsStates.getJSONObject(index)
            assertFalse(state.has("animation_in"))
            assertFalse(state.has("animation_out"))
        }

        includedActions {
            activityRule.buildContainer()

            expand()
            showComments()
            visibilityActions { assert { checkViewShownWithText("HIDE COMMENTS") } }
            hideComments()
            visibilityActions { assert { checkViewShownWithText("SHOW COMMENTS") } }
        }
    }

    private fun commentsButtonStates(asset: String): JSONArray {
        val card = AssetReader(activityRule.activity).readJson(asset)
        return requireNotNull(findObjectById(card, "comments_button")).getJSONArray("states")
    }

    private fun findObjectById(value: Any, id: String): JSONObject? = when (value) {
        is JSONObject -> {
            if (value.optString("id") == id) {
                value
            } else {
                value.keys().asSequence()
                    .mapNotNull { key -> findObjectById(value.get(key), id) }
                    .firstOrNull()
            }
        }
        is JSONArray -> (0 until value.length())
            .asSequence()
            .mapNotNull { index -> findObjectById(value.get(index), id) }
            .firstOrNull()
        else -> null
    }

    private companion object {
        const val DISAPPEAR_ACTION_VISIBILITY_THRESHOLD_PERCENTAGE = 50
        const val VISIBILITY_THRESHOLD_TOLERANCE_PERCENTAGE = 10
        const val VISIBILITY_BELOW_DISAPPEAR_THRESHOLD_PERCENTAGE =
            DISAPPEAR_ACTION_VISIBILITY_THRESHOLD_PERCENTAGE - VISIBILITY_THRESHOLD_TOLERANCE_PERCENTAGE
    }
}
