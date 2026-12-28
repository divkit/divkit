package com.yandex.div.compose.actions

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.remember
import com.yandex.div.compose.expressions.observedValue
import com.yandex.div.compose.utils.canHaveChildren
import com.yandex.div.model.Div
import com.yandex.div.model.DivAccessibility.Mode
import com.yandex.div.model.DivBase
import com.yandex.div.model.DivInput
import com.yandex.div.model.DivSlider
import com.yandex.div.model.DivSwitch
import com.yandex.div.model.DivVisibility

/**
 * Stores menu visibility for a composed Div subtree and the lifetime of its menu callbacks.
 */
internal class AccessibilityMenuScope(
    /**
     * Hides this element's menu, including both slider thumbs, due to local or ancestor state.
     */
    val hidesOwnMenu: Boolean,
    /**
     * Hides descendant menus; MERGE sets this even when the element's own menu remains visible.
     */
    val hidesDescendantMenus: Boolean,
) {
    /**
     * Becomes true after scope replacement or removal, invalidating its retained menu callbacks.
     */
    var isDisposed = false
}

internal val LocalAccessibilityMenuScope = compositionLocalOf {
    AccessibilityMenuScope(hidesOwnMenu = false, hidesDescendantMenus = false)
}

// A slider shares one scope between both thumbs. Other leaves only need a scope for their own menu.
internal val Div.usesLocalMenu: Boolean
    get() = !canHaveChildren && this !is Div.Slider

@Composable
internal fun WithAccessibilityMenuScope(
    div: Div,
    visibility: DivVisibility,
    content: @Composable () -> Unit,
) {
    if (div.usesLocalMenu) {
        content()
        return
    }
    val scope = rememberAccessibilityMenuScope(div.value(), visibility)
    CompositionLocalProvider(LocalAccessibilityMenuScope provides scope, content = content)
}

@Composable
internal fun rememberAccessibilityMenuScope(
    data: DivBase,
    visibility: DivVisibility,
): AccessibilityMenuScope {
    val parent = LocalAccessibilityMenuScope.current
    val mode = data.accessibility?.mode?.observedValue()
    val hasMenu = !data.accessibility?.menu.isNullOrEmpty() ||
        (data is DivSlider && !data.secondaryValueAccessibility?.menu.isNullOrEmpty())
    val enabled = if (hasMenu) {
        when (data) {
            is DivSlider -> data.isEnabled.observedValue()
            is DivSwitch -> data.isEnabled.observedValue()
            is DivInput -> data.isEnabled.observedValue()
            else -> true
        }
    } else {
        true
    }
    val hidesOwnMenu = parent.hidesDescendantMenus || !enabled || mode == Mode.EXCLUDE ||
        visibility != DivVisibility.VISIBLE
    val hidesDescendantMenus = hidesOwnMenu || mode == Mode.MERGE
    val scope = if (!hasMenu && hidesOwnMenu == parent.hidesOwnMenu &&
        hidesDescendantMenus == parent.hidesDescendantMenus) {
        parent
    } else {
        remember(data, hidesOwnMenu, hidesDescendantMenus) {
            AccessibilityMenuScope(
                hidesOwnMenu = hidesOwnMenu,
                hidesDescendantMenus = hidesDescendantMenus,
            )
        }
    }
    if (hasMenu) {
        DisposableEffect(scope) {
            onDispose {
                scope.isDisposed = true
            }
        }
    }
    return scope
}
