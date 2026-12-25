package com.yandex.div.compose.introspection

import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.referentialEqualityPolicy
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.yandex.div.core.datetime.TimeZone
import com.yandex.div.core.datetime.of
import com.yandex.div.core.introspection.ValueProvider
import com.yandex.div.core.introspection.ValueType
import com.yandex.div.core.type.DataObject
import com.yandex.div.core.type.DateTime
import org.junit.runner.RunWith
import kotlin.test.Test
import kotlin.test.assertEquals

@OptIn(ExperimentalTestApi::class)
@RunWith(AndroidJUnit4::class)
class ValueProviderComposeTest {
    private val provider = RecordingValueProvider()

    @Test
    fun `shortening the path to the root replaces the nested value`() {
        assertPathChange(from = arrayOf("config"), to = emptyArray(), expectedId = "root")
    }

    @Test
    fun `extending the path replaces the root value`() {
        assertPathChange(from = emptyArray(), to = arrayOf("config"), expectedId = "nested")
    }

    @Test
    fun `replacing an equal provider transfers the subscription`() = runComposeUiTest {
        val replacement = RecordingValueProvider()
        provider["title"] = "Before"
        replacement["title"] = "After"
        val current = mutableStateOf(CardProvider("card", provider), referentialEqualityPolicy())
        val titles = mutableListOf<String?>()
        setContent {
            val title = current.value.observedValue(ValueType.String, "title").getOrThrow()
            SideEffect { titles.add(title) }
        }

        runOnIdle { current.value = CardProvider("card", replacement) }
        runOnIdle { provider["title"] = "Stale" }
        runOnIdle { replacement["title"] = "Updated" }

        runOnIdle {
            assertEquals(listOf<String?>("Before", "After", "Updated"), titles)
            assertEquals(1, provider.reads)
            assertEquals(2, replacement.reads)
        }
    }

    @Test
    fun `reentry reads the latest value without evaluating while absent`() = runComposeUiTest {
        val visible = mutableStateOf(true)
        val titles = mutableListOf<String?>()
        provider["title"] = "Before"
        setContent {
            if (visible.value) {
                val title = provider.observedValue(ValueType.String, "title").getOrThrow()
                SideEffect { titles.add(title) }
            }
        }

        runOnIdle { visible.value = false }
        runOnIdle {
            provider["title"] = "After"
            visible.value = true
        }

        runOnIdle {
            assertEquals(listOf<String?>("Before", "After"), titles)
            assertEquals(2, provider.reads)
        }
    }

    @Test
    fun `first composition reads the initial value once`() = runComposeUiTest {
        provider["title"] = "Hello"
        val titles = mutableListOf<String?>()

        setContent {
            val title = provider.observedValue(ValueType.String, "title").getOrThrow()
            SideEffect { titles.add(title) }
        }

        runOnIdle {
            assertEquals(listOf<String?>("Hello"), titles)
            assertEquals(1, provider.reads)
        }
    }

    @Test
    fun `changing the time zone updates the displayed time`() = runComposeUiTest {
        val moscow = TimeZone.of("Europe/Moscow")
        provider["date"] = DateTime.create(epochMillis = 0)
        var displayed: String? = null
        setContent {
            val date = provider.observedValue(ValueType.DateTime, "date").getOrThrow()
            SideEffect { displayed = date?.toString() }
        }

        runOnIdle { provider["date"] = DateTime.create(epochMillis = 0, timeZone = moscow) }

        runOnIdle { assertEquals("1970-01-01 03:00:00", displayed) }
    }

    private fun assertPathChange(
        from: Array<String>,
        to: Array<String>,
        expectedId: String,
    ) = runComposeUiTest {
        val path = mutableStateOf(from)
        provider.set(value = DataObject.of(mapOf("id" to "root")))
        provider["config"] = DataObject.of(mapOf("id" to "nested"))
        var id: Any? = null
        setContent {
            val item = provider.observedValue(ValueType.Object, *path.value).getOrThrow()
            SideEffect { id = item?.opt("id") }
        }

        runOnIdle { path.value = to }
        runOnIdle { provider.set(*from, value = DataObject.empty()) }

        runOnIdle {
            assertEquals(expectedId, id)
            assertEquals(2, provider.reads)
        }
    }

    private class CardProvider(
        private val id: String,
        delegate: ValueProvider,
    ) : ValueProvider by delegate {
        override fun equals(other: Any?): Boolean = other is CardProvider && id == other.id
        override fun hashCode(): Int = id.hashCode()
    }
}
