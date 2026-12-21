package com.yandex.div.compose.di

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import com.yandex.div.compose.context.LocalDivViewContext
import com.yandex.div.compose.triggers.onComposition
import com.yandex.div.model.DivBase

internal val LocalComponent = staticCompositionLocalOf<DivLocalComponent> {
    error("DivLocalComponent not provided")
}

@Composable
internal inline fun WithLocalComponent(
    data: DivBase,
    crossinline content: @Composable () -> Unit
) {
    if (!data.declaresLocalScope) {
        return content()
    }

    val parentComponent = LocalComponent.current
    val component = LocalDivViewContext.current.getLocalComponent(
        data = data,
        parentComponent = parentComponent
    )
    if (component === parentComponent) {
        return content()
    }
    component.triggerStorage.onComposition()
    CompositionLocalProvider(LocalComponent provides component) {
        content()
    }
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
