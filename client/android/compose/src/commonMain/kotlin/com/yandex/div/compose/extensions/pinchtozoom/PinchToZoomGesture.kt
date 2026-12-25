package com.yandex.div.compose.extensions.pinchtozoom

import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Offset

internal class PinchToZoomGesture {
    var state by mutableStateOf<PinchToZoomState?>(null)
    private var popupReady by mutableStateOf(false)

    val sourceVisible by derivedStateOf { state == null || !popupReady }

    fun onPopupReady() {
        popupReady = true
    }

    fun onPopupDisposed() {
        popupReady = false
    }

    fun update(scale: Float, pan: Offset) {
        state = state?.updated(scale, pan)
    }

    fun finish() {
        state = state?.finishing()
    }
}
