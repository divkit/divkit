package com.yandex.div.compose.images

import androidx.compose.runtime.RememberObserver
import com.yandex.div.compose.network.NetworkRetryScheduler

internal class ImageNetworkRestoration<Target : Any, State : Any>(
    private val retries: NetworkRetryScheduler,
    private val currentInput: (Target) -> Any,
    private val currentState: (Target) -> State,
    private val isNetworkError: (State) -> Boolean,
    private val restart: (Target) -> Unit,
) : RememberObserver {
    private lateinit var target: Target
    private var remembered = false
    private var updatingInput = false
    private var failedInput: Any? = null
    private var error: State? = null

    private val retry: () -> Unit = retry@{
        val input = failedInput
        val state = error
        clear()
        if (!remembered || state == null) {
            return@retry
        }
        if (currentState(target) === state && currentInput(target) === input) {
            restart(target)
        }
    }

    fun beginInputUpdate() {
        updatingInput = true
    }

    fun bind(target: Target) {
        val firstBind = !::target.isInitialized
        this.target = target
        updatingInput = false
        if (firstBind && error == null) {
            onState(currentState(target))
        } else if (error != null && failedInput == null) {
            // A synchronous error can arrive before the target publishes its new input.
            enqueue()
        } else if (failedInput != null && failedInput !== currentInput(target)) {
            clear()
        }
    }

    fun onState(state: State) {
        clear()
        if (isNetworkError(state)) {
            error = state
            if (!updatingInput) {
                enqueue()
            }
        }
    }

    private fun enqueue() {
        failedInput = currentInput(target)
        if (remembered) {
            retries.addPendingRetry(retry)
        }
    }

    override fun onRemembered() {
        remembered = true
        if (error != null) {
            retries.addPendingRetry(retry)
        }
    }

    override fun onForgotten() {
        remembered = false
        clear()
    }

    override fun onAbandoned() = onForgotten()

    private fun clear() {
        if (error != null) {
            retries.removePendingRetry(retry)
        }
        failedInput = null
        error = null
    }
}
