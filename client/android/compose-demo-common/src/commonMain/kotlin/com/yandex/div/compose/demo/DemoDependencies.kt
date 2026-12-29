package com.yandex.div.compose.demo

import com.yandex.div.compose.demo.card.CardRepository
import com.yandex.div.compose.demo.settings.SettingsRepository
import com.yandex.div.compose.demo.settings.SettingsStorage
import com.yandex.div.compose.demo.testing.ScenarioRepository
import com.yandex.div.compose.divConfiguration
import com.yandex.div.network.ktor.KtorNetworkClient
import io.ktor.client.HttpClient
import io.ktor.client.plugins.HttpTimeout
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.IO

/**
 * The objects that the screens of the demo share. A host creates them once for the process:
 * a view model outlives the screen it is created for and keeps the repositories it was given.
 */
class DemoDependencies internal constructor(settingsStorage: SettingsStorage) {
    // Ktor finds the engine among the dependencies of the platform, so the client is the same on every platform.
    private val httpClient = HttpClient {
        // See KtorNetworkClient: reads of a body block the threads of Dispatchers.IO.
        engine { dispatcher = Dispatchers.IO.limitedParallelism(ENGINE_PARALLELISM) }
        install(HttpTimeout) { requestTimeoutMillis = REQUEST_TIMEOUT_MS }
    }

    internal val cardRepository = CardRepository(httpClient)
    internal val scenarioRepository = ScenarioRepository()
    internal val settingsRepository = SettingsRepository(settingsStorage)
    internal val divConfiguration = divConfiguration {
        networkClient = KtorNetworkClient(httpClient)
    }
}

private const val ENGINE_PARALLELISM = 64
private const val REQUEST_TIMEOUT_MS = 15_000L
