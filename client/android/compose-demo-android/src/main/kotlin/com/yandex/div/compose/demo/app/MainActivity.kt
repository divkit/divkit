package com.yandex.div.compose.demo.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import com.yandex.div.compose.demo.MainView
import com.yandex.div.compose.demo.SystemBars

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val dependencies = (application as DemoApplication).dependencies
        // MainView applies the system bar insets itself, as it does on iOS.
        SystemBars(this).followTheme(dependencies)
        setContent { MainView(dependencies) }
    }
}
