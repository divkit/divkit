package com.yandex.div.core.view2.spannable

import android.view.accessibility.AccessibilityNodeInfo.AccessibilityAction
import android.widget.TextView
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.yandex.div.DivDataTag
import com.yandex.div.core.Div2Context
import com.yandex.div.core.DivActionHandler
import com.yandex.div.core.DivConfiguration
import com.yandex.div.core.images.DivImageDownloadCallback
import com.yandex.div.core.images.DivImageLoader
import com.yandex.div.core.images.LoadReference
import com.yandex.div.core.util.AccessibilityStateProvider
import com.yandex.div.core.view2.Div2View
import com.yandex.div.core.view2.divs.UnitTestData
import com.yandex.div.json.expressions.ExpressionResolver
import com.yandex.div.test.testContextThemeWrapper
import com.yandex.div2.DivAction
import org.junit.runner.RunWith
import org.mockito.kotlin.any
import org.mockito.kotlin.argThat
import org.mockito.kotlin.doReturn
import org.mockito.kotlin.eq
import org.mockito.kotlin.mock
import org.mockito.kotlin.verify
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertContains
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

@RunWith(AndroidJUnit4::class)
class ImageAccessibilityClickDispatchTest {

    private val imageLoader = mock<DivImageLoader> {
        on { loadImage(any(), any<DivImageDownloadCallback>()) } doReturn LoadReference { }
    }
    private val actionHandler = mock<DivActionHandler>()
    private val data = UnitTestData(
        "accessibility",
        "image_and_clickable_range.json",
        "regression_test_data",
    ).dataWithTemplates

    @BeforeTest
    fun setUp() {
        AccessibilityStateProvider.touchExplorationEnabled = true
    }

    @AfterTest
    fun tearDown() {
        AccessibilityStateProvider.touchExplorationEnabled = null
    }

    @Test
    fun `virtual accessibility node click dispatches the clickable range's action`() {
        val divContext = Div2Context(
            testContextThemeWrapper(),
            DivConfiguration.Builder(imageLoader).actionHandler(actionHandler).build(),
        )
        val divView = Div2View(divContext)
        divView.setData(data, DivDataTag("tag"))
        val textView = divView.getChildAt(0) as TextView

        val provider = assertNotNull(textView.accessibilityNodeProvider)
        val imageNode = assertNotNull(provider.createAccessibilityNodeInfo(IMAGE_VIRTUAL_VIEW_ID))
        assertContains(imageNode.actionList, AccessibilityAction.ACTION_CLICK)

        val handled = provider.performAction(
            IMAGE_VIRTUAL_VIEW_ID,
            AccessibilityAction.ACTION_CLICK.id,
            null,
        )

        assertTrue(handled)
        verify(actionHandler).handleActionWithReason(
            argThat<DivAction> { logId?.evaluate(ExpressionResolver.EMPTY) == "clicked on image" },
            eq(divView),
            any(),
            eq("click"),
        )
    }

    private companion object {
        const val IMAGE_VIRTUAL_VIEW_ID = 0
    }
}
