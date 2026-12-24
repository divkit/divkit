package com.yandex.div.compose.actions

import androidx.compose.runtime.MutableState
import com.yandex.div.compose.collection.CollectionItemScopeStorage
import com.yandex.div.compose.context.DivLocalComponentStorage
import com.yandex.div.compose.di.DivLocalComponent
import com.yandex.div.compose.di.DivViewScope
import com.yandex.div.compose.di.Names
import com.yandex.div.compose.state.DivStateStorage
import com.yandex.div.compose.tooltips.TooltipStateStorage
import com.yandex.div.model.DivBase
import com.yandex.div.model.DivData
import com.yandex.div.runtime.action.DivBlockLocator
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.Named

/**
 * Creates a fresh locator using the card state at the time of the lookup.
 */
@DivViewScope
@Inject
internal class ActionBlockLocatorFactory(
    private val localComponentStorage: DivLocalComponentStorage,
    private val collectionItemScopeStorage: CollectionItemScopeStorage,
    private val states: MutableState<List<DivData.State>>,
    private val stateStorage: DivStateStorage,
    private val tooltipStateStorage: TooltipStateStorage,
    @param:Named(Names.ROOT_LOCAL_COMPONENT)
    private val rootLocalComponent: Lazy<DivLocalComponent>,
) {
    fun create(
        useRenderedStates: Boolean,
        actionOwner: DivBase?,
        actionNamespace: String?,
    ): DivBlockLocator = DivBlockLocator(
        ComposeDivBlockSearchEnvironment(
            state = stateStorage.renderedStates.root.takeIf { useRenderedStates }
                ?: stateStorage.getActiveRootState(states.value),
            rootComponent = rootLocalComponent,
            localComponents = localComponentStorage,
            collectionItems = collectionItemScopeStorage,
            stateStorage = stateStorage,
            tooltipStateStorage = tooltipStateStorage,
            useRenderedStates = useRenderedStates,
            actionOwner = actionOwner,
            actionNamespace = actionNamespace,
        ),
    )
}
