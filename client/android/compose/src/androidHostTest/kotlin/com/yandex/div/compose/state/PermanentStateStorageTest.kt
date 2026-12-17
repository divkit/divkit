package com.yandex.div.compose.state

import com.yandex.div.test.model.data
import com.yandex.div.test.model.text
import java.util.concurrent.CountDownLatch
import kotlin.concurrent.thread
import kotlin.test.Test
import kotlin.test.assertEquals

class PermanentStateStorageTest {
    private val storage = PermanentStateStorage()
    private val cardData = data(text(text = "Card"))

    @Test
    fun `states stored from several threads are all kept while they are copied`() {
        val writerCount = 4
        val stateCount = 2_000
        val runningWriters = CountDownLatch(writerCount)
        repeat(writerCount) { writer ->
            thread {
                repeat(stateCount) { storage.setState(cardData, "0/state$writer-$it", "second") }
                runningWriters.countDown()
            }
        }

        while (runningWriters.count > 0) {
            storage.getStates(cardData)
            Thread.yield()
        }

        assertEquals(writerCount * stateCount, storage.getStates(cardData).size)
    }

    @Test
    fun `copied states are not changed by states stored later`() {
        storage.setState(cardData, "0/menu", "first")
        val states = storage.getStates(cardData)

        storage.setState(cardData, "0/menu", "second")

        assertEquals(mapOf("0/menu" to "first"), states)
    }
}
