package com.yandex.div.compose.demo.settings

import platform.Foundation.NSUserDefaults

internal class UserDefaultsStorage(private val defaults: NSUserDefaults) : SettingsStorage {
    override fun get(key: String): String? = defaults.stringForKey(key)

    override fun put(key: String, value: String) = defaults.setObject(value, forKey = key)
}
