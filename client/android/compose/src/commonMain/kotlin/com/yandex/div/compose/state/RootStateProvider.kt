package com.yandex.div.compose.state

import com.yandex.div.model.DivData

internal interface RootStateProvider {
    fun getActiveRootState(states: List<DivData.State>): DivData.State?
}
