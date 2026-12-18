package com.yandex.div.compose.actions

import com.yandex.div.core.json.JsonObject
import com.yandex.div.runtime.expression.ExpressionResolver
import com.yandex.div.runtime.variable.VariableSource

/**
 * Data associated with a custom  DivKit action (action with `"type": "custom"`).
 *
 * @property scopeId `scope_id` of the action.
 * @property scopeExpressionResolver evaluates expressions for the element with [scopeId].
 * Of several such elements it is the one nearest to the element that triggered the action. It is
 * null when the action has no `scope_id`, when the element is not found and when none of several
 * elements is nearer than the others.
 * @property scopeVariableSource provides access to variables in the same scope.
 */
@ConsistentCopyVisibility
public data class DivCustomActionData internal constructor(
    val id: String?,
    val payload: JsonObject?,
    val source: DivActionSource,
    val scopeId: String? = null,
    val scopeExpressionResolver: ExpressionResolver? = null,
    val scopeVariableSource: VariableSource? = null,
)
