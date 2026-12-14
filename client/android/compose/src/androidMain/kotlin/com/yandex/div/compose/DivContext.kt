package com.yandex.div.compose

import android.content.Context
import android.content.ContextWrapper
import androidx.annotation.MainThread
import androidx.annotation.VisibleForTesting
import com.yandex.div.compose.context.DivViewContext
import com.yandex.div.compose.context.PreparedViewContext
import com.yandex.div.compose.di.DivConfigurationModule
import com.yandex.div.compose.di.DivContextComponent
import com.yandex.div.compose.internal.DivDebugConfiguration
import com.yandex.div.compose.internal.DivDebugFeatures
import com.yandex.div.compose.patch.DivPatcher
import com.yandex.div.compose.preload.PreloadResult
import com.yandex.div.compose.storedvalues.DivStoredValuesStorage
import com.yandex.div.compose.tooltips.DivContextTooltipController
import com.yandex.div.compose.tooltips.DivTooltipController
import com.yandex.div.compose.variables.DivCardVariableController
import com.yandex.div.core.annotations.ExperimentalApi
import com.yandex.div.core.annotations.InternalApi
import com.yandex.div2.DivData
import dev.zacsweers.metro.createGraphFactory

/**
 * Dependencies and shared state for composing [DivView]s.
 *
 * Use [DivViewHost], pass this context to [androidx.compose.ui.platform.ComposeView],
 * or provide it through [androidx.compose.ui.platform.LocalContext].
 *
 * Example usage:
 *
 *    val configuration = divConfiguration {}
 *    val divContext = DivContext(activity, configuration)
 */
public actual class DivContext private actual constructor(
    internal actual val component: DivContextComponent
) : ContextWrapper(component.baseContext) {

    /**
     * Creates a [DivContext] with provided [DivConfiguration].
     */
    public constructor(
        baseContext: Context,
        configuration: DivConfiguration
    ) : this(createComponent(baseContext, configuration, DivDebugConfiguration.Default))

    /**
     * Creates a [DivContext] with provided [DivConfiguration] and [DivDebugConfiguration].
     *
     * Do not use this constructor in production environment.
     */
    @InternalApi
    public constructor(
        baseContext: Context,
        configuration: DivConfiguration,
        debugConfiguration: DivDebugConfiguration
    ) : this(createComponent(baseContext, configuration, debugConfiguration))

    @InternalApi
    @VisibleForTesting
    public val debugFeatures: DivDebugFeatures
        get() = component.debugFeatures

    /** Applies patches to this context's cards. */
    @ExperimentalApi
    public val patcher: DivPatcher
        get() = component.patcher

    /** Exposes tooltip controls and lifecycle events for all cards composed in this [DivContext]. */
    public val tooltipController: DivContextTooltipController by lazy {
        DivContextTooltipController(component.viewContextStorage, component.mainCoroutineScope)
    }

    /** Returns a stored-values storage bound to [cardId]. */
    public fun getStoredValuesStorage(cardId: String): DivStoredValuesStorage =
        component.storedValuesStorageFactory.create(cardId)

    /**
     * Returns the tooltip controller for an existing [DivView] context bound to [cardId], or
     * `null` when that card's context does not exist.
     *
     * A context is bound to [cardId] when it enters a composition. When several cards with the
     * same [cardId] exist, the controller of the most recently composed one is returned.
     */
    @Deprecated("Use tooltipController on DivContext to control and observe tooltips.")
    public fun getTooltipController(cardId: String): DivTooltipController? =
        component.viewContextStorage.get(cardId)?.component?.tooltipController

    /**
     * Returns the variable controller for an existing [DivView] context bound to [cardId], or
     * `null` when that card's context does not exist.
     *
     * A context is bound to [cardId] when it enters a composition: [preload] and [patcher] do not
     * bind it. When several cards with the same [cardId] exist, the controller of the most recently
     * composed one is returned; after [clearViewContext] the previous one is returned again.
     */
    @ExperimentalApi
    public fun getVariableController(cardId: String): DivCardVariableController? =
        component.viewContextStorage.get(cardId)?.component?.cardVariableController

    /**
     * Returns the variable controller of the [DivView] context for [data], creating the context if
     * it does not exist yet. [DivView] showing the same [data] in this [DivContext] uses that
     * context, so values set before the first composition are visible in the first frame.
     *
     * A context created here lives until [clearViewContext] is called for [data], even if [DivView]
     * is never shown. It is bound to `data.logId` for [getVariableController] by card id only when
     * it enters a composition. `variable_triggers` are observed only while the card is composed:
     * a value set before the first composition does not run them by itself, the conditions are
     * evaluated when the card enters a composition.
     */
    @ExperimentalApi
    @MainThread
    public fun getVariableController(data: DivData): DivCardVariableController =
        getViewContext(data).component.cardVariableController

    /**
     * Starts preloading resources for the given [DivData] and suspends until complete.
     *
     * Can be called before showing [DivView] to warm up the cache.
     * Cancel the calling coroutine to stop preloading early.
     * Preloads the layout present at the start of this call. Later patches do not restart it.
     *
     * @param preloadMode how to preload resources for [data]. Defaults to [PreloadMode.REQUIRED_ONLY].
     * @return aggregate result of preloading selected resources.
     */
    public suspend fun preload(
        data: DivData,
        preloadMode: PreloadMode = PreloadMode.REQUIRED_ONLY,
    ): PreloadResult = component.preloader.preload(data, preloadMode)

    /**
     * Removes [DivView] context associated with the given [com.yandex.div2.DivData].
     * Invalidates pending [AsyncDivView] bindings for the same card.
     *
     * Must be called only when there is no active [DivView] that uses given [data] in this
     * [DivContext].
     */
    public fun clearViewContext(data: DivData) {
        component.viewContextStorage.remove(data)
    }

    internal fun getViewContext(data: DivData, prepared: PreparedViewContext? = null): DivViewContext =
        component.viewContextFactory.getOrCreate(data, prepared)
}

private fun createComponent(
    baseContext: Context,
    configuration: DivConfiguration,
    debugConfiguration: DivDebugConfiguration
): DivContextComponent {
    return createGraphFactory<DivContextComponent.Builder>().build(
        baseContext = baseContext,
        configuration = DivConfigurationModule(configuration, debugConfiguration),
    )
}
