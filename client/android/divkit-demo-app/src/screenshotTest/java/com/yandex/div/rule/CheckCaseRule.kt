package com.yandex.div.rule

import com.yandex.div.core.json.JsonArray
import com.yandex.div.core.json.JsonObject
import com.yandex.test.rules.SimpleStatement
import org.junit.Assert
import org.junit.Assume
import org.junit.rules.TestRule
import org.junit.runner.Description
import org.junit.runners.model.Statement

class CheckCaseRule(private val case: JsonObject) : TestRule {

    override fun apply(base: Statement, description: Description): Statement = SimpleStatement {
        case.checkField<String>(DESCRIPTION_FIELD)
        case.checkField<JsonArray>(PLATFORMS_FIELD)

        checkPlatformSupported(case)

        base.evaluate()
    }

    private fun checkPlatformSupported(json: JsonObject) {
        val platforms = json.getArray(PLATFORMS_FIELD)
        Assume.assumeTrue(
            "Skipping test, '$VALUE_PLATFORM_ANDROID' not listed as target platform",
            platforms.contains(VALUE_PLATFORM_ANDROID)
        )
    }

    companion object {
        private inline fun <reified T> JsonObject.checkField(field: String) {
            Assert.assertTrue(
                "In test file '$field' field was not found",
                has(field)
            )
            Assert.assertTrue(
                "In test file '$DESCRIPTION_FIELD' is not ${T::class.simpleName}",
                get(field) is T
            )
        }

        private const val PLATFORMS_FIELD = "platforms"
        private const val DESCRIPTION_FIELD = "description"

        private const val VALUE_PLATFORM_ANDROID = "android"
    }
}
