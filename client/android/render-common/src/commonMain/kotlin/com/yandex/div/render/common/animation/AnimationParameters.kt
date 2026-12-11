package com.yandex.div.render.common.animation

import com.yandex.div.core.annotations.InternalApi
import com.yandex.div.model.DivAnimationDirection

@InternalApi
public val DivAnimationDirection.isReversed: Boolean
    get() = this == DivAnimationDirection.REVERSE || this == DivAnimationDirection.ALTERNATE_REVERSE

@InternalApi
public val DivAnimationDirection.isAlternated: Boolean
    get() = this == DivAnimationDirection.ALTERNATE || this == DivAnimationDirection.ALTERNATE_REVERSE

/** Returns the zero-based index of the last iteration from the evaluated iteration count. */
@InternalApi
public fun lastAnimationIteration(iterations: Long): Long = iterations - 1
