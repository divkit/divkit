package com.yandex.div.compose

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.Modifier
import com.yandex.div.compose.context.LocalDivViewContext
import com.yandex.div.compose.context.PreparedViewContext
import com.yandex.div.compose.context.onComposition
import com.yandex.div.compose.di.LocalComponent
import com.yandex.div.compose.utils.reportError
import com.yandex.div.compose.views.DivRootStateView
import com.yandex.div.compose.views.modifiers.bindRootFocus
import com.yandex.div.model.DivData
import kotlin.time.measureTimedValue

/**
 * A composable that builds its own layout according to the provided [DivData].
 *
 * Requires a [DivContext] in the composition, provide it with [LocalDivContext].
 *
 *    CompositionLocalProvider(LocalDivContext provides divContext) {
 *        DivView(data = data)
 *    }
 *
 * On Android, it can be provided through `LocalContext` as well.
 *
 *    val configuration = divConfiguration {}
 *    val divContext = DivContext(activity, configuration)
 *    ComposeView(divContext).setContent {
 *        DivView(data = data)
 *    }
 *
 * @param data the [DivData] describing the layout to render.
 * @param modifier the [Modifier] to be applied to the root layout.
 */
@Composable
public fun DivView(
    data: DivData,
    modifier: Modifier = Modifier
) {
    DivView(data, modifier, preparedContext = null)
}

@Composable
internal fun DivView(
    data: DivData,
    modifier: Modifier,
    preparedContext: PreparedViewContext?,
    onRootApplied: (() -> Unit)? = null,
) {
    val (viewContext, prepareDuration) = measureTimedValue {
        LocalDivContext.current.getViewContext(data, preparedContext)
    }
    val component = viewContext.component
    component.histogramReporter.measure(prepareDuration) { drawModifier ->
        val localComponent = viewContext.rootLocalComponent
        val boundModifier = drawModifier
            .then(modifier)
            .bindRootFocus(localComponent)
        viewContext.onComposition()

        CompositionLocalProvider(
            LocalDivViewContext provides viewContext,
            LocalComponent provides localComponent
        ) {
            val activeRootState = viewContext.activeRootState
            if (activeRootState == null) {
                reportError("Empty data")
                return@CompositionLocalProvider
            }

            DivRootStateView(viewContext, activeRootState, boundModifier)
            if (onRootApplied != null) SideEffect(onRootApplied)
        }
    }
}
