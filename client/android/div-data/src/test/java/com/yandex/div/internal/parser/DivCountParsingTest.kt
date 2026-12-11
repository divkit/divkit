package com.yandex.div.internal.parser

import com.yandex.div.data.DivParsingEnvironment
import com.yandex.div.evaluable.Evaluable
import com.yandex.div.json.ParsingErrorLogger
import com.yandex.div.json.ParsingException
import com.yandex.div.json.ParsingExceptionReason
import com.yandex.div.json.expressions.Expression
import com.yandex.div.json.expressions.ExpressionResolver
import com.yandex.div2.DivCount
import com.yandex.div2.DivData
import com.yandex.div2.DivFixedCount
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class DivCountParsingTest {
    @Test
    fun `repeat count from an inherited animator uses the supplied expression resolver`() {
        val countExpression = "@{getStoredIntegerValue('n', 1)}"
        val environment = DivParsingEnvironment(ParsingErrorLogger.ASSERT)
        environment.parseTemplates(JSONObject("""
            {
                "animated_text": {
                    "type": "text",
                    "text": "Text",
                    "animators": [
                        {
                            "type": "number_animator",
                            "id": "repeating",
                            "variable_name": "progress",
                            "duration": 100,
                            "end_value": 10,
                            "repeat_count": {"type": "fixed", "value": "$countExpression"}
                        },
                        {
                            "type": "number_animator",
                            "id": "default_count",
                            "variable_name": "progress",
                            "duration": 100,
                            "end_value": 10
                        }
                    ]
                }
            }
        """.trimIndent()))
        val data = DivData(environment, JSONObject("""
            {
                "log_id": "count_test",
                "states": [{"state_id": 0, "div": {"type": "animated_text"}}]
            }
        """.trimIndent()))
        val animators = requireNotNull(data.states.single().div.value().animators)
        val resolver = object : ExpressionResolver by ExpressionResolver.EMPTY {
            override fun <R, T : Any> get(
                expressionKey: String,
                rawExpression: String,
                evaluable: Evaluable,
                converter: Converter<R, T?>?,
                validator: ValueValidator<T>,
                fieldType: TypeHelper<T>,
                logger: ParsingErrorLogger,
            ): T {
                assertEquals(countExpression, rawExpression)
                assertEquals(TYPE_HELPER_INT, fieldType)
                @Suppress("UNCHECKED_CAST")
                return 3L as T
            }
        }
        val repeating = animators[0].value().repeatCount as DivCount.Fixed
        val default = animators[1].value().repeatCount as DivCount.Fixed
        assertEquals(3L, repeating.value.value.evaluate(resolver))
        assertEquals(1L, default.value.value.evaluate(resolver))
        val sameCount = DivCount.Fixed(DivFixedCount(Expression.constant(3L)))
        assertTrue(repeating.equals(sameCount, resolver, ExpressionResolver.EMPTY))
        assertFalse(repeating.equals(default, resolver, ExpressionResolver.EMPTY))
        val serializedCount = data.writeToJSON()
            .getJSONArray("states").getJSONObject(0).getJSONObject("div")
            .getJSONArray("animators").getJSONObject(0).getJSONObject("repeat_count")
        assertEquals(countExpression, serializedCount.getString("value"))
    }

    @Test
    fun `repeat count distinguishes a missing template from a text template`() {
        val environment = DivParsingEnvironment(ParsingErrorLogger.ASSERT)
        environment.parseTemplates(JSONObject("""{"label":{"type":"text","text":"Label"}}"""))

        val unknown = assertThrows(ParsingException::class.java) {
            DivCount(environment, JSONObject("""{"type":"unknown_count"}"""))
        }
        val wrongType = assertThrows(ParsingException::class.java) {
            DivCount(environment, JSONObject("""{"type":"label"}"""))
        }

        assertEquals(ParsingExceptionReason.MISSING_TEMPLATE, unknown.reason)
        assertEquals(ParsingExceptionReason.TYPE_MISMATCH, wrongType.reason)
    }
}
