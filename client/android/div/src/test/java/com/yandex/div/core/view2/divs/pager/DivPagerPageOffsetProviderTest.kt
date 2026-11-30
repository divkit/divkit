package com.yandex.div.core.view2.divs.pager

import com.yandex.div2.DivPager.ItemAlignment
import org.mockito.kotlin.doReturn
import org.mockito.kotlin.mock
import kotlin.test.Test
import kotlin.test.assertEquals

class DivPagerPageOffsetProviderTest {

    @Test
    fun `last page is aligned to the end while pages before its neighbour are not laid out`() {
        val provider = offsetProvider(
            parentSize = 720,
            itemSpacing = 12f,
            padding = 24f,
            itemCount = 6,
            laidOutPageSizes = mapOf(4 to 300f, 5 to 300f),
        )

        assertEquals(
            -186f,
            provider.getPageOffset(position = 0f, pagePosition = 5, isOverlap = false),
        )
    }

    @Test
    fun `small content stays aligned to the start while next pages are not laid out`() {
        val provider = offsetProvider(
            parentSize = 360,
            itemSpacing = 8f,
            padding = 16f,
            itemCount = 5,
            laidOutPageSizes = mapOf(0 to 150f, 1 to 40f, 2 to 20f),
        )

        assertEquals(
            -14f,
            provider.getPageOffset(position = 0f, pagePosition = 1, isOverlap = false),
        )
    }

    private fun offsetProvider(
        parentSize: Int,
        itemSpacing: Float,
        padding: Float,
        itemCount: Int,
        laidOutPageSizes: Map<Int, Float>,
    ): DivPagerPageOffsetProvider {
        val paddings = mock<DivPagerPaddingsHolder> {
            on { start } doReturn padding
            on { end } doReturn padding
        }
        val adapter = mock<DivPagerAdapter> {
            on { this.itemCount } doReturn itemCount
        }
        val sizeProvider = object :
            DivPagerPageSizeProvider(parentSize, paddings, ItemAlignment.CENTER) {
            override fun getItemSize(position: Int) = laidOutPageSizes[position]
        }
        return DivPagerPageOffsetProvider(
            parentSize,
            itemSpacing,
            sizeProvider,
            paddings,
            infiniteScroll = false,
            adapter,
            ItemAlignment.CENTER,
        )
    }
}
