package com.yandex.div.compose.demo

import com.yandex.div.compose.demo.settings.SettingsRepository
import com.yandex.div.compose.demo.settings.SettingsStorage
import com.yandex.div.compose.demo.testing.ScenarioRepository

/**
 * The objects that the screens of the demo share. A host creates them once for the process:
 * a view model outlives the screen it is created for and keeps the repositories it was given.
 */
class DemoDependencies internal constructor(settingsStorage: SettingsStorage) {
    internal val scenarioRepository = ScenarioRepository()
    internal val settingsRepository = SettingsRepository(settingsStorage)
}
