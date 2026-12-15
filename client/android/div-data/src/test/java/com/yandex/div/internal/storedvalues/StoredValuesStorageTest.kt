package com.yandex.div.internal.storedvalues

import androidx.test.ext.junit.runners.AndroidJUnit4
import com.yandex.div.core.json.JsonObject
import com.yandex.div.core.type.Url
import com.yandex.div.data.StoredValue.IntegerStoredValue
import com.yandex.div.data.StoredValue.StringStoredValue
import com.yandex.div.data.StoredValue.UrlStoredValue
import com.yandex.div.storage.InMemoryStoredValuesRepository
import org.json.JSONException
import org.junit.runner.RunWith
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

@RunWith(AndroidJUnit4::class)
class StoredValuesStorageTest {

    @Test
    fun `existing card record with string time fields preserves its integer value`() {
        val repository = InMemoryStoredValuesRepository()
        val storage = StoredValuesStorage(repository) { 10_999L }
        repository.put(
            "card_card_stored_value_value",
            JsonObject(
                """{"type":"integer","value":9007199254740993,"timestamp":"10","lifetime":"1"}"""
            )
        )

        val value = storage.getValue("value", StoredValueScope.Card, "card")

        assertEquals(IntegerStoredValue("value", 9_007_199_254_740_993L), value)
    }

    @Test
    fun `reads the exact URL string from an old record`() {
        val url = "div-action://set_state?state_id=0%2Fdetails"
        val repository = InMemoryStoredValuesRepository()
        val storage = StoredValuesStorage(repository) { 10_999L }
        repository.put(
            "stored_value_url",
            JsonObject("""{"type":"url","value":"$url","timestamp":"10","lifetime":"1"}"""),
        )

        val value = storage.getValue("url", StoredValueScope.Global, "")

        assertEquals(UrlStoredValue("url", Url.createUnchecked(url)), value)
    }

    @Test
    fun `stored relative URL is read verbatim`() {
        val repository = InMemoryStoredValuesRepository()
        val storage = StoredValuesStorage(repository)
        repository.put(
            "stored_value_url",
            JsonObject("""{"type":"url","value":"details/item?from=feed"}"""),
        )

        val value = storage.getValue("url", StoredValueScope.Global, "")

        assertEquals("details/item?from=feed", (value as UrlStoredValue).value.toString())
    }

    @Test
    fun `rejects non-string URL values before Android JSON can coerce them`() {
        val repository = InMemoryStoredValuesRepository()
        val storage = StoredValuesStorage(repository)

        for (value in listOf("null", "true", "42", "{}", "[]")) {
            repository.put("stored_value_url", JsonObject("""{"type":"url","value":$value}"""))

            assertFailsWith<StoredValueException>("value = $value") {
                storage.getValue("url", StoredValueScope.Global, "")
            }
        }
    }

    @Test
    fun `reading a current value converts Kotlin JSON to Android JSON once`() {
        val repository = InMemoryStoredValuesRepository()
        val storage = StoredValuesStorage(repository) { 10_999L }
        val source = JsonObject(
            """{"type":"string","value":"current","timestamp":10,"lifetime":1}"""
        )
        var conversions = 0
        val envelope = object : JsonObject by source {
            override fun asKtxJsonObject() = source.asKtxJsonObject().also { conversions++ }
        }
        repository.put("stored_value_value", envelope)

        val value = storage.getValue("value", StoredValueScope.Global, "card")

        assertEquals(StringStoredValue("value", "current"), value)
        assertEquals(1, conversions)
    }

    @Test
    fun `invalid time field still propagates JSON exception`() {
        val repository = InMemoryStoredValuesRepository()
        val storage = StoredValuesStorage(repository) { 1000L }
        repository.put(
            "stored_value_value",
            JsonObject("""{"type":"string","value":"old","expiration_time":null}""")
        )

        assertFailsWith<JSONException> {
            storage.getValue("value", StoredValueScope.Global, "card")
        }
    }

    @Test
    fun `legacy expiration time removes the envelope at its boundary`() {
        val repository = InMemoryStoredValuesRepository()
        val storage = StoredValuesStorage(repository) { 1000L }
        repository.put(
            "stored_value_value",
            JsonObject("""{"type":"string","value":"old","expiration_time":1000}""")
        )

        assertNull(storage.getValue("value", StoredValueScope.Global, "card"))
        assertNull(repository.get("stored_value_value"))
    }

    @Test
    fun `isStoredValueForCard() returns true when scope equals to card id`() {
        assertTrue(
            isStoredValueForCard(
                storedValueId = "card_cardId_stored_value_name",
                cardId = "cardId"
            )
        )
    }

    @Test
    fun `isStoredValueForCard() returns true when scope is empty and value has no scope`() {
        assertTrue(
            isStoredValueForCard(
                storedValueId = "stored_value_name",
                cardId = ""
            )
        )
    }

    @Test
    fun `isStoredValueForCard() returns false when scope does not equal to card id`() {
        assertFalse(
            isStoredValueForCard(
                storedValueId = "card_cardId_stored_value_name",
                cardId = "anotherCardId"
            )
        )
    }

    @Test
    fun `isStoredValueForCard() returns false when scope is empty and value has scope`() {
        assertFalse(
            isStoredValueForCard(
                storedValueId = "card_cardId_stored_value_name",
                cardId = ""
            )
        )
    }
}
