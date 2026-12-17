package com.yandex.div.compose.demo.playground

import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.JsonObject
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals

@OptIn(ExperimentalCoroutinesApi::class)
class PlaygroundViewModelTest {

    private val card = JsonObject(emptyMap())
    private val loads = ArrayDeque<suspend () -> JsonObject>()
    private val viewModel = PlaygroundViewModel { loads.removeFirst().invoke() }

    @BeforeTest
    fun setUp() {
        Dispatchers.setMain(UnconfinedTestDispatcher())
        viewModel.changeInput("{}")
    }

    @AfterTest
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun `failure of the load is shown with its message`() {
        loads += { throw CardException("Failed to load the card: HTTP 404", IllegalStateException()) }

        viewModel.showCard()

        assertEquals(CardState.Failed("Failed to load the card: HTTP 404"), viewModel.state.card)
    }

    @Test
    fun `reloaded card stays loaded when the cancelled load fails late`() {
        val cancelledLoad = CompletableDeferred<JsonObject>()
        loads += ignoringCancellation(cancelledLoad)
        loads += { card }
        viewModel.showCard()
        viewModel.reloadCard()

        cancelledLoad.completeExceptionally(CardException("Late failure", IllegalStateException()))

        assertEquals(CardState.Loaded(card), viewModel.state.card)
    }

    @Test
    fun `state of the card does not change when the load of a closed card ends late`() {
        val cancelledLoad = CompletableDeferred<JsonObject>()
        loads += ignoringCancellation(cancelledLoad)
        viewModel.showCard()
        viewModel.closeCard()

        cancelledLoad.complete(card)

        assertEquals(CardState.Loading, viewModel.state.card)
    }

    private fun ignoringCancellation(result: Deferred<JsonObject>): suspend () -> JsonObject =
        { withContext(NonCancellable) { result.await() } }
}
