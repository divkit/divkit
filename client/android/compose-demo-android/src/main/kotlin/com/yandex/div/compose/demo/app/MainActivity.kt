package com.yandex.div.compose.demo.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import com.yandex.div.compose.demo.MainView

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // MainView applies the system bar insets itself, as it does on iOS.
        enableEdgeToEdge()
        setContent { MainView() }
    }
}
