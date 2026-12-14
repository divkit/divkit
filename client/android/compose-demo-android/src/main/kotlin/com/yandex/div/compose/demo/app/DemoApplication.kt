package com.yandex.div.compose.demo.app

import android.app.Application
import com.yandex.div.compose.demo.DemoDependencies
import com.yandex.div.compose.demo.createDemoDependencies

class DemoApplication : Application() {
    val dependencies: DemoDependencies by lazy { createDemoDependencies(this) }
}
