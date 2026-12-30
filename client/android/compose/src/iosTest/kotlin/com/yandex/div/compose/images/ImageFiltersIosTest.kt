package com.yandex.div.compose.images

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.asComposeImageBitmap
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.renderComposeScene
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import org.jetbrains.skia.Bitmap
import org.jetbrains.skia.Color
import org.jetbrains.skia.IRect
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals
import kotlin.test.assertTrue

class ImageFiltersIosTest {

    @Test
    fun `mirror reverses the pixels of every row`() {
        val image = listOf(
            listOf(Color.RED, Color.GREEN, Color.BLUE),
            listOf(Color.WHITE, Color.BLACK, Color.YELLOW),
        )

        assertEquals(
            listOf(
                listOf(Color.BLUE, Color.GREEN, Color.RED),
                listOf(Color.YELLOW, Color.BLACK, Color.WHITE),
            ),
            draw(image, ImageFilters(mirror = true)),
        )
    }

    @Test
    fun `blur keeps a uniform image unchanged up to its edges`() {
        val image = List(IMAGE_HEIGHT) { List(IMAGE_WIDTH) { UNIFORM_COLOR } }

        assertEquals(image, draw(image, ImageFilters(blurRadius = 6.dp)))
    }

    @Test
    fun `blur softens a hard edge inside the image`() {
        val row = draw(hardEdge(), ImageFilters(blurRadius = 2.dp)).first()

        assertEquals(Color.BLACK, row.first())
        assertEquals(Color.WHITE, row.last())
        val lastDark = Color.getR(row[IMAGE_WIDTH / 2 - 1])
        val firstLight = Color.getR(row[IMAGE_WIDTH / 2])
        assertTrue(lastDark > 0, "The dark side of the edge is still black")
        assertTrue(firstLight < 0xFF, "The light side of the edge is still white")
        assertTrue(lastDark < firstLight, "The edge is inverted: $lastDark, $firstLight")
    }

    @Test
    fun `blur radius is scaled by density`() {
        val scaledByDensity = draw(hardEdge(), ImageFilters(blurRadius = 2.dp), density = 2f)

        assertEquals(draw(hardEdge(), ImageFilters(blurRadius = 4.dp)), scaledByDensity)
        assertNotEquals(draw(hardEdge(), ImageFilters(blurRadius = 2.dp)), scaledByDensity)
    }

    @Test
    fun `image is not blurred without a layer`() {
        val image = hardEdge()

        assertEquals(image, draw(image, ImageFilters(blurRadius = 2.dp), useBlurLayer = false))
    }

    @OptIn(ExperimentalComposeUiApi::class)
    private fun draw(
        rows: List<List<Int>>,
        filters: ImageFilters,
        density: Float = 1f,
        useBlurLayer: Boolean = true,
    ): List<List<Int>> {
        val width = rows.first().size
        val height = rows.size
        val image = bitmapOf(rows).asComposeImageBitmap()
        val result = renderComposeScene(width, height, Density(density)) {
            val blurLayer = if (useBlurLayer) rememberGraphicsLayer() else null
            Box(
                Modifier.fillMaxSize().drawBehind {
                    drawFilteredImage(filters, size, blurLayer) { imageSize ->
                        drawImage(
                            image = image,
                            dstSize = IntSize(imageSize.width.toInt(), imageSize.height.toInt()),
                        )
                    }
                }
            )
        }
        val bitmap = Bitmap.makeFromImage(result)
        return List(height) { y -> List(width) { x -> bitmap.getColor(x, y) } }
    }

    private fun bitmapOf(rows: List<List<Int>>): Bitmap {
        val bitmap = Bitmap()
        check(bitmap.allocN32Pixels(rows.first().size, rows.size))
        rows.forEachIndexed { y, row ->
            row.forEachIndexed { x, color -> bitmap.erase(color, IRect.makeXYWH(x, y, 1, 1)) }
        }
        return bitmap.setImmutable()
    }

    private fun hardEdge(): List<List<Int>> {
        val row = List(IMAGE_WIDTH) { x -> if (x < IMAGE_WIDTH / 2) Color.BLACK else Color.WHITE }
        return List(IMAGE_HEIGHT) { row }
    }
}

private const val IMAGE_WIDTH = 32
private const val IMAGE_HEIGHT = 4
private const val UNIFORM_COLOR = 0xFF336699.toInt()
