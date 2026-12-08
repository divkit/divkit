package com.yandex.div.parser.json

import com.yandex.div.core.annotations.ExperimentalApi
import com.yandex.div.core.json.JsonObject
import com.yandex.div.core.json.asJsonObject
import com.yandex.div.model.DivVariable
import org.json.JSONArray
import org.json.JSONObject
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertTrue

@OptIn(ExperimentalApi::class)
class OrgJsonParsingTest {

    @Test
    fun readsDeepOrgJsonDictWithoutOverflow() {
        var nested = JSONObject().put("number", 2.5)
        repeat(65_536) {
            nested = JSONObject().put("nested", nested)
        }
        val input = JSONObject("""
            {"log_id":"deep_dict","states":[{"state_id":0,"div":{"type":"text","text":"Test"}}]}
        """.trimIndent()).put("variables", JSONArray().put(
            JSONObject().put("type", "dict").put("name", "payload").put("value", nested)
        ))
        val errors = mutableListOf<Exception>()
        val parser = DivKitJsonParser.Builder().logger { errors.add(it) }.build()

        val data = parser.deserializeData(input.asJsonObject())

        val variable = assertIs<DivVariable.Dict>(data.variables?.single()).value
        assertEquals("payload", variable.name)
        assertTrue(assertIs<JsonObject>(variable.value.rawValue).containsKey("nested"))
        assertTrue(errors.isEmpty())
    }
}
