package com.yandex.div.compose.demo.playground

import com.yandex.div.compose.demo.card.CardException
import com.yandex.div.compose.demo.card.CardState
import com.yandex.div.compose.demo.card.parseCard
import com.yandex.div.model.DivData
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import kotlinx.coroutines.withContext
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals

@OptIn(ExperimentalCoroutinesApi::class)
class PlaygroundViewModelTest {

    private val card = parseCard(
        """
        {
          "card": {
            "log_id": "card",
            "states": [
              { "state_id": 0, "div": { "type": "text", "text": "Hello" } }
            ]
          }
        }
        """
    )
    private val loads = ArrayDeque<suspend () -> DivData>()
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
        val cancelledLoad = CompletableDeferred<DivData>()
        loads += ignoringCancellation(cancelledLoad)
        loads += { card }
        viewModel.showCard()
        viewModel.reloadCard()

        cancelledLoad.completeExceptionally(CardException("Late failure", IllegalStateException()))

        assertEquals(CardState.Loaded(card), viewModel.state.card)
    }

    @Test
    fun `state of the card does not change when the load of a closed card ends late`() {
        val cancelledLoad = CompletableDeferred<DivData>()
        loads += ignoringCancellation(cancelledLoad)
        viewModel.showCard()
        viewModel.closeCard()

        cancelledLoad.complete(card)

        assertEquals(CardState.Loading, viewModel.state.card)
    }

    private fun ignoringCancellation(result: Deferred<DivData>): suspend () -> DivData =
        { withContext(NonCancellable) { result.await() } }
}
