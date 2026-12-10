package com.yandex.div.core.view2

import android.content.pm.ApplicationInfo
import android.util.Size
import android.view.View
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.viewpager2.widget.ViewPager2
import com.yandex.div.DivDataTag
import com.yandex.div.core.Div2Context
import com.yandex.div.core.DivConfiguration
import com.yandex.div.core.view2.divs.widgets.DivPagerView
import com.yandex.div.core.widget.makeAtMostSpec
import com.yandex.div.core.widget.makeExactSpec
import com.yandex.div.core.widget.makeUnspecifiedSpec
import com.yandex.div.internal.parser.TypeHelper
import com.yandex.div.json.expressions.Expression
import com.yandex.div.test.data.alignmentVerticalExpression
import com.yandex.div.test.data.constant
import com.yandex.div.test.data.container
import com.yandex.div.test.data.data
import com.yandex.div.test.data.itemAlignmentExpression
import com.yandex.div.test.data.variable
import com.yandex.div.test.data.wrapContent
import com.yandex.div.test.testContextThemeWrapper
import com.yandex.div2.Div
import com.yandex.div2.DivAlignmentHorizontal
import com.yandex.div2.DivAspect
import com.yandex.div2.DivContainer
import com.yandex.div2.DivFixedSize
import com.yandex.div2.DivNeighbourPageSize
import com.yandex.div2.DivPageContentSize
import com.yandex.div2.DivPageSize
import com.yandex.div2.DivPager
import com.yandex.div2.DivPagerLayoutMode
import com.yandex.div2.DivPercentageSize
import com.yandex.div2.DivSize
import com.yandex.div2.DivSizeUnit
import com.yandex.div2.DivWrapContentSize
import org.junit.runner.RunWith
import org.mockito.kotlin.mock
import org.robolectric.shadows.ShadowLooper
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertSame

@RunWith(AndroidJUnit4::class)
class DivPagerMeasurementTest {
    private val underTest = Div2View(
        Div2Context(testContextThemeWrapper(), DivConfiguration.Builder(mock()).build())
    )
    private val pager = DivPager(
        id = "pager",
        height = wrapContent(),
        layoutMode = percentage(80.0),
        items = listOf(aspectPage("first"), aspectPage("second"))
    )

    @Test
    fun `first measurement uses percentage page width for aspect height`() {
        bind(pager)

        measure()

        assertEquals(120, underTest.measuredHeight)
    }

    @Test
    fun `first measurement reserves neighbour width before calculating aspect height`() {
        bind(pager.copy(layoutMode = DivPagerLayoutMode.NeighbourPageSize(
            DivNeighbourPageSize(neighbourPageWidth = DivFixedSize(
                value = constant(30L), unit = constant(DivSizeUnit.PX)
            ))
        )))

        measure()

        assertEquals(120, underTest.measuredHeight)
    }

    @Test
    fun `first measurement uses new page percentage when rebound at the same viewport size`() {
        bind(pager)
        measure()
        layout()

        bind(pager.copy(layoutMode = percentage(60.0)))
        measure()

        assertEquals(90, underTest.measuredHeight)
    }

    @Test
    fun `first measurement uses new viewport width before layout catches up`() {
        bind(pager)
        measure()
        layout()

        measure(width = 400)

        assertEquals(160, underTest.measuredHeight)
    }

    @Test
    fun `height includes a taller neighbour when viewport size is unchanged after layout`() {
        bind(pager.copy(
            defaultItem = constant(1L),
            items = listOf(container(height = fixedPx(70)), container(height = fixedPx(50)))
        ))
        measure()
        layout()

        pagerView().viewPager.viewTreeObserver.dispatchOnPreDraw()
        measure()

        assertEquals(70, underTest.measuredHeight)
    }

    @Test
    fun `width includes a wider neighbour when vertical viewport size is unchanged after layout`() {
        bind(pager.copy(
            orientation = constant(DivPager.Orientation.VERTICAL),
            width = wrapContent(),
            height = fixedPx(300),
            defaultItem = constant(1L),
            items = listOf(container(width = fixedPx(200)), container(width = fixedPx(120)))
        ))
        underTest.measure(makeUnspecifiedSpec(), makeExactSpec(300))
        layout()

        pagerView().viewPager.viewTreeObserver.dispatchOnPreDraw()
        underTest.measure(makeUnspecifiedSpec(), makeExactSpec(300))

        assertEquals(200, underTest.measuredWidth)
    }

