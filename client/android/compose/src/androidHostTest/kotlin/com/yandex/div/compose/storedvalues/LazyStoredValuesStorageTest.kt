package com.yandex.div.compose.storedvalues

import androidx.test.ext.junit.runners.AndroidJUnit4
import com.yandex.div.compose.TestReporter
import com.yandex.div.runtime.storedvalue.StoredValue
import com.yandex.div.runtime.storedvalue.StoredValueScope
import org.junit.runner.RunWith
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.time.Duration.Companion.minutes
import kotlin.time.ExperimentalTime
import kotlin.time.Instant
import kotlin.time.TestTimeSource
import kotlin.time.asClock

@OptIn(ExperimentalTime::class)
@RunWith(AndroidJUnit4::class)
class LazyStoredValuesStorageTest {
    private val reporter = TestReporter()
    private val repository = TestStoredValuesRepository()
    private val timeSource = TestTimeSource()

    private val storage = LazyStoredValuesStorage(
        cardId = "test",
        clock = timeSource.asClock(origin = Instant.fromEpochMilliseconds(0)),
        reporter = reporter,
        repository = lazy { repository }
    )

    @Test
    fun `getValue() returns null if value is not present`() {
        assertNull(getValue("unknown"))
    }

    @Test
    fun `setValue() sets string value`() {
        storage.setValue(
            value = StoredValue.StringStoredValue(name = "value", value = "stored value"),
            scope = StoredValueScope.Global,
            lifetime = ONE_HOUR
        )

        assertEquals("stored value", getValue("value"))
    }

    @Test
    fun `setValue() sets double value`() {
        storage.setValue(
            value = StoredValue.DoubleStoredValue(name = "value", value = 123.45),
            scope = StoredValueScope.Global,
            lifetime = ONE_HOUR
        )

        assertEquals(123.45, getValue("value"))
    }

    @Test
    fun `setValue() updates string value`() {
        storage.setValue(
            value = StoredValue.StringStoredValue(name = "value", value = "stored value"),
            scope = StoredValueScope.Global,
            lifetime = ONE_HOUR
        )

        storage.setValue(
            value = StoredValue.StringStoredValue(name = "value", value = "new value"),
            scope = StoredValueScope.Global,
            lifetime = ONE_HOUR
        )

        assertEquals("new value", getValue("value"))
    }

    @Test
    fun `setValue() updates value with different value type`() {
        storage.setValue(
            value = StoredValue.StringStoredValue(name = "value", value = "stored value"),
            scope = StoredValueScope.Global,
            lifetime = ONE_HOUR
        )

        storage.setValue(
            value = StoredValue.DoubleStoredValue(name = "value", value = 123.45),
            scope = StoredValueScope.Global,
            lifetime = ONE_HOUR
        )

        assertEquals(123.45, getValue("value"))
    }

    @Test
    fun `public setValue reports non-finite numbers without saving them`() {
        reporter.failOnError = false

        listOf(Double.NaN, Double.POSITIVE_INFINITY).forEachIndexed { index, number ->
            val name = "invalid$index"
            storage.setValue(
                value = StoredValue.DoubleStoredValue(name = name, value = number),
                scope = DivStoredValueScope.Global,
                lifetime = ONE_HOUR,
            )

            assertNull(storage.getStoredValue(name))
        }

        assertEquals(
            listOf(
                "Failed to store value 'invalid0': number must be finite.",
                "Failed to store value 'invalid1': number must be finite.",
            ),
            reporter.errors,
        )
        assertFalse(
            repository.values.keys.any { it.endsWith("invalid0") || it.endsWith("invalid1") }
        )
    }

    @Test
    fun `setValue() generates correct repository id for global value`() {
        storage.setValue(
            value = StoredValue.StringStoredValue(name = "value1", value = "stored value"),
            scope = StoredValueScope.Global,
            lifetime = ONE_HOUR
        )

        assertEquals(setOf("stored_value_value1"), repository.values.keys)
    }

    @Test
    fun `setValue() generates correct repository id for card value`() {
        storage.setValue(
            value = StoredValue.StringStoredValue(name = "value1", value = "stored value"),
            scope = StoredValueScope.Card,
            lifetime = ONE_HOUR
        )

        assertEquals(setOf("card_test_stored_value_value1"), repository.values.keys)
    }

    @Test
    fun `getValue() returns null when value is expired`() {
        storage.setValue(
            value = StoredValue.StringStoredValue(name = "value", value = "stored value"),
            scope = StoredValueScope.Global,
            lifetime = ONE_HOUR
        )

        timeSource += 30.minutes

        assertEquals("stored value", getValue("value"))

        timeSource += 30.minutes

        assertNull(getValue("value"))
    }

    @Test
    fun `setValue() updates lifetime`() {
        storage.setValue(
            value = StoredValue.StringStoredValue(name = "value", value = "stored value"),
            scope = StoredValueScope.Global,
            lifetime = ONE_HOUR
        )

        timeSource += 30.minutes

        storage.setValue(
            value = StoredValue.StringStoredValue(name = "value", value = "new value"),
            scope = StoredValueScope.Global,
            lifetime = ONE_HOUR
        )

        timeSource += 30.minutes

        assertEquals("new value", getValue("value"))

        timeSource += 30.minutes

        assertNull(getValue("value"))
    }

    private fun getValue(name: String): Any? {
        return storage.getValue(name, StoredValueScope.Global)
    }
}

private const val ONE_HOUR = 3600L
