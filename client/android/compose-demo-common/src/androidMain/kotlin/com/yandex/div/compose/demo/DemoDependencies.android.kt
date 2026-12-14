package com.yandex.div.compose.demo

import android.content.Context
import com.yandex.div.compose.demo.settings.SharedPreferencesStorage

fun createDemoDependencies(context: Context): DemoDependencies =
    DemoDependencies(SharedPreferencesStorage(context.applicationContext))
