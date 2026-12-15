package com.yandex.div.runtime.storedvalue

import com.yandex.div.core.json.JsonArray
import com.yandex.div.core.json.JsonObject
import com.yandex.div.core.type.Color
import com.yandex.div.core.type.Url
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class StoredValuesStorageTest {

    private val repository = InMemoryRepository()
    private var currentTimeMillis = 1_000_000L
    private val underTest = StoredValuesStorage(repository) { currentTimeMillis }

    @Test
    fun `isStoredValueForCard returns true when scope equals card id`() {
        assertTrue(
            isStoredValueForCard(storedValueId = "card_cardId_stored_value_name", cardId = "cardId")
        )
    }

    @Test
    fun `isStoredValueForCard returns true when scope is empty and value has no scope`() {
        assertTrue(isStoredValueForCard(storedValueId = "stored_value_name", cardId = ""))
    }

    @Test
    fun `isStoredValueForCard returns false when scope does not equal card id`() {
        assertFalse(
            isStoredValueForCard(
                storedValueId = "card_cardId_stored_value_name",
                cardId = "anotherCardId"
            )
        )
    }

    @Test
    fun `isStoredValueForCard returns false when scope is empty and value has scope`() {
        assertFalse(
            isStoredValueForCard(storedValueId = "card_cardId_stored_value_name", cardId = "")
        )
    }

    @Test
    fun `values of every type survive a round trip`() {
        val values = listOf(
            StoredValue.StringStoredValue("string", "value"),
            StoredValue.IntegerStoredValue("integer", 42L),
            StoredValue.BooleanStoredValue("boolean", true),
            StoredValue.DoubleStoredValue("number", 1.5),
            StoredValue.ColorStoredValue("color", Color.parse("#FF00FF00")),
            StoredValue.UrlStoredValue("url", Url.create("https://example.com")),
            StoredValue.ArrayStoredValue("array", JsonArray("""[1,"two"]""")),
            StoredValue.DictStoredValue("dict", JsonObject("""{"key":"value"}""")),
        )

        values.forEach { underTest.setValue(
            it,
            lifetime = 60,
            StoredValueScope.Global,
            cardId = ""
        ) }

        values.forEach { value ->
            val restored = underTest.getValue(value.name, StoredValueScope.Global, cardId = "")
            assertEquals(value.getType(), restored?.getType())
            assertEquals(value.getValue().toString(), restored?.getValue().toString())
        }
    }

    @Test
    fun `relative URL survives a round trip`() {
        val value = StoredValue.UrlStoredValue("url", Url.createUnchecked("details/item?from=feed"))

        underTest.setValue(value, lifetime = 60, StoredValueScope.Global, cardId = "")

        assertEquals(value, underTest.getValue("url", StoredValueScope.Global, cardId = ""))
    }

    @Test
    fun `non-string URL values are rejected`() {
        for (value in listOf("true", "42", "null", "{}", "[]")) {
            repository.put("stored_value_url", JsonObject("""{"type":"url","value":$value}"""))

            assertFailsWith<StoredValueException>("value = $value") {
                underTest.getValue("url", StoredValueScope.Global, cardId = "")
            }
        }
    }

    @Test
    fun `card scoped value is not visible to other cards`() {
        underTest.setValue(
            StoredValue.StringStoredValue("name", "value"),
            60,
            StoredValueScope.Card,
            "card1"
        )

        assertEquals(
            StoredValue.StringStoredValue("name", "value"),
            underTest.getValue("name", StoredValueScope.Card, "card1"),
        )
        assertNull(underTest.getValue("name", StoredValueScope.Card, "card2"))
        assertNull(underTest.getValue("name", StoredValueScope.Global, ""))
    }

    @Test
    fun `expired value is removed`() {
        underTest.setValue(
            StoredValue.StringStoredValue("name", "value"),
            60,
            StoredValueScope.Global,
            ""
        )

        currentTimeMillis += 60_000L

        assertNull(underTest.getValue("name", StoredValueScope.Global, ""))
        assertTrue(repository.values.isEmpty())
    }

    @Test
    fun `expired legacy value is removed`() {
        repository.put(
            "stored_value_name",
            JsonObject(
                """{"type":"string","value":"value","expiration_time":${currentTimeMillis - 1}}"""
            ),
        )

        assertNull(underTest.getValue("name", StoredValueScope.Global, ""))
    }

    @Test
    fun `malformed value is reported`() {
        repository.put("stored_value_type", JsonObject("""{"type":"unknown","value":"value"}"""))
        repository.put("stored_value_value", JsonObject("""{"type":"integer","value":"value"}"""))
        repository.put(
            "stored_value_expiration",
            JsonObject("""{"type":"string","value":"","timestamp":"now","lifetime":1}""")
        )

        assertFailsWith<StoredValueException> { underTest.getValue(
            "type",
            StoredValueScope.Global,
            ""
        ) }
        assertFailsWith<StoredValueException> { underTest.getValue(
            "value",
            StoredValueScope.Global,
            ""
        ) }
        assertFailsWith<StoredValueException> { underTest.getValue(
            "expiration",
            StoredValueScope.Global,
            ""
        ) }
    }
}

private class InMemoryRepository : StoredValuesRepository {
    val values = mutableMapOf<String, JsonObject>()

    override fun get(id: String): JsonObject? = values[id]

    override fun put(id: String, value: JsonObject) {
        values[id] = value
    }

    override fun remove(id: String) {
        values.remove(id)
    }
}
