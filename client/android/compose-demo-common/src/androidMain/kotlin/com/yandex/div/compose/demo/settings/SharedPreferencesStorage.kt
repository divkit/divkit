package com.yandex.div.compose.demo.settings

import android.content.Context

internal class SharedPreferencesStorage(context: Context) : SettingsStorage {
    private val preferences = context.getSharedPreferences("compose_demo_settings", Context.MODE_PRIVATE)

    override fun get(key: String): String? = preferences.getString(key, null)

    override fun put(key: String, value: String) = preferences.edit().putString(key, value).apply()
}
