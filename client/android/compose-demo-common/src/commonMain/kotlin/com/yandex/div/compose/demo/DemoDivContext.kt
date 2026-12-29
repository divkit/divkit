package com.yandex.div.compose.demo

import androidx.compose.runtime.Composable
import com.yandex.div.compose.DivConfiguration
import com.yandex.div.compose.DivContext

/**
 * The context that every card of the demo is rendered with, as the cards of a host application are.
 * A platform creates it with what it requires for a context.
 */
@Composable
internal expect fun rememberDivContext(configuration: DivConfiguration): DivContext
