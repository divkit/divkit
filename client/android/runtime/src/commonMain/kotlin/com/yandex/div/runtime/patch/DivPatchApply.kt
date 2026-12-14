package com.yandex.div.runtime.patch

import com.yandex.div.core.annotations.InternalApi
import com.yandex.div.model.Div
import com.yandex.div.model.DivBase
import com.yandex.div.model.DivContainer
import com.yandex.div.model.DivCustom
import com.yandex.div.model.DivData
import com.yandex.div.model.DivGallery
import com.yandex.div.model.DivGrid
import com.yandex.div.model.DivPager
import com.yandex.div.model.DivPatch
import com.yandex.div.model.DivState
import com.yandex.div.model.DivTabs
import com.yandex.div.runtime.expression.EvaluationErrorLogger
import com.yandex.div.runtime.expression.ExpressionResolver
import com.yandex.div.runtime.expression.evaluate

private const val TAG = "DivPatchApply"

@InternalApi
@Suppress("TooManyFunctions")
public class DivPatchApply(
    private val patch: DivPatchMap,
    private val transformItem: ((Div) -> Div)? = null,
    private val errorLogger: EvaluationErrorLogger,
) {

    private val appliedPatches = mutableSetOf<String>()
    private val copies = mutableMapOf<DivBase, DivBase>()
    private var applicationCount = 0

    /**
     * Original divs mapped to their patched copies.
     */
    public val copiedDivs: Map<DivBase, DivBase>
        get() = copies

    public fun applyPatch(
        states: List<DivData.State>,
        resolver: ExpressionResolver
    ): List<DivData.State>? {
        val list = ArrayList<DivData.State>(states.size)
        for (oldState in states) {
            val div = oldState.div.applyPatch(resolver).getOrElse(0) {
                errorLogger.logError(
                    RuntimeException(
                        "Patch contains empty or invalid div for state '${oldState.stateId}'!"
                    )
                )
                return null
            }
            list.add(DivData.State(div, oldState.stateId))
        }

        if (patch.mode.evaluate(resolver) == DivPatch.Mode.TRANSACTIONAL &&
            appliedPatches.size != patch.patches.size
        ) {
            return null
        }
        return list
    }

    private fun Div.applyPatch(resolver: ExpressionResolver): List<Div> {
        val divId = value().id
        if (divId != null && patch.patches.containsKey(divId)) return applyPatchForSingleDiv()

        val previousApplicationCount = applicationCount
        val updated = when (this) {
            is Div.Container -> applyPatch(value, resolver)
            is Div.Grid -> applyPatch(value, resolver)
            is Div.Gallery -> applyPatch(value, resolver)
            is Div.Pager -> applyPatch(value, resolver)
            is Div.State -> applyPatch(value, resolver)
            is Div.Tabs -> applyPatch(value, resolver)
            is Div.Custom -> applyPatch(value, resolver)
            is Div.GifImage, is Div.Image, is Div.Indicator, is Div.Input,
            is Div.Select, is Div.Separator, is Div.Slider, is Div.Switch,
            is Div.Text, is Div.Video -> this
        }

        if (applicationCount == previousApplicationCount) return listOf(this)

        copies[value()] = updated.value()
        return listOf(updated)
    }

    private fun applyPatchForListOfDivs(
        divs: List<Div>?,
        resolver: ExpressionResolver
    ): List<Div>? {
        return divs?.flatMap { it.applyPatch(resolver) }
    }

    private fun Div.applyPatchForSingleDiv(): List<Div> {
        val divId = value().id ?: return listOf(this)
        val patchList = patch.patches[divId] ?: return listOf(this)
        appliedPatches += divId
        applicationCount++
        return transformItem?.let { patchList.map(it) } ?: patchList
    }

    private fun applyPatch(div: DivContainer, resolver: ExpressionResolver) = Div.Container(
        div.copy(items = applyPatchForListOfDivs(div.items, resolver))
    )

    private fun applyPatch(div: DivGrid, resolver: ExpressionResolver) = Div.Grid(
        div.copy(items = applyPatchForListOfDivs(div.items, resolver))
    )

    private fun applyPatch(div: DivGallery, resolver: ExpressionResolver) = Div.Gallery(
        div.copy(items = applyPatchForListOfDivs(div.items, resolver))
    )

    private fun applyPatch(div: DivPager, resolver: ExpressionResolver) = Div.Pager(
        div.copy(items = applyPatchForListOfDivs(div.items, resolver))
    )

    private fun applyPatch(div: DivState, resolver: ExpressionResolver) = Div.State(
        div.copy(states = applyPatchForListStates(div.states, resolver))
    )

    private fun applyPatch(div: DivCustom, resolver: ExpressionResolver) = Div.Custom(
        div.copy(items = applyPatchForListOfDivs(div.items, resolver))
    )

    private fun applyPatchForListStates(
        states: List<DivState.State>,
        resolver: ExpressionResolver,
    ): List<DivState.State> {
        val newStates = mutableListOf<DivState.State>()
        states.forEach { state ->
            val divId = state.div?.value()?.id
            val patchList = divId?.let { patch.patches[it] }
            when {
                divId != null && patchList?.size == 1 -> {
                    newStates.add(
                        state.copy(div = transformItem?.invoke(patchList[0]) ?: patchList[0])
                    )
                    appliedPatches += divId
                    applicationCount++
                }
                divId != null && patchList != null && patchList.isEmpty() -> {
                    appliedPatches += divId
                    applicationCount++
                }
                else -> newStates.add(state.tryApplyPatchToDiv(resolver))
            }
        }
        return newStates
    }

    private fun DivState.State.tryApplyPatchToDiv(resolver: ExpressionResolver): DivState.State {
        val newDivs = div?.applyPatch(resolver)
        return if (newDivs?.size == 1) copy(div = newDivs[0]) else this
    }

    private fun applyPatch(div: DivTabs, resolver: ExpressionResolver): Div.Tabs {
        val newTabItems = div.items.map { tabItem ->
            val newDivs = tabItem.div.applyPatch(resolver)
            if (newDivs.size == 1) {
                tabItem.copy(div = newDivs[0])
            } else {
                errorLogger.logError(
                    RuntimeException(
                        "Cannot patch tab content '${tabItem.div.value().id}'. " +
                            "Expected exactly one replacement div, got ${newDivs.size}."
                    )
                )
                tabItem
            }
        }
        return Div.Tabs(div.copy(items = newTabItems))
    }
}
