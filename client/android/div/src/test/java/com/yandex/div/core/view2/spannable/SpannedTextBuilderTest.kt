package com.yandex.div.core.view2.spannable

import android.content.Context
import android.text.Spanned
import android.widget.TextView
import androidx.core.text.getSpans
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.yandex.div.DivDataTag
import com.yandex.div.core.Div2Context
import com.yandex.div.core.DivActionHandler
import com.yandex.div.core.DivActionHandler.DivActionReason
import com.yandex.div.core.DivConfiguration
import com.yandex.div.core.dagger.Div2Component
import com.yandex.div.core.font.DivTypefaceProvider
import com.yandex.div.core.images.DivImageDownloadCallback
import com.yandex.div.core.images.DivImageLoader
import com.yandex.div.core.images.LoadReference
import com.yandex.div.core.state.DivStatePath
import com.yandex.div.core.view2.Div2View
import com.yandex.div.core.view2.DivTypefaceResolver
import com.yandex.div.core.view2.divs.DivActionBinder
import com.yandex.div.json.expressions.ExpressionResolver
import com.yandex.div.test.data.action
import com.yandex.div.test.data.constant
import com.yandex.div.test.data.expression
import com.yandex.div.test.data.textImage
import com.yandex.div.test.data.textRange
import com.yandex.div.test.testContextThemeWrapper
import com.yandex.div2.Div
import com.yandex.div2.DivAction
import com.yandex.div2.DivData
import com.yandex.div2.DivText
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import org.json.JSONArray
import org.json.JSONObject
import org.junit.runner.RunWith
import org.mockito.kotlin.any
import org.mockito.kotlin.anyOrNull
import org.mockito.kotlin.argumentCaptor
import org.mockito.kotlin.doReturn
import org.mockito.kotlin.eq
import org.mockito.kotlin.mock
import org.mockito.kotlin.verify

@RunWith(AndroidJUnit4::class)
class SpannedTextBuilderTest {

    private val context = ApplicationProvider.getApplicationContext<Context>()
    private val textView = TextView(context)
    private val resolver = ExpressionResolver.EMPTY
    private val actionBinder = mock<DivActionBinder>()
    private val component = mock<Div2Component> {
        on { actionBinder } doReturn this@SpannedTextBuilderTest.actionBinder
    }
    private val divView = mock<Div2View> {
        on { div2Component } doReturn component
    }
    private val typefaceResolver = mock<DivTypefaceResolver> {
        on { getTypefaceProvider(anyOrNull()) } doReturn DivTypefaceProvider.DEFAULT
    }
    private val imageLoader = mock<DivImageLoader> {
        on { loadImage(any(), any<DivImageDownloadCallback>()) } doReturn LoadReference { }
    }
    private val builder = SpannedTextBuilder(typefaceResolver, imageLoader)

    @Test
    fun `image action is dispatched when range starts at image position`() {
        val action = action(id = "clicked on image")
        val imageSpan = buildImageSpan(
            imageStart = 6,
            actionRange = 6 until 7,
            actions = listOf(action),
        )

        val clickAction = assertNotNull(imageSpan.accessibility?.onClickAction)
        clickAction.perform()

        verify(actionBinder).handleTapClick(textView, listOf(action), resolver, divView)
    }

    @Test
    fun `image is clickable when range starts before image position`() {
        val imageSpan = buildImageSpan(
            imageStart = 6,
            actionRange = 5 until 7,
            actions = listOf(action()),
        )

        assertNotNull(imageSpan.accessibility?.onClickAction)
    }

    @Test
    fun `image is not clickable when action range ends at image position`() {
        val imageSpan = buildImageSpan(
            imageStart = 6,
            actionRange = 5 until 6,
            actions = listOf(action()),
        )

        assertNull(imageSpan.accessibility?.onClickAction)
    }

    @Test
    fun `image accessibility click resolves log id from the overlapping range builder item`() {
        val actionHandler = mock<DivActionHandler>()
        val rangeLogId = "clicked on range"
        val view = bindTextWithRangeBuilder(rangeLogId, actionHandler)
        val text = (view.getChildAt(0) as TextView).text as Spanned
        val imageSpan = text.getSpans<ImageSpan>().single()
        val clickAction = assertNotNull(imageSpan.accessibility?.onClickAction)

        clickAction.perform()

        val action = argumentCaptor<DivAction>()
        val actionResolver = argumentCaptor<ExpressionResolver>()
        verify(actionHandler).handleActionWithReason(
            action.capture(),
            eq(view),
            actionResolver.capture(),
            eq(DivActionReason.CLICK),
        )
        assertEquals(rangeLogId, action.firstValue.logId?.evaluate(actionResolver.firstValue))
    }

    private fun bindTextWithRangeBuilder(logId: String, actionHandler: DivActionHandler): Div2View {
        val rangeAction = DivAction(logId = expression("@{it.getString('id')}"))
        val divText = DivText(
            text = constant(TEXT),
            images = listOf(accessibleImage(start = 6)),
            rangeBuilder = DivText.RangeBuilder(
                data = constant(JSONArray().put(JSONObject().put("id", logId))),
                prototypes = listOf(
                    DivText.RangeBuilder.Prototype(
                        range = textRange(start = 6, end = 7, actions = listOf(rangeAction)),
                        selector = constant(true),
                    ),
                ),
            ),
        )
        val context = Div2Context(
            testContextThemeWrapper(),
            DivConfiguration.Builder(imageLoader).actionHandler(actionHandler).build(),
        )
        val data = DivData(
            logId = "test",
            states = listOf(DivData.State(div = Div.Text(divText), stateId = 0)),
        )
        return Div2View(context).apply { setData(data, DivDataTag("tag")) }
    }

    private fun buildImageSpan(
        imageStart: Int,
        actionRange: IntRange,
        actions: List<DivAction>,
    ): ImageSpan {
        val divText = DivText(
            text = constant(TEXT),
            images = listOf(accessibleImage(imageStart)),
            ranges = listOf(
                textRange(
                    start = actionRange.first.toLong(),
                    end = actionRange.last.toLong() + 1,
                    actions = actions,
                ),
            ),
        )

        val result = builder.buildText(
            textView,
            divText,
            resolver,
            DivStatePath.fromState(0),
            divView,
        )
        return result.getSpans<ImageSpan>().single()
    }

    private fun accessibleImage(start: Int) = textImage(IMAGE_URL, start = start).copy(
        accessibility = DivText.Image.Accessibility(
            description = constant("clickable image"),
            type = DivText.Image.Accessibility.Type.BUTTON,
        ),
    )

    private companion object {
        const val TEXT = "It is a dark time for the Rebellion."
        const val IMAGE_URL = "https://divkit.tech/image.png"
    }
}
