package com.yandex.div.compose.preload

import com.yandex.div.compose.PreloadMode
import com.yandex.div.compose.context.DivViewContext
import com.yandex.div.compose.context.DivViewContextFactory
import com.yandex.div.compose.custom.DivCustomEnvironment
import com.yandex.div.compose.di.DivContextScope
import com.yandex.div.compose.di.DivLocalComponent
import com.yandex.div.compose.expressions.DivComposeExpressionResolver
import com.yandex.div.compose.state.DivStateStorage
import com.yandex.div.compose.state.resolveActiveState
import com.yandex.div.compose.storedvalues.DivStoredValuesStorage
import com.yandex.div.compose.utils.toAndroidUri
import com.yandex.div.compose.video.DivVideoPreloader
import com.yandex.div.core.state.DivStatePath
import com.yandex.div.model.Div
import com.yandex.div.model.DivData
import com.yandex.div.runtime.expression.evaluate
import dev.zacsweers.metro.Inject
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope

@DivContextScope
@Inject
internal class DivPreloader(
    private val imagePreloader: ImagePreloader,
    private val customPreloader: CustomResourcePreloader,
    private val extensionPreloader: ExtensionPreloader,
    private val videoPreloader: DivVideoPreloader,
    private val viewContextFactory: DivViewContextFactory,
) {
    suspend fun preload(
        data: DivData,
        mode: PreloadMode = PreloadMode.REQUIRED_ONLY,
    ): PreloadResult {
        if (mode == PreloadMode.DISABLED) return PreloadResult(true)

        val activeStateOnly = mode == PreloadMode.ACTIVE_STATE_ONLY
        val downloadAll = mode == PreloadMode.ACTIVE_STATE_ONLY || mode == PreloadMode.ALL

        val viewContext = viewContextFactory.getOrCreate(data)
        val states = viewContext.component.states.value
        val statesToPreload = if (activeStateOnly) {
            listOfNotNull(viewContext.activeRootState)
        } else {
            states
        }
        return statesToPreload.map { state ->
            visitDiv(
                div = state.div,
                localComponent = viewContext.getLocalComponent(
                    data = state.div.value(),
                    parentComponent = viewContext.rootLocalComponent,
                ),
                viewContext = viewContext,
                parentPath = DivStatePath.fromState(state.stateId),
                activeStateOnly = activeStateOnly,
                downloadAll = downloadAll,
            )
        }.combineResults()
    }

    private suspend fun visitDiv(
        div: Div,
        localComponent: DivLocalComponent,
        viewContext: DivViewContext,
        parentPath: DivStatePath,
        activeStateOnly: Boolean,
        downloadAll: Boolean,
    ): PreloadResult = coroutineScope {
        val resolver = localComponent.expressionResolver
        val preloads = mutableListOf<Deferred<PreloadResult>>()
        preloads += async { imagePreloader.preloadImages(div, resolver, downloadAll) }
        val storedValuesStorage = localComponent.storedValuesStorage
        preloads += async {
            extensionPreloader.preloadExtensions(div, resolver, storedValuesStorage)
        }
        when (div) {
            is Div.Video -> preloads += async {
                preloadVideo(div, resolver, downloadAll)
            }
            is Div.Custom -> preloads += async {
                preloadCustom(div, resolver, storedValuesStorage)
            }
            else -> Unit
        }
        preloads += async {
            childrenOf(
                div = div,
                activeStateOnly = activeStateOnly,
                resolver = resolver,
                stateStorage = localComponent.stateStorage,
                parentPath = parentPath,
            ).map { (child, childPath) ->
                visitDiv(
                    div = child,
                    localComponent = viewContext.getLocalComponent(
                        data = child.value(),
                        parentComponent = localComponent,
                    ),
                    viewContext = viewContext,
                    parentPath = childPath,
                    activeStateOnly = activeStateOnly,
                    downloadAll = downloadAll,
                )
            }.combineResults()
        }
        preloads.awaitAll().combineResults()
    }

    private fun childrenOf(
        div: Div,
        activeStateOnly: Boolean,
        resolver: DivComposeExpressionResolver,
        stateStorage: DivStateStorage,
        parentPath: DivStatePath,
    ): List<Pair<Div, DivStatePath>> {
        return when (div) {
            is Div.Container -> div.value.items.orEmpty().map { it to parentPath }
            is Div.Grid -> div.value.items.orEmpty().map { it to parentPath }
            is Div.Gallery -> div.value.items.orEmpty().map { it to parentPath }
            is Div.Pager -> div.value.items.orEmpty().map { it to parentPath }
            is Div.Tabs -> div.value.items.map { it.div to parentPath }
            is Div.Custom -> div.value.items.orEmpty().map { it to parentPath }
            is Div.State -> {
                if (activeStateOnly) {
                    val activeState = div.value.resolveActiveState(resolver, stateStorage, parentPath)
                        ?: return emptyList()
                    val childDiv = activeState.div ?: return emptyList()
                    val divId = div.value.id.orEmpty()
                    val childPath = parentPath.append(divId, activeState.stateId, activeState.stateId)
                    listOf(childDiv to childPath)
                } else {
                    div.value.states.mapNotNull { it.div }.map { it to parentPath }
                }
            }
            else -> emptyList()
        }
    }

    private suspend fun preloadVideo(
        div: Div.Video,
        resolver: DivComposeExpressionResolver,
        downloadAll: Boolean,
    ): PreloadResult {
        if (!downloadAll && !div.value.preloadRequired.evaluate(resolver)) {
            return PreloadResult(true)
        }
        val sources = div.value.videoSources?.map { it.url.evaluate(resolver).toAndroidUri() }
            ?: return PreloadResult(true)
        return videoPreloader.preloadVideoWithResult(sources)
    }

    private suspend fun preloadCustom(
        div: Div.Custom,
        resolver: DivComposeExpressionResolver,
        storedValuesStorage: DivStoredValuesStorage,
    ): PreloadResult {
        val environment = DivCustomEnvironment(
            data = div.value,
            expressionResolver = resolver,
            storedValuesStorage = storedValuesStorage,
            items = {},
            item = { _, _ -> },
        )
        return customPreloader.preload(environment)
    }
}
