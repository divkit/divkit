package com.yandex.div.compose.state

import com.yandex.div.compose.di.DivContextScope
import com.yandex.div.model.DivData
import dev.zacsweers.metro.Inject
import java.util.WeakHashMap

/**
 * States selected by `set_state` actions with `temporary = false`. Kept in memory per [DivData]
 * instance for as long as the instance and the [com.yandex.div.compose.DivContext] are alive: the
 * states outlive the view context of the card, and cards with different [DivData] never share them.
 *
 * [DivStateStorage] copies the states of its card once, when it is created for the view context:
 * a card whose view context is created again starts from the states stored here.
 *
 * A view context is also created by [com.yandex.div.compose.DivContext.preload], which may run on
 * another thread than the one that handles actions, so the access is synchronized.
 */
@DivContextScope
@Inject
internal class PermanentStateStorage {
    private val lock = Any()
    private val cards = WeakHashMap<DivData, CardStates>()

    fun getRootState(data: DivData): Long? = synchronized(lock) { cards[data]?.rootStateId }

    fun setRootState(data: DivData, stateId: Long) {
        synchronized(lock) { cards.getOrPut(data, ::CardStates).rootStateId = stateId }
    }

    /** Returns a copy that later [setState] calls do not change. */
    fun getStates(data: DivData): Map<String, String> = synchronized(lock) {
        cards[data]?.states?.toMap().orEmpty()
    }

    fun setState(data: DivData, path: String, stateId: String) {
        synchronized(lock) { cards.getOrPut(data, ::CardStates).states[path] = stateId }
    }

    private class CardStates {
        var rootStateId: Long? = null
        val states = mutableMapOf<String, String>()
    }
}
