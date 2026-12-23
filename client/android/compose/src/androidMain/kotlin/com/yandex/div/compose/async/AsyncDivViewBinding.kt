package com.yandex.div.compose.async

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import com.yandex.div.compose.DivContext
import com.yandex.div.compose.LocalDivContext
import com.yandex.div.compose.LocalDivViewHostContentBinding
import com.yandex.div.compose.context.DivViewContextStorage
import com.yandex.div.compose.context.PreparedViewContext
import com.yandex.div.compose.visibility.LocalVisibilityHost
import com.yandex.div.model.DivData
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.launch

@Composable
internal fun AsyncDivViewBinding(
    requestKey: Any,
    modifier: Modifier,
    placeholder: (@Composable () -> Unit)?,
    onContentApplied: (DivData) -> Unit,
    readyData: DivData? = null,
    prepare: suspend (DivContext) -> BindingState.Prepared,
) {
    val context = LocalDivContext.current
    val binding = rememberBinding(context, requestKey, readyData, prepare)
    val state = binding.state
    val contentState = if (state is BindingState.Prepared && !binding.isCurrent(state)) {
        SideEffect { if (binding.state === state) binding.cancelPending() }
        BindingState.Cancelled
    } else {
        state
    }
    AsyncDivViewContent(
        state = contentState,
        modifier = modifier,
        placeholder = placeholder,
        onRootApplied = if (contentState is BindingState.Prepared) {
            { if (binding.apply(contentState)) onContentApplied(contentState.data) }
        } else {
            null
        },
    )
}

@Composable
private fun rememberBinding(
    context: DivContext,
    requestKey: Any,
    readyData: DivData?,
    prepare: suspend (DivContext) -> BindingState.Prepared,
): Binding {
    val hostContent = LocalDivViewHostContentBinding.current
    val host = LocalVisibilityHost.current
    val binding = remember(context, requestKey, hostContent) {
        val viewContextStorage = context.component.viewContextStorage
        val cached = readyData?.takeIf { hostContent?.isUnbound != true && viewContextStorage.get(it) != null }
        Binding(viewContextStorage, context.component.asyncViewBindingStorage, cached)
    }
    val scope = rememberCoroutineScope()
    DisposableEffect(binding, host) {
        if (hostContent?.isUnbound == true) {
            binding.cancelPending()
            return@DisposableEffect onDispose {}
        }
        val preparation = if (binding.state === BindingState.Pending) {
            scope.launch {
                val prepared = prepare(context)
                ensureActive()
                binding.complete(prepared)
            }
        } else {
            null
        }
        val cancelPending = {
            if (binding.cancelPending()) preparation?.cancel()
            Unit
        }
        host?.addContentUnboundCallback(cancelPending)
        onDispose {
            host?.removeContentUnboundCallback(cancelPending)
            preparation?.cancel()
        }
    }
    return binding
}

internal suspend fun prepareBinding(context: DivContext, data: DivData): BindingState.Prepared {
    currentCoroutineContext().ensureActive()
    val factory = context.component.viewContextFactory
    val renderContext = factory.prepare(data) ?: factory.prepareOnDemand(data)
    DivRenderPreparation.prepare(context, data, renderContext)
    return BindingState.Prepared(data, renderContext)
}

private class Binding(
    private val viewContextStorage: DivViewContextStorage,
    private val bindingStorage: AsyncDivViewBindingStorage,
    cachedData: DivData?,
) {
    private val generation = bindingStorage.clearGeneration

    var state by mutableStateOf<BindingState>(
        cachedData?.let { BindingState.Prepared(it, preparedContext = null) }
            ?: BindingState.Pending,
    )
        private set

    fun isCurrent(prepared: BindingState.Prepared): Boolean =
        !bindingStorage.wasClearedSince(prepared.data, generation) &&
            (prepared.preparedContext != null || viewContextStorage.get(prepared.data) != null)

    fun complete(prepared: BindingState.Prepared) {
        if (state !== BindingState.Pending) return
        if (isCurrent(prepared)) {
            state = prepared
        } else {
            cancelPending()
        }
    }

    fun cancelPending(): Boolean {
        val current = state
        if (current !== BindingState.Pending && current !is BindingState.Prepared) return false
        state = BindingState.Cancelled
        return true
    }

    fun apply(prepared: BindingState.Prepared): Boolean {
        if (state !== prepared) return false
        if (!isCurrent(prepared)) {
            cancelPending()
            return false
        }
        state = BindingState.Applied(prepared.data, prepared.preparedContext)
        return true
    }
}

internal sealed interface BindingState {
    val data: DivData? get() = null
    val preparedContext: PreparedViewContext? get() = null

    data object Pending : BindingState

    class Prepared(
        override val data: DivData,
        override val preparedContext: PreparedViewContext?,
    ) : BindingState

    class Applied(
        override val data: DivData,
        override val preparedContext: PreparedViewContext?,
    ) : BindingState

    data object Cancelled : BindingState
}
