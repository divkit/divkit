package com.yandex.div.model.value

import com.yandex.div.evaluable.Evaluable
import com.yandex.div.evaluable.EvaluationContext
import com.yandex.div.evaluable.Evaluator
import com.yandex.div.evaluable.ScopedStoredValueProvider
import com.yandex.div.evaluable.function.GeneratedBuiltinFunctionProvider
import com.yandex.div.model.value.json.ANY_TO_URL_REFERENCE
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

class UrlConverterTest {

    @Test
    fun validatesUrlsReturnedByEvaluator() {
        val evaluator = Evaluator(EvaluationContext(
            variableProvider = { null },
            storedValueProvider = object : ScopedStoredValueProvider {
                override fun get(name: String, scope: String): Any? = null
            },
            functionProvider = GeneratedBuiltinFunctionProvider,
            warningSender = { _, _ -> },
        ))
        val expression = Evaluable.prepare("@{toUrl('https://example.org/a b')}")

        val result = evaluator.eval<Any>(expression)

        assertFailsWith<IllegalArgumentException> { ANY_TO_URL(result) }
        assertEquals("https://example.org/a b", ANY_TO_URL_REFERENCE(result).toString())
    }
}
