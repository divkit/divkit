package com.yandex.div.internal.storedvalues

import com.yandex.div.core.json.JsonObject
import com.yandex.div.data.StoredValue.IntegerStoredValue
import com.yandex.div.data.StoredValue.StringStoredValue
import com.yandex.div.storage.InMemoryStoredValuesRepository
import org.json.JSONException
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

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
