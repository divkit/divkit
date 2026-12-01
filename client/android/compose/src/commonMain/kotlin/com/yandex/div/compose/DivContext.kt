package com.yandex.div.compose

import com.yandex.div.compose.di.DivContextComponent

/**
 * Dependencies and shared state for rendering DivKit cards.
 */
public expect class DivContext private constructor(
    component: DivContextComponent,
) {
    internal val component: DivContextComponent
}
