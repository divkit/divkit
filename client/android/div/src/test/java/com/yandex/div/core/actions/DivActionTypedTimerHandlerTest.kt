package com.yandex.div.core.actions

import androidx.test.ext.junit.runners.AndroidJUnit4
import com.yandex.div.core.view2.divs.divView
import com.yandex.div.data.DivParsingEnvironment
import com.yandex.div.evaluable.Evaluable
import com.yandex.div.internal.parser.Converter
import com.yandex.div.internal.parser.TypeHelper
import com.yandex.div.internal.parser.ValueValidator
import com.yandex.div.json.ParsingErrorLogger
import com.yandex.div.json.expressions.ExpressionResolver
import com.yandex.div2.Div
import com.yandex.div2.DivActionTimer
import com.yandex.div2.DivData
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import org.json.JSONObject
import org.junit.runner.RunWith
import org.mockito.kotlin.verify

@RunWith(AndroidJUnit4::class)
class DivActionTypedTimerHandlerTest {
    @Test
    fun `timer action from a template uses the id and command from its scope`() {
        val environment = DivParsingEnvironment(ParsingErrorLogger.ASSERT)
        environment.parseTemplates(JSONObject("""
            {
                "text_with_timer_action": {
                    "type": "text",
                    "text": "Timer",
                    "actions": [{
                        "log_id": "change_timer",
                        "typed": {"type": "timer", "id": "@{timer_id}", "action": "@{command}"}
                    }]
                },
                "derived_text": {"type": "text_with_timer_action"}
            }
        """.trimIndent()))
        val data = DivData(environment, JSONObject("""
            {"log_id": "timer_action_test", "states": [{"state_id": 0, "div": {"type": "derived_text"}}]}
        """.trimIndent()))
        val divText = (data.states.single().div as Div.Text).value
        val action = requireNotNull(requireNotNull(divText.actions).single().typed)
        val view = divView()
        val resolver = object : ExpressionResolver by view.expressionResolver {
            override fun <R, T : Any> get(
                expressionKey: String,
                rawExpression: String,
                evaluable: Evaluable,
                converter: Converter<R, T?>?,
                validator: ValueValidator<T>,
                fieldType: TypeHelper<T>,
                logger: ParsingErrorLogger,
            ): T {
                val result = when (rawExpression) {
                    "@{timer_id}" -> "ticker"
                    "@{command}" -> DivActionTimer.Action.RESET
                    else -> error("Unexpected expression: $rawExpression")
                }
                @Suppress("UNCHECKED_CAST")
                return result as T
            }
        }
        assertTrue(DivActionTypedTimerHandler().handleAction(null, action, view, resolver))
        verify(view).applyTimerCommand("ticker", "reset")

        val serialized = data.writeToJSON()
            .getJSONArray("states").getJSONObject(0).getJSONObject("div")
            .getJSONArray("actions").getJSONObject(0).getJSONObject("typed")
        assertEquals("@{timer_id}", serialized.getString("id"))
        assertEquals("@{command}", serialized.getString("action"))
    }
}
