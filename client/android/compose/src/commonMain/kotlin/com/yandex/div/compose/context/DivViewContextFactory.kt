package com.yandex.div.compose.context

import com.yandex.div.compose.di.DivContextScope
import com.yandex.div.compose.di.DivViewComponent
import com.yandex.div.compose.di.Names
import com.yandex.div.model.DivData
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.Named
import dev.zacsweers.metro.Provider
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@DivContextScope
@Inject
internal class DivViewContextFactory(
    private val storage: DivViewContextStorage,
    private val viewComponentBuilderProvider: Provider<DivViewComponent.Builder>,
    @param:Named(Names.DEFAULT_DISPATCHER)
    private val defaultDispatcher: CoroutineDispatcher,
) {
    suspend fun prepare(data: DivData): PreparedViewContext? {
        val builder = withContext(Dispatchers.Main.immediate) {
            if (storage.get(data) == null) viewComponentBuilderProvider() else null
        } ?: return null

        return withContext(defaultDispatcher) {
            val graph = builder.build(data, RootFunctions.prepare(data))
            PreparedViewContext(this@DivViewContextFactory, data) { DivViewContext(graph) }
        }
    }

    fun prepareOnDemand(data: DivData): PreparedViewContext =
        PreparedViewContext(this, data) { create(data) }

    fun getOrCreate(data: DivData, prepared: PreparedViewContext? = null): DivViewContext {
        return storage.get(data)
            ?: (prepared?.consume(this, data) ?: create(data)).also { storage.put(data, it) }
    }

    private fun create(data: DivData): DivViewContext {
        return DivViewContext(
            component = viewComponentBuilderProvider().build(data, RootFunctions.OnDemand)
        )
    }
}
