package com.yandex.div.model.value

import com.yandex.div.core.type.Url
import com.yandex.div.evaluable.Evaluable
import com.yandex.div.evaluable.EvaluationContext
import com.yandex.div.evaluable.Evaluator
import com.yandex.div.evaluable.ScopedStoredValueProvider
import com.yandex.div.evaluable.builtinFunctionProvider
import com.yandex.div.model.value.json.ANY_TO_URL_REFERENCE
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertIs

class UrlConverterTest {

    @Test
    fun validatesRawUrlsReturnedByExpressionVariables() {
        val destination = Url.wrap("https://example.org/a b")
        val evaluator = Evaluator(EvaluationContext(
            variableProvider = { if (it == "destination") destination else null },
            storedValueProvider = object : ScopedStoredValueProvider {
                override fun get(name: String, scope: String): Any? = null
            },
            functionProvider = builtinFunctionProvider,
            warningSender = { _, _ -> },
        ))
        val expression = Evaluable.prepare("@{destination}")

        val result = evaluator.eval<Any>(expression)

        assertIs<Url>(result)
        assertFailsWith<IllegalArgumentException> { ANY_TO_URL(result) }
        assertEquals(destination, ANY_TO_URL_REFERENCE(result))
    }
}
