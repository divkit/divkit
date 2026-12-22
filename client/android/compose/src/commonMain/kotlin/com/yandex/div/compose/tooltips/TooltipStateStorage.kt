package com.yandex.div.compose.tooltips

import androidx.compose.runtime.MutableState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.mutableStateSetOf
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.structuralEqualityPolicy
import androidx.compose.ui.geometry.Rect
import com.yandex.div.compose.di.DivLocalComponent
import com.yandex.div.compose.di.DivViewScope
import com.yandex.div.compose.di.Names
import com.yandex.div.model.DivTooltip
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.Named
import kotlinx.coroutines.flow.first

/**
 * Tracks tooltips currently requested to be shown for a given [com.yandex.div.compose.DivView].
 *
 * The state is backed by Compose snapshot collections so that composables observing
 * anchors or [shownTooltipIds] are automatically recomposed when they change.
 */
@DivViewScope
@Suppress("TooManyFunctions")
@Inject
internal class TooltipStateStorage(
    @Named(Names.CARD_ID)
    private val cardId: String,
    private val tooltipRestrictor: DivTooltipRestrictor,
) {
    private val anchors = mutableStateMapOf<String, TooltipAnchorEntry>()
    private val pendingShows = mutableStateMapOf<String, PendingShow>()
    private val shownTooltips = mutableStateSetOf<String>()
    private val shownTooltipHistory = mutableSetOf<String>()
    private val displayedTooltips = mutableSetOf<String>()
    private val bringToTopEntries = mutableStateListOf<BringToTopEntry>()
    private val bringToTopIds by derivedStateOf(structuralEqualityPolicy()) {
        anchors.values.mapNotNull { entry ->
            entry.tooltip.bringToTopId.takeIf { entry.tooltip.substrateDiv != null }
        }.toSet()
    }

    fun show(id: String, multiple: Boolean = false): Boolean {
        if (id in shownTooltips) return true
        if (!multiple && id in shownTooltipHistory) return false

        val params = DivTooltipShowParams(
            cardId = cardId,
            tooltipId = id,
            multiple = multiple,
        )
        if (!tooltipRestrictor.decideShow(params).allowsShow) return false

        shownTooltips.add(id)
        return true
    }

    suspend fun showWhenLaidOut(id: String, multiple: Boolean): Boolean {
        val anchor = getAnchor(id) ?: return false
        if (anchor.bounds.value != null) return show(id, multiple)

        val pending = pendingShows.getOrPut(id, ::PendingShow)
        pending.waiters++
        try {
            snapshotFlow {
                pendingShows[id] !== pending || anchor.bounds.value != null
            }.first { it }
            return pendingShows[id] === pending && show(id, multiple)
        } finally {
            pending.waiters--
            if (pending.waiters == 0 && pendingShows[id] === pending) {
                pendingShows.remove(id)
            }
        }
    }

    fun onShown(id: String) {
        shownTooltipHistory.add(id)
        displayedTooltips.add(id)
    }

    fun onDismissed(id: String) {
        displayedTooltips.remove(id)
    }

    fun hasDisplayedTooltips(): Boolean {
        return displayedTooltips.isNotEmpty()
    }

    fun hide(id: String): Boolean {
        val cancelled = pendingShows.remove(id) != null
        return shownTooltips.remove(id) || cancelled
    }

    fun cancelAll() {
        pendingShows.clear()
        shownTooltips.clear()
    }

    fun isShown(id: String): Boolean {
        return shownTooltips.contains(id)
    }

    fun shownTooltipIds(): List<String> {
        return shownTooltips.toList()
    }

    fun register(entry: TooltipAnchorEntry) {
        val id = entry.tooltip.id
        val previous = anchors.put(id, entry)
        if (previous !== entry) {
            pendingShows.remove(id)
        }
    }

    fun unregister(entry: TooltipAnchorEntry) {
        val id = entry.tooltip.id
        if (anchors[id] === entry) {
            anchors.remove(id)
            pendingShows.remove(id)
        }
    }

    fun getAnchor(id: String): TooltipAnchorEntry? {
        return anchors[id]
    }

    fun isBringToTopTarget(id: String): Boolean = id in bringToTopIds

    fun register(entry: BringToTopEntry) {
        bringToTopEntries.add(entry)
    }

    fun unregister(entry: BringToTopEntry) {
        bringToTopEntries.remove(entry)
    }

    fun getBringToTopEntry(id: String): BringToTopEntry? =
        bringToTopEntries.firstOrNull { it.id == id }

    private class PendingShow {
        var waiters = 0
    }
}

internal data class TooltipAnchorEntry(
    val tooltip: DivTooltip,
    val localComponent: DivLocalComponent,
    val bounds: MutableState<Rect?> = mutableStateOf(null),
)

/**
 * The state path namespace of the content of the tooltip [id]: its states are stored apart from
 * the states of the card and of the substrate of the tooltip, which may have the same ids.
 */
internal fun tooltipStateNamespace(id: String): String = stateNamespace("tooltip", id)

/** The state path namespace of the substrate of the tooltip [id]. */
internal fun tooltipSubstrateStateNamespace(id: String): String = stateNamespace("tooltip_substrate", id)

/** The length keeps an id with `/` from running into the state path that follows the namespace. */
private fun stateNamespace(kind: String, id: String): String = "$kind#${id.length}#$id"
