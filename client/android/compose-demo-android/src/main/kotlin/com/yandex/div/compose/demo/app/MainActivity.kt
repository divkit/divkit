package com.yandex.div.compose.demo.app

import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import com.yandex.div.compose.demo.MainView

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // MainView applies the system bar insets itself, as it does on iOS.
        // Its screens are light in any system theme, so the system bars always get dark icons.
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT),
            // Before API 26 the navigation buttons are always light and need a dark background.
            navigationBarStyle = SystemBarStyle.light(Color.TRANSPARENT, NAVIGATION_SCRIM),
        )
        setContent { MainView() }
    }
}

private val NAVIGATION_SCRIM = Color.argb(0x80, 0x1b, 0x1b, 0x1b)