    @Test
    fun `first measurement preserves intrinsic width of content sized page`() {
        bind(pager.copy(
            layoutMode = DivPagerLayoutMode.PageContentSize(DivPageContentSize()),
            items = listOf(container(
                id = "first",
                width = DivSize.WrapContent(DivWrapContentSize(constrained = constant(true))),
                items = listOf(container(width = fixedPx(120), height = fixedPx(100)))
            ))
        ))

        measure()

        assertEquals(120, underTest.findViewWithTag<View>("first").measuredWidth)
    }

    @Test
    fun `page width is updated during measurement when fixed height pager has bounded width`() {
        bind(pager.copy(
            height = fixedPx(180),
            items = listOf(container(
                id = "first",
                items = listOf(container(width = fixedPx(300), height = fixedPx(1)))
            ))
        ))

        pagerView().measure(makeAtMostSpec(300), makeExactSpec(180))

        assertEquals(240, underTest.findViewWithTag<View>("first").measuredWidth)
    }

    @Test
    fun `page has new dimensions on first layout when exact sized pager is rebound`() {
        val fixedPager = pager.copy(height = fixedPx(180))
        bind(fixedPager)
        measure()
        layout()

        bind(fixedPager.copy(layoutMode = percentage(60.0)))
        measure()
        layout()

        val page = underTest.findViewWithTag<View>("first")
        assertEquals(Size(180, 90), Size(page.width, page.height))
    }

    @Test
    fun `overflowing vertical page stays end aligned when its vertical alignment changes`() {
        val pageModel = Div.Container(DivContainer(
            id = "page",
            width = fixedPx(200),
            height = fixedPx(100),
            alignmentVertical = alignmentVerticalExpression("@{page_alignment}"),
            items = emptyList(),
        ))
        val model = pager.copy(
            orientation = constant(DivPager.Orientation.VERTICAL),
            crossAxisAlignment = constant(DivPager.ItemAlignment.END),
            width = fixedPx(120),
            height = fixedPx(300),
            layoutMode = percentage(100.0),
            items = listOf(pageModel),
        )
        underTest.setData(
            data(Div.Pager(model), variables = listOf(variable("page_alignment", "top"))),
            DivDataTag("pager"),
        )
        underTest.measure(makeExactSpec(120), makeExactSpec(300))
        layout()
        val page = underTest.findViewWithTag<View>("page")
        val wrapper = page.parent as View
        assertEquals(-80f, page.x + wrapper.x)

        assertNull(underTest.setVariable("page_alignment", "bottom"))
        ShadowLooper.idleMainLooper()
        underTest.measure(makeExactSpec(120), makeExactSpec(300))
        layout()

        assertEquals(200f, page.y)
        assertEquals(-80f, page.x + wrapper.x)
    }

    @Test
    fun `bound page follows changes to pager cross axis alignment`() {
        bindOverflowPager(pagerAlignment = itemAlignmentExpression("@{pager_alignment}"))
        layoutOverflowPager()
        val page = underTest.findViewWithTag<View>("page")
        assertEquals(0f, pageX(page))

        assertNull(underTest.setVariable("pager_alignment", "end"))
        ShadowLooper.idleMainLooper()
        layoutOverflowPager()

        assertSame(page, underTest.findViewWithTag<View>("page"))
        assertEquals(-80f, pageX(page))
    }

    @Test
    fun `bound page keeps explicit alignment when pager alignment changes`() {
        bindOverflowPager(
            pageAlignment = DivAlignmentHorizontal.CENTER,
            pagerAlignment = itemAlignmentExpression("@{pager_alignment}"),
        )
        layoutOverflowPager()
        val page = underTest.findViewWithTag<View>("page")

        assertNull(underTest.setVariable("pager_alignment", "end"))
        ShadowLooper.idleMainLooper()
        layoutOverflowPager()

        assertEquals(-40f, pageX(page))
    }

    @Test
    fun `right aligned overflow stays at right edge when switching to RTL without remeasure`() {
        val appInfo = underTest.context.applicationInfo
        val appFlags = appInfo.flags
        appInfo.flags = appFlags or ApplicationInfo.FLAG_SUPPORTS_RTL
        try {
            bindOverflowPager(pageAlignment = DivAlignmentHorizontal.RIGHT)
            layoutOverflowPager()
            val page = underTest.findViewWithTag<View>("page")
            val wrapper = page.parent as View
            assertEquals(-80f, pageX(page))

            wrapper.layoutDirection = View.LAYOUT_DIRECTION_RTL
            wrapper.layout(120 - wrapper.measuredWidth, wrapper.top, 120, wrapper.bottom)

            assertEquals(View.LAYOUT_DIRECTION_RTL, wrapper.layoutDirection)
            assertEquals(-80f, pageX(page))
        } finally {
            appInfo.flags = appFlags
        }
    }

