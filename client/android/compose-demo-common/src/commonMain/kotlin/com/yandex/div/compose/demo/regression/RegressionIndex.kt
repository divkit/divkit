package com.yandex.div.compose.demo.regression

import com.yandex.div.compose.demo.hostPlatform
import com.yandex.div.compose.demo.resources.Res
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive

/**
 * The index comes from the shared test data, see `syncDemoResources` in `build.gradle.kts`.
 */
internal suspend fun loadBundledScenarios(): List<RegressionScenario> = withContext(Dispatchers.Default) {
    parseRegressionIndex(Res.readBytes("files/regression/index.json").decodeToString(), hostPlatform)
}

/**
 * Parses `index.json` of the regression test data: the scenarios of [platform], sorted by title.
 * On Android the scenarios that are automated there are left out, as in the native demo; the native
 * iOS playground shows every scenario of the platform.
 *
 * Only `title` and `file` are required. A scenario without `platforms` applies to every platform.
 *
 * @throws IllegalArgumentException if the index is not valid.
 */
internal fun parseRegressionIndex(json: String, platform: String): List<RegressionScenario> {
    val tests = (Json.parseToJsonElement(json) as? JsonObject)?.get("tests") as? JsonArray
        ?: throw IllegalArgumentException("The regression index has no 'tests' array")
    return tests
        .mapIndexed { position, test ->
            test as? JsonObject ?: throw IllegalArgumentException("Scenario #$position is not an object")
        }
        .filter { test -> test.strings("platforms").let { it.isEmpty() || platform in it } }
        .filterNot { test -> platform == ANDROID && platform in test.strings("automated") }
        .map { it.toScenario() }
        .sortedBy { it.title.lowercase() }
}

private fun JsonObject.toScenario(): RegressionScenario {
    val title = string("title") ?: throw IllegalArgumentException("A scenario has no title")
    return RegressionScenario(
        title = title,
        file = string("file") ?: throw IllegalArgumentException("Scenario '$title' has no file"),
        steps = strings("steps"),
        expectedResults = strings("expected_results"),
    )
}

private fun JsonObject.string(key: String): String? = (this[key] as? JsonPrimitive)?.stringOrNull

private fun JsonObject.strings(key: String): List<String> =
    (this[key] as? JsonArray).orEmpty().mapNotNull { (it as? JsonPrimitive)?.stringOrNull }

private val JsonPrimitive.stringOrNull: String? get() = if (isString) content else null

private const val ANDROID = "android"
