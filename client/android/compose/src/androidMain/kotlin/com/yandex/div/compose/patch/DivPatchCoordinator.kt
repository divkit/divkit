package com.yandex.div.compose.patch

import android.view.View
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.setValue
import com.yandex.div.compose.actions.DivActionSource
import com.yandex.div.compose.collection.CollectionItemScopeStorage
import com.yandex.div.compose.context.CompositionKeyStorage
import com.yandex.div.compose.context.DivLocalComponentStorage
import com.yandex.div.compose.di.DivLocalComponent
import com.yandex.div.compose.di.DivViewScope
import com.yandex.div.compose.di.Names
import com.yandex.div.compose.di.handleActions
import com.yandex.div.compose.pager.DivPagerStateStorage
import com.yandex.div.compose.visibility.VisibilityTransitionStorage
import com.yandex.div.model.DivAction
import com.yandex.div.model.DivBase
import com.yandex.div.model.DivData
import com.yandex.div.model.DivPatch
import com.yandex.div.runtime.patch.DivPatchApply
import com.yandex.div.runtime.patch.DivPatchMap
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.Named

/**
 * Coordinates patch application with Compose updates: keeps old component aliases until the
 * updated layout is applied, then releases obsolete components and runs success actions.
 */
@DivViewScope
@Inject
internal class DivPatchCoordinator(
    private val collectionItemScopeStorage: CollectionItemScopeStorage,
    private val compositionKeyStorage: CompositionKeyStorage,
    private val localComponentStorage: DivLocalComponentStorage,
    private val pagerStateStorage: DivPagerStateStorage,
    @param:Named(Names.ROOT_LOCAL_COMPONENT)
    private val rootLocalComponent: Lazy<DivLocalComponent>,
    private val states: MutableState<List<DivData.State>>,
    private val visibilityTransitionStorage: VisibilityTransitionStorage,
    private val layoutObserver: PatchLayoutObserver<View>
) {
    var revision: Long by mutableLongStateOf(0L)
        private set

    private val pendingCompletions = mutableListOf<PatchCompletion>()

    private class PatchCompletion(
        val actions: List<DivAction>,
        val onComplete: () -> Unit,
    )

    fun applyPatch(patch: DivPatch, onApplied: () -> Unit = {}): Boolean {
        val rootLocalComponent = rootLocalComponent.value
        val patchApply = DivPatchApply(
            patch = DivPatchMap(patch),
            errorLogger = { rootLocalComponent.reporter.reportError(it) },
            transformItem = { it.copyForPatch() }
        )
        val updatedStates = patchApply.applyPatch(
            states.value,
            rootLocalComponent.expressionResolver
        )
        if (updatedStates == null) {
            rootLocalComponent.handleActions(
                actions = patch.onFailedActions.orEmpty(),
                source = DivActionSource.PATCH,
            )
            return false
        }

        patchApply.copiedDivs.forEach { (original, updated) ->
            collectionItemScopeStorage.alias(original, updated)
            localComponentStorage.alias(original, updated)
            compositionKeyStorage.alias(original, updated)
            visibilityTransitionStorage.alias(original, updated)
        }
        pendingCompletions.add(
            PatchCompletion(
                actions = patch.onAppliedActions.orEmpty(),
                onComplete = onApplied
            )
        )
        states.value = updatedStates
        revision++
        return true
    }

    fun onLayoutApplied(revision: Long) {
        // A newer patch can arrive before recomposition cancels the previous revision's wait.
        if (revision != this.revision || pendingCompletions.isEmpty()) return

        val completions = pendingCompletions.toList()
        pendingCompletions.clear()
        val retainedDivs = mutableSetOf<DivBase>()
        states.value.forEach { it.div.collectDivs(retainedDivs) }

        collectionItemScopeStorage.retain(retainedDivs)
        localComponentStorage.retain(retainedDivs)
        compositionKeyStorage.retain(retainedDivs)
        pagerStateStorage.retain(retainedDivs)
        visibilityTransitionStorage.retain(retainedDivs)

        val rootLocalComponent = rootLocalComponent.value
        completions.forEach { completion ->
            rootLocalComponent.handleActions(
                actions = completion.actions,
                source = DivActionSource.PATCH
            )
            completion.onComplete()
        }
    }

    @Suppress("ComposableNaming")
    @Composable
    fun onComposition(host: View) {
        val revision = revision
        if (revision == 0L) return

        DisposableEffect(this, revision, host) {
            val handle = layoutObserver.observe(host) { onLayoutApplied(revision) }
            onDispose(handle::close)
        }
    }
}
