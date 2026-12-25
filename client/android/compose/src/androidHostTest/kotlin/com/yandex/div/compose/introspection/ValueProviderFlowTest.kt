package com.yandex.div.compose.introspection

import com.yandex.div.core.introspection.ValueType
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals

class ValueProviderFlowTest {
    @Test
    fun `flow delivers the initial value and updates only until cancellation`() = runTest {
        val provider = RecordingValueProvider()
        provider["title"] = "Before"
        val titles = mutableListOf<String?>()
        val collection = launch {
            provider.asFlow(ValueType.String, "title").collect { titles.add(it.getOrThrow()) }
        }
        testScheduler.runCurrent()

        provider["title"] = "After"
        testScheduler.runCurrent()
        collection.cancelAndJoin()
        provider["title"] = "Ignored"

        assertEquals(listOf<String?>("Before", "After"), titles)
        assertEquals(2, provider.reads)
    }

    @Test
    fun `flow delivers the latest value after a burst of synchronous updates`() = runTest {
        val provider = RecordingValueProvider()
        var latest: Long? = null
        backgroundScope.launch {
            provider.asFlow(ValueType.Integer, "count").collect { latest = it.getOrThrow() }
        }
        testScheduler.runCurrent()

        for (count in 1L..100L) {
            provider["count"] = count
        }
        testScheduler.runCurrent()

        assertEquals(100L, latest)
    }
}
