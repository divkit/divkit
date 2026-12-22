package com.yandex.div.serialization

import com.yandex.div2.DivCustom
import org.json.JSONObject
import org.mockito.kotlin.any
import org.mockito.kotlin.doAnswer
import org.mockito.kotlin.mock
import org.mockito.kotlin.verify
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNotNull

class ExternalObjectInteropTest {

    @Test
    fun `null from a Java deserializer is retained as a failure`() {
        val errors = mutableListOf<Exception>()
        val matcher = ExternalObjectMatcher<String> { _, _, _, _ -> true }
        val callback = mock<Deserializer<JSONObject, String>> {
            on { deserialize(any(), any()) } doAnswer { null }
        }
        val data = DivKitJsonParser.Builder()
            .logger { errors += it }
            .externalObjectParser(matcher, callback)
            .build()
            .deserializeData(JSONObject("""
                {"log_id":"test","states":[{"state_id":0,"div":{
                    "type":"custom","custom_type":"ad","custom_props":{}
                }}]}
            """.trimIndent()))
        val model = assertIs<DivCustom>(data.states.single().div.value())
        val props = assertNotNull(model.externalCustomProps)
        val error = assertIs<IllegalStateException>(
            props.getParsedSafely<String>().exceptionOrNull()
        )
        assertEquals("External object deserializer must return a non-null value", error.message)
        assertEquals(listOf<Exception>(error), errors)
        assertEquals(errors, data.parsingErrors)
        verify(callback).deserialize(any(), any())
    }
}