    @Test
    fun `bound page follows unchanged end alignment on new cross axis`() {
        val model = pager.copy(
            orientation = Expression.MutableExpression(
                expressionKey = "orientation",
                rawExpression = "@{pager_orientation}",
                converter = DivPager.Orientation::fromString,
                validator = { true },
                logger = { throw it },
                typeHelper = TypeHelper.from(DivPager.Orientation.HORIZONTAL) {
                    it is DivPager.Orientation
                },
            ),
            crossAxisAlignment = constant(DivPager.ItemAlignment.END),
            width = fixedPx(120),
            height = fixedPx(120),
            layoutMode = percentage(100.0),
            items = listOf(container(id = "page", width = fixedPx(200), height = fixedPx(200))),
        )
        underTest.setData(
            data(Div.Pager(model), variables = listOf(variable("pager_orientation", "vertical"))),
            DivDataTag("pager"),
        )
        underTest.measure(makeExactSpec(120), makeExactSpec(120))
        layout()
        val page = underTest.findViewWithTag<View>("page")

        assertNull(underTest.setVariable("pager_orientation", "horizontal"))
        ShadowLooper.idleMainLooper()
        underTest.measure(makeExactSpec(120), makeExactSpec(120))
        layout()

        assertEquals(ViewPager2.ORIENTATION_HORIZONTAL, pagerView().orientation)
        assertSame(page, underTest.findViewWithTag<View>("page"))
        assertEquals(-80f, page.y + (page.parent as View).y)
        assertEquals(0f, pageX(page))
    }

    @Test
    fun `center puts a rebound and an already bound page at the same position`() {
        val model = pager.copy(
            orientation = constant(DivPager.Orientation.VERTICAL),
            crossAxisAlignment = itemAlignmentExpression("@{pager_alignment}"),
            width = fixedPx(120),
            height = fixedPx(300),
            layoutMode = percentage(100.0),
            items = listOf(container(id = "page", width = fixedPx(80), height = fixedPx(100))),
        )
        underTest.setData(
            data(Div.Pager(model), variables = listOf(variable("pager_alignment", "start"))),
            DivDataTag("pager"),
        )
        layoutOverflowPager()
        val page = underTest.findViewWithTag<View>("page")

        assertNull(underTest.setVariable("pager_alignment", "center"))
        ShadowLooper.idleMainLooper()
        layoutOverflowPager()
        val updatedY = page.y
        assertEquals(20f, pageX(page))

        bind(model.copy(crossAxisAlignment = constant(DivPager.ItemAlignment.CENTER)))
        layoutOverflowPager()

        val reboundPage = underTest.findViewWithTag<View>("page")
        assertEquals(updatedY, reboundPage.y)
        assertEquals(0f, reboundPage.y)
        assertEquals(20f, pageX(reboundPage))
    }

    private fun bindOverflowPager(
        pageAlignment: DivAlignmentHorizontal? = null,
        pagerAlignment: Expression<DivPager.ItemAlignment> = constant(DivPager.ItemAlignment.START),
    ) {
        val model = pager.copy(
            orientation = constant(DivPager.Orientation.VERTICAL),
            crossAxisAlignment = pagerAlignment,
            width = fixedPx(120),
            height = fixedPx(300),
            layoutMode = percentage(100.0),
            items = listOf(container(
                id = "page",
                width = fixedPx(200),
                height = fixedPx(100),
                alignmentHorizontal = pageAlignment,
            )),
        )
        underTest.setData(
            data(Div.Pager(model), variables = listOf(variable("pager_alignment", "start"))),
            DivDataTag("pager"),
        )
    }

    private fun layoutOverflowPager() {
        underTest.measure(makeExactSpec(120), makeExactSpec(300))
        layout()
    }

    private fun pageX(page: View) = page.x + (page.parent as View).x

    private fun bind(model: DivPager) {
        underTest.setData(data(Div.Pager(model)), DivDataTag("pager"))
    }

    private fun measure(width: Int = 300) {
        underTest.measure(makeExactSpec(width), makeUnspecifiedSpec())
    }

    private fun layout() {
        underTest.layout(0, 0, underTest.measuredWidth, underTest.measuredHeight)
    }

    private fun pagerView(): DivPagerView = underTest.findViewWithTag("pager")

    private fun percentage(value: Double) = DivPagerLayoutMode.PageSize(
        DivPageSize(pageWidth = DivPercentageSize(value = constant(value)))
    )

    private fun fixedPx(value: Int) = DivSize.Fixed(
        DivFixedSize(value = constant(value.toLong()), unit = constant(DivSizeUnit.PX))
    )

    private fun aspectPage(id: String) = Div.Container(DivContainer(
        id = id,
        height = wrapContent(),
        aspect = DivAspect(ratio = constant(2.0)),
        items = emptyList()
    ))
}
