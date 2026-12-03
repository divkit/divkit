package com.yandex.div.storage

import com.yandex.div.core.json.JsonObject
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertSame
import kotlin.test.assertTrue

class StoredValueEnvelopeStorageTest {
    private val repository = InMemoryStoredValuesRepository()
    private var now = 10_500L
    private val storage = StoredValueEnvelopeStorage(repository, { now })

    @Test
    fun writesGlobalAndCardValuesWithExistingKeysAndTimestampInSeconds() {
        val global = JsonObject("""{"value":"global"}""")
        val card = JsonObject("""{"value":"card"}""")

        storage.put("label", cardId = null, lifetime = 2L, envelope = global)
        storage.put("label", cardId = "one", lifetime = 3L, envelope = card)

        val storedGlobal = assertNotNull(repository.get("stored_value_label"))
        assertEquals("global", storedGlobal.getString("value"))
        assertEquals(10L, storedGlobal.getLong("timestamp"))
        assertEquals(2L, storedGlobal.getLong("lifetime"))

        val storedCard = assertNotNull(repository.get("card_one_stored_value_label"))
        assertEquals("card", storedCard.getString("value"))
        assertEquals(10L, storedCard.getLong("timestamp"))
        assertEquals(3L, storedCard.getLong("lifetime"))
    }

    @Test
    fun readsExistingGlobalAndCardValuesWithTheSameName() {
        val global = JsonObject("""{"value":"global"}""")
        val card = JsonObject("""{"value":"card"}""")
        repository.put("stored_value_label", global)
        repository.put("card_one_stored_value_label", card)

        assertSame(global, storage.get("label", cardId = null))
        assertSame(card, storage.get("label", cardId = "one"))
        assertNull(storage.get("label", cardId = "two"))
    }

    @Test
    fun filtersExistingCardAndGlobalKeys() {
        assertTrue(isStoredValueForCard("stored_value_label", ""))
        assertTrue(isStoredValueForCard("card_one_stored_value_label", "one"))
        assertFalse(isStoredValueForCard("card_one_stored_value_label", "two"))
        assertFalse(isStoredValueForCard("card_oneplus_stored_value_label", "one"))
        assertFalse(isStoredValueForCard("card_one_stored_value_label", ""))
        assertFalse(isStoredValueForCard("stored_value_label", "one"))
    }

    @Test
    fun removesNewlyWrittenCardEnvelopeAtTheExactLifetimeBoundary() {
        val envelope = JsonObject("""{"value":"card"}""")
        val key = "card_one_stored_value_label"
        storage.put("label", cardId = "one", lifetime = 1L, envelope = envelope)

        now = 10_999L
        val stored = assertNotNull(storage.get("label", cardId = "one"))
        assertEquals("card", stored.getString("value"))

        now = 11_000L
        assertNull(storage.get("label", cardId = "one"))
        assertNull(repository.get(key))
    }

    @Test
    fun removesLegacyGlobalEnvelopeAtTheExactMillisecondBoundary() {
        val envelope = JsonObject("""{"expiration_time":10501}""")
        val key = "stored_value_label"
        repository.put(key, envelope)

        assertSame(envelope, storage.get("label", cardId = null))

        now = 10_501L
        assertNull(storage.get("label", cardId = null))
        assertNull(repository.get(key))
    }

    @Test
    fun removesEnvelopeWhenLegacyTimeHasPassedAndModernLifetimeHasNot() {
        val key = "stored_value_label"
        repository.put(key, JsonObject("""{"timestamp":10,"lifetime":1,"expiration_time":10500}"""))

        assertNull(storage.get("label", cardId = null))
        assertNull(repository.get(key))
    }
}
