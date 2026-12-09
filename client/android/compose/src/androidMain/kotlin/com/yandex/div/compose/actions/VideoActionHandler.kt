package com.yandex.div.compose.actions

import com.yandex.div.compose.DivReporter
import com.yandex.div.compose.video.VideoPlayerStorage
import com.yandex.div.internal.actions.DivUntypedAction
import com.yandex.div.internal.core.DivBlock
import com.yandex.div.internal.core.DivBlockLocator
import com.yandex.div2.DivActionVideo
import com.yandex.div2.DivVideo
import dev.zacsweers.metro.Inject

@Inject
internal class VideoActionHandler(
    private val videoPlayerStorage: VideoPlayerStorage,
    private val reporter: DivReporter,
) {

    fun handle(context: DivActionHandlingContext, action: DivActionVideo, scopeId: String?) {
        val resolver = context.expressionResolver
        applyCommand(
            context = context,
            scopeId = scopeId,
            id = action.id.evaluate(resolver),
            command = action.action.evaluate(resolver)
        )
    }

    fun handle(context: DivActionHandlingContext, action: DivUntypedAction.Video, scopeId: String?) {
        val command = DivActionVideo.Action.fromString(action.action)
        if (command == null) {
            reporter.reportError("No such video action: ${action.action}")
            return
        }

        applyCommand(context, scopeId, action.id, command)
    }

    private fun applyCommand(
        context: DivActionHandlingContext,
        scopeId: String?,
        id: String,
        command: DivActionVideo.Action,
    ) {
        findVideo(context, id, scopeId)
            .onSuccess { video -> video?.let { videoPlayerStorage.applyCommand(it, command) } }
            .onFailure {
                val message = if (scopeId == null && it is DivBlockLocator.MissingTarget) {
                    "No video with id '$id' found for video action '$command'"
                } else {
                    it.message.orEmpty()
                }
                reporter.reportError(message)
            }
    }

    private fun findVideo(
        context: DivActionHandlingContext,
        id: String,
        scopeId: String?,
    ): Result<DivVideo?> {
        val locator = context.createBlockLocator(useRenderedStates = true)
        val resolver = context.scopeSearchResolver
        var missingScopeWarning: String? = null
        val registeredVideo = locator.findInActionSnapshot(
            divId = id,
            actionResolver = resolver,
            scopeId = scopeId,
            reportWarning = { missingScopeWarning = it.message },
        ) { it is DivBlock.Video && videoPlayerStorage.hasPlayer(it.divValue) }

        if (registeredVideo.exceptionOrNull() is DivBlockLocator.MissingTarget) {
            return context.createBlockLocator().findInActionSnapshot(id, resolver, scopeId) { it is DivBlock.Video }
                .map { null }
        }

        val video = (registeredVideo.getOrElse { return Result.failure(it) } as DivBlock.Video).divValue
        val warning = missingScopeWarning
        if (warning != null) {
            val anotherPlayer = locator.anyActionBlock { block ->
                block is DivBlock.Video && block.divValue.id == id && block.divValue !== video &&
                    videoPlayerStorage.hasPlayer(block.divValue)
            }
            if (anotherPlayer) {
                return Result.failure(IllegalArgumentException("Element with id '$id' is ambiguous"))
            }
            reporter.reportWarning(warning)
        }
        return Result.success(video)
    }
}
