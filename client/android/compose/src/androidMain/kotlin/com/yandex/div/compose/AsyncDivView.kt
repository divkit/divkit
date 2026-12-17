package com.yandex.div.compose

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.yandex.div.compose.async.AsyncDivViewBinding
import com.yandex.div.compose.async.prepareBinding
import com.yandex.div.core.annotations.ExperimentalApi
import com.yandex.div.model.DivData
import kotlinx.coroutines.withContext

/**
 * Prepares the context and expressions for an already parsed card before rendering it.
 *
 * While preparation is pending, [placeholder] is displayed if provided.
 * Without a placeholder, the view displays no content until the current card is ready.
 * A card whose context is already available can be shown immediately.
 * `DATA_CHANGE` animations are unavailable across card replacements because the previous
 * card leaves composition while the new one is prepared.
 * [modifier] applies to the card.
 *
 * [onContentApplied] runs after Compose applies the card's root content. Layout may still be pending.
 * Rebinding, leaving composition, or [DivViewHost.unbind] cancels pending preparation.
 */
@Composable
@ExperimentalApi
public fun AsyncDivView(
    data: DivData,
    modifier: Modifier = Modifier,
    placeholder: (@Composable () -> Unit)? = null,
    onContentApplied: (DivData) -> Unit = {},
) {
    AsyncDivViewBinding(
        data,
        modifier,
        placeholder,
        onContentApplied,
        readyData = data,
    ) { context ->
        prepareBinding(context, data)
    }
}

/**
 * Runs [loadData] on the context's default dispatcher, which defaults to
 * [kotlinx.coroutines.Dispatchers.Default], then prepares the card's context and expressions
 * before rendering. The provider is responsible for parsing the data.
 * Keep the same provider instance for the lifetime of a binding. A new provider replaces the
 * binding and cancels pending work. While the new card is pending, [placeholder] is displayed
 * if provided. Handle expected loading failures inside [loadData].
 *
 * `DATA_CHANGE` animations are unavailable across card replacements because the previous
 * card leaves composition while the new one is prepared.
 * [onContentApplied] runs after Compose applies the card's root content.
 */
@Composable
@ExperimentalApi
public fun AsyncDivView(
    loadData: suspend () -> DivData,
    modifier: Modifier = Modifier,
    placeholder: (@Composable () -> Unit)? = null,
    onContentApplied: (DivData) -> Unit = {},
) {
    AsyncDivViewBinding(loadData, modifier, placeholder, onContentApplied) { context ->
        val data = withContext(context.component.defaultDispatcher) { loadData() }
        prepareBinding(context, data)
    }
}
