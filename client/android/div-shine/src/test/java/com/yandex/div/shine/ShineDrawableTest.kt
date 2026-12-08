package com.yandex.div.shine

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.PorterDuff
import android.graphics.PorterDuffColorFilter
import android.graphics.RectF
import org.junit.Test
import org.junit.runner.RunWith
import org.mockito.kotlin.any
import org.mockito.kotlin.anyOrNull
import org.mockito.kotlin.argThat
import org.mockito.kotlin.mock
import org.mockito.kotlin.verify
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class ShineDrawableTest {

    @Test
    fun `color filter is applied to source bitmap`() {
        val drawable = ShineDrawable(
            sourceBitmap = Bitmap.createBitmap(1, 1, Bitmap.Config.ARGB_8888),
            initialConfig = ShineDrawable.Config(
                enabled = true,
                colors = intArrayOf(Color.TRANSPARENT, Color.WHITE),
                locations = floatArrayOf(0f, 1f),
                angle = 0.0,
                duration = 1000,
                repeatDelay = 0,
                onCycleActionPerformer = {},
            ),
        )
        drawable.setBounds(0, 0, 1, 1)
        val colorFilter = PorterDuffColorFilter(Color.RED, PorterDuff.Mode.SRC_ATOP)
        val canvas = mock<Canvas>()

        drawable.colorFilter = colorFilter
        drawable.draw(canvas)

        verify(canvas).drawBitmap(
            any<Bitmap>(),
            anyOrNull(),
            any<RectF>(),
            argThat<Paint> { this.colorFilter === colorFilter },
        )
    }
}
