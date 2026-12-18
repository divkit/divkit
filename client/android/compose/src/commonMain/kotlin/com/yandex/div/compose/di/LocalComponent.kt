package com.yandex.div.compose.di

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import com.yandex.div.model.DivBase

internal val LocalComponent = staticCompositionLocalOf<DivLocalComponent> {
    error("DivLocalComponent not provided")
}

@Composable
internal inline fun WithLocalComponent(
    component: DivLocalComponent?,
    crossinline content: @Composable () -> Unit,
) {
    if (component == null || component === LocalComponent.current) {
        return content()
    }
    CompositionLocalProvider(LocalComponent provides component) { content() }
}

/**
 * An element with its own variables, functions or triggers is resolved in its own scope.
 */
internal val DivBase.declaresLocalScope: Boolean
    get() = !variables.isNullOrEmpty() ||
            !functions.isNullOrEmpty() ||
            !variableTriggers.isNullOrEmpty()
