package com.yandex.div.compose.actions

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.yandex.div.compose.di.DivViewScope
import com.yandex.div.model.DivAction
import com.yandex.div.runtime.expression.ExpressionResolver
import com.yandex.div.runtime.expression.evaluate
import dev.zacsweers.metro.Inject

/**
 * Provides access to the current context menu.
 */
@DivViewScope
@Inject
internal class ActionMenuHolder {
    var menuItems: List<DivAction.MenuItem> by mutableStateOf(emptyList())
    var expandedMenuAction: DivAction? by mutableStateOf(null)

    fun showIfNeeded(action: DivAction, expressionResolver: ExpressionResolver) {
        val items = action.getEnabledMenuItems(expressionResolver)
        if (items.isNotEmpty()) {
            menuItems = items
            expandedMenuAction = action
        }
    }

    fun dismiss() {
        menuItems = emptyList()
        expandedMenuAction = null
    }
}

private fun DivAction.getEnabledMenuItems(
    expressionResolver: ExpressionResolver
): List<DivAction.MenuItem> {
    val items = menuItems ?: return emptyList()
    return items.filter { it.hasEnabledActions(expressionResolver) }
}

private fun DivAction.MenuItem.hasEnabledActions(
    expressionResolver: ExpressionResolver
): Boolean {
    val actions = actions ?: action?.let { listOf(it) } ?: return false
    return actions.any { it.isEnabled.evaluate(expressionResolver) }
}
