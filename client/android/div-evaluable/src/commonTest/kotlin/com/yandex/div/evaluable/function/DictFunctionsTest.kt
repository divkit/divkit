package com.yandex.div.evaluable.function

import com.yandex.div.core.json.JsonObject
import com.yandex.div.evaluable.Evaluable
import com.yandex.div.evaluable.EvaluableException
import com.yandex.div.evaluable.EvaluationContext
import com.yandex.div.evaluable.Evaluator
import com.yandex.div.evaluable.ScopedStoredValueProvider
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

class DictFunctionsTest {

    private val dict = JsonObject(
        """{"url":"invalid url","style":{"color":"invalid color"}}"""
    )

    private val evaluator = Evaluator(EvaluationContext(
        variableProvider = { if (it == "dict") dict else null },
        storedValueProvider = object : ScopedStoredValueProvider {
            override fun get(name: String, scope: String): Any? = null
        },
        functionProvider = GeneratedBuiltinFunctionProvider,
        warningSender = { _, _ -> },
    ))

    @Test
    fun `getOptUrlFromDict reports the fallback before the dictionary`() {
        assertUrlError("getOptUrlFromDict")
    }

    @Test
    fun `getDictOptUrl reports the fallback before the dictionary`() {
        assertUrlError("getDictOptUrl")
    }

    @Test
    fun `getOptColorFromDict reports the fallback before the dictionary`() {
        assertColorError("getOptColorFromDict")
    }

    @Test
    fun `getDictOptColor reports the fallback before the dictionary`() {
        assertColorError("getDictOptColor")
    }

    @Test
    fun `getColor omits the receiver from the error`() {
        assertError("dict.getColor('style', 'color')", "getColor('style', 'color')", COLOR_ERROR)
    }

    private fun assertUrlError(name: String) {
        assertError(
            "$name('https://example.org/%ZZ', dict, 'url')",
            "$name('https://example.org/%ZZ', <dict>, 'url')",
            "Unable to convert value to Url.",
        )
    }

    private fun assertColorError(name: String) {
        assertError(
            "$name('bad-color', dict, 'style', 'color')",
            "$name('bad-color', <dict>, 'style', 'color')",
            COLOR_ERROR,
        )
    }

    private fun assertError(expression: String, signature: String, reason: String) {
        val evaluable = Evaluable.prepare("@{$expression}")
        val failure = assertFailsWith<EvaluableException> { evaluator.eval<Any>(evaluable) }
        assertEquals("Failed to evaluate [$signature]. $reason", failure.message)
    }
}

private const val COLOR_ERROR = "Unable to convert value to Color, expected format #AARRGGBB."
