package com.yandex.div.compose

import com.yandex.div.core.annotations.ExperimentalApi

/**
 * Enumerates the moments at which the actions of a completed tap or double tap are run.
 *
 * - [IMMEDIATE] — run the actions while the touch event that completes the gesture is dispatched.
 * - [AFTER_NEXT_FRAME] — run the actions after the next frame, so that handling them does not
 *   delay the frame that follows the touch. The actions are dropped if the element leaves
 *   composition or its card is replaced before that frame.
 *
 * Actions triggered through accessibility services or a keyboard always run immediately.
 *
 *     val configuration = divConfiguration {
 *         tapActionDispatchMode = TapActionDispatchMode.AFTER_NEXT_FRAME
 *     }
 */
@ExperimentalApi
public enum class TapActionDispatchMode {
    IMMEDIATE,
    AFTER_NEXT_FRAME,
}
