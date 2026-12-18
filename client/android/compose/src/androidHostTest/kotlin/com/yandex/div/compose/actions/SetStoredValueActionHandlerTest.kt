package com.yandex.div.compose.actions

import androidx.test.ext.junit.runners.AndroidJUnit4
import com.yandex.div.compose.TestReporter
import com.yandex.div.compose.storedvalues.LazyStoredValuesStorage
import com.yandex.div.compose.storedvalues.TestStoredValuesRepository
import com.yandex.div.core.type.Color
import com.yandex.div.core.type.Url
import com.yandex.div.model.DivAction
import com.yandex.div.model.DivActionSetStoredValue.Scope
import com.yandex.div.runtime.storedvalue.StoredValueScope
import com.yandex.div.test.model.action
import com.yandex.div.test.model.setStoredValueAction
import com.yandex.div.test.model.typedUriValue
import com.yandex.div.test.model.typedValue
import org.junit.runner.RunWith
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.time.Clock
import kotlin.time.ExperimentalTime

@RunWith(AndroidJUnit4::class)
class SetStoredValueActionHandlerTest {
    private val actionHandlerEnvironment = ActionHandlerEnvironment()

    @OptIn(ExperimentalTime::class)
    private val storedValuesStorage = LazyStoredValuesStorage(
        cardId = actionHandlerEnvironment.context.cardId,
        clock = Clock.System,
        reporter = reporter,
        repository = lazy { TestStoredValuesRepository() }
    )

    private val reporter: TestReporter
        get() = actionHandlerEnvironment.reporter

    @BeforeTest
    fun setUp() {
        actionHandlerEnvironment.init(
            setStoredValueActionHandler = SetStoredValueActionHandler(
                reporter = reporter,
                storedValuesStorage = storedValuesStorage
            )
        )
    }

    @Test
    fun `set string value`() {
        handle(
            action(
                typed = setStoredValueAction(
                    name = "value",
                    value = typedValue("stored value"),
                    lifetime = ONE_HOUR
                )
            )
        )

        assertEquals("stored value", getValue("value"))
    }

    @Test
    fun `set string value with card scope`() {
        handle(
            action(
                typed = setStoredValueAction(
                    name = "value",
                    value = typedValue("stored value"),
                    lifetime = ONE_HOUR,
                    scope = Scope.CARD
                )
            )
        )

        assertEquals(
            "stored value",
            storedValuesStorage.getValue("value", StoredValueScope.Card)
        )

        assertNull(storedValuesStorage.getValue("value", StoredValueScope.Global))
    }

    @Test
    fun `typed action preserves URL references`() {
        for (url in listOf("details/item", "div-action://set_state?state_id=0")) {
            val typed = setStoredValueAction(
                name = "destination",
                value = typedUriValue(url),
                lifetime = ONE_HOUR,
            )

            handle(action(typed = typed))

            assertEquals(url, assertIs<Url>(getValue("destination")).toString())
        }
    }

    @Test
    fun `set number value`() {
        handle(
            action(
                typed = setStoredValueAction(
                    name = "value",
                    value = typedValue(123.45),
                    lifetime = ONE_HOUR
                )
            )
        )

        assertEquals(123.45, getValue("value"))
    }

    @Test
    fun `div-action with string value`() {
        handle(
            action(url = "div-action://set_stored_value?name=value&type=string&value=stored value&lifetime=1000")
        )

        assertEquals("stored value", getValue("value"))
    }

    @Test
    fun `div-action with number value`() {
        handle(
            action(url = "div-action://set_stored_value?name=value&type=number&value=123.45&lifetime=1000")
        )

        assertEquals(123.45, getValue("value"))
    }

    @Test
    fun `div-action with invalid number value`() {
        reporter.failOnError = false

        handle(
            action(url = "div-action://set_stored_value?name=value&type=number&value=invalid value&lifetime=1000")
        )

        assertEquals("Failed to parse stored value: invalid value", reporter.lastError)
        assertNull(getValue("value"))
    }

    @Test
    fun `div-action with boolean value`() {
        handle(
            action(url = "div-action://set_stored_value?name=value&type=boolean&value=true&lifetime=1000")
        )

        assertEquals(true, getValue("value"))
    }

    @Test
    fun `div-action with color value`() {
        handle(
            action(url = "div-action://set_stored_value?name=value&type=color&value=%23AABBCC&lifetime=1000")
        )

        assertEquals(Color.parse("#AABBCC"), getValue("value"))
    }

    @Test
    fun `div-action with invalid color value`() {
        reporter.failOnError = false

        handle(
            action(url = "div-action://set_stored_value?name=value&type=color&value=invalid&lifetime=1000")
        )

        assertEquals("Failed to parse stored value: invalid", reporter.lastError)
        assertNull(getValue("value"))
    }

    @Test
    fun `div-action with card scope value`() {
        handle(
            action(url = "div-action://set_stored_value?name=value&type=string&value=stored value&scope=card&lifetime=1000")
        )

        assertEquals(
            "stored value",
            storedValuesStorage.getValue("value", StoredValueScope.Card)
        )
    }

    private fun getValue(name: String): Any? {
        return storedValuesStorage.getValue(name, StoredValueScope.Global)
    }

    private fun handle(action: DivAction) = actionHandlerEnvironment.handle(action)
}

private const val ONE_HOUR = 3600L
