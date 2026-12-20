package com.yandex.div.compose.di

import androidx.compose.runtime.MutableState
import com.yandex.div.compose.actions.ActionMenuHolder
import com.yandex.div.compose.histogram.DivViewHistogramReporter
import com.yandex.div.compose.pager.DivPagerStateStorage
import com.yandex.div.compose.system.HapticFeedbackStorage
import com.yandex.div.compose.text.LabelTextStorage
import com.yandex.div.compose.tooltips.TooltipDrawObserverFactory
import com.yandex.div.compose.variables.DivCardVariableController
import com.yandex.div.model.DivData
import dev.zacsweers.metro.Named

@DivViewScope
internal expect interface DivViewComponent : DivViewComponentDependencies

/**
 * Adds card-level dependencies to the [DivViewDependencies] shared with [DivLocalComponent].
 */
internal interface DivViewComponentDependencies : DivViewDependencies {

    val actionMenuHolder: ActionMenuHolder
    val cardVariableController: DivCardVariableController
    val data: DivData
    val hapticFeedbackStorage: HapticFeedbackStorage
    val histogramReporter: DivViewHistogramReporter
    val labelTextStorage: LabelTextStorage
    val pagerStateStorage: DivPagerStateStorage
    val states: MutableState<List<DivData.State>>
    val tooltipDrawObserverFactory: TooltipDrawObserverFactory

    @get:Named(Names.ROOT_LOCAL_COMPONENT)
    val rootLocalComponent: Lazy<DivLocalComponent>
}
