package com.yandex.div.core.util.bitmap.blur

import androidx.core.graphics.createBitmap
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.runner.RunWith
import kotlin.test.Test
import kotlin.test.assertEquals

@RunWith(AndroidJUnit4::class)
class LowApiBitmapEffectHelperTest {

    private val helper = LowApiBitmapEffectHelper(ApplicationProvider.getApplicationContext())

    @Test
    fun `big radius blur keeps size of low bitmap thinner than downscale factor`() {
        val result = blur(width = 100, height = 1, radius = 30f)

        assertEquals(100, result.width)
        assertEquals(1, result.height)
    }

    @Test
    fun `big radius blur keeps size of narrow bitmap thinner than downscale factor`() {
        val result = blur(width = 1, height = 100, radius = 30f)

        assertEquals(1, result.width)
        assertEquals(100, result.height)
    }

    @Test
    fun `big radius blur downscales bitmap to one pixel shorter side`() {
        val result = blur(width = 100, height = 2, radius = 75f)

        assertEquals(50, result.width)
        assertEquals(1, result.height)
    }

    private fun blur(width: Int, height: Int, radius: Float) =
        helper.blurBitmap(createBitmap(width, height), radius)
}
