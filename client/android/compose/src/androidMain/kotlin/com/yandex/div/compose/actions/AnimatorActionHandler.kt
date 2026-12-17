package com.yandex.div.compose.actions

import com.yandex.div.compose.animation.AnimatorStorage
import com.yandex.div.model.DivActionAnimatorStart
import com.yandex.div.model.DivActionAnimatorStop
import dev.zacsweers.metro.Inject

@Inject
internal class AnimatorActionHandler(
    private val animatorStorage: AnimatorStorage,
) {
    fun handle(scopeId: String?, action: DivActionAnimatorStart) {
        if (scopeId != null) {
            animatorStorage.start(scopeId, action)
        }
    }

    fun handle(scopeId: String?, action: DivActionAnimatorStop) {
        if (scopeId != null) {
            animatorStorage.stop(scopeId, action.animatorId)
        }
    }
}

