package com.yandex.div.core.view2

import com.yandex.div.internal.Assert
import org.robolectric.shadows.ShadowChoreographer
import org.robolectric.shadows.ShadowLooper
import org.robolectric.shadows.ShadowSystemClock

internal fun advanceOneFrame() {
    ShadowSystemClock.advanceBy(ShadowChoreographer.getFrameDelay())
    ShadowLooper.idleMainLooper()
}

inline fun disableAssertions(crossinline block: () -> Unit) {
    val previousValue = Assert.isEnabled
    Assert.isEnabled = false
    try {
        block()
    } finally {
        Assert.isEnabled = previousValue
    }
}
