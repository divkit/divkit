package com.yandex.div.internal.parser

import android.net.Uri
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.yandex.div.evaluable.Evaluable
import com.yandex.div.evaluable.EvaluationContext
import com.yandex.div.evaluable.Evaluator
import com.yandex.div.evaluable.function.GeneratedBuiltinFunctionProvider
import org.junit.runner.RunWith
import kotlin.test.Test
import kotlin.test.assertEquals

@RunWith(AndroidJUnit4::class)
class ParsingConvertersTest {
    @Test
    fun `URL from the public evaluator converts to Android Uri`() {
        val evaluator = Evaluator(
            EvaluationContext(
                variableProvider = { null },
                storedValueProvider = { null },
                functionProvider = GeneratedBuiltinFunctionProvider,
                warningSender = { _, _ -> },
            ),
        )
        val expression = Evaluable.prepare("@{toUrl('https://example.org')}")

        val result = ANY_TO_URI(evaluator.eval<Any>(expression))

        assertEquals(Uri.parse("https://example.org"), result)
    }
}
