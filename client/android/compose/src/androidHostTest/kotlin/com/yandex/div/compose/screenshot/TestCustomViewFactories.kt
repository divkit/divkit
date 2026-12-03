package com.yandex.div.compose.screenshot

import android.graphics.drawable.GradientDrawable
import android.os.SystemClock
import android.widget.Chronometer
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.viewinterop.AndroidView
import com.yandex.div.compose.custom.DivCustomEnvironment
import com.yandex.div.compose.custom.DivCustomViewFactory

internal val testCustomViewFactories: Map<String, DivCustomViewFactory> = mapOf(
    "old_custom_card_1" to CustomTextViewFactory("Hi! I'm old card!"),
    "old_custom_card_2" to CustomTextViewFactory("Hi! I'm old as well!"),
    "new_custom_card_1" to ChronometerViewFactory(),
    "new_custom_card_2" to ChronometerViewFactory(),
    "new_custom_container_1" to CustomContainerViewFactory(),
)

private class CustomTextViewFactory(private val text: String) : DivCustomViewFactory {
    @Composable
    override fun Content(modifier: Modifier, environment: DivCustomEnvironment) {
        Box(
            modifier = modifier,
            contentAlignment = Alignment.CenterStart
        ) {
            BasicText(text = text)
        }
    }
}

private class ChronometerViewFactory : DivCustomViewFactory {
    @Composable
    override fun Content(modifier: Modifier, environment: DivCustomEnvironment) {
        AndroidView(
            factory = { context ->
                Chronometer(context).apply {
                    setPadding(30, 30, 30, 30)
                    val gd = GradientDrawable()
                    gd.orientation = GradientDrawable.Orientation.BL_TR
                    gd.colors = intArrayOf(
                        -0xFF0000, -0xFF7F00, -0xF00F00,
                        -0x00FF00, -0x0000FF, -0x2E2B5F, -0x8B00FF,
                    )
                    background = gd
                    textSize = 20f
                }
            },
            modifier = modifier,
            update = { view ->
                view.apply {
                    base = SystemClock.elapsedRealtime()
                    start()
                }
            },
        )
    }
}

private class CustomContainerViewFactory : DivCustomViewFactory {
    @Composable
    override fun Content(modifier: Modifier, environment: DivCustomEnvironment) {
        Column(modifier = modifier) { environment.items() }
    }
}
