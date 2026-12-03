package com.yandex.div.compose.actions

import com.yandex.div.json.expressions.ExpressionResolver
import org.json.JSONObject

/**
 * Data associated with a custom  DivKit action (action with `"type": "custom"`).
 *
 * @property scopeId `scope_id` of the action.
 * @property scopeExpressionResolver gives the variables available to the element with [scopeId].
 * Of several such elements it is the one nearest to the element that triggered the action. It is
 * null when the action has no `scope_id`, when the element is not found and when none of several
 * elements is nearer than the others.
 */
@ConsistentCopyVisibility
public data class DivCustomActionData internal constructor(
    val id: String?,
    val payload: JSONObject?,
    val source: DivActionSource,
    val scopeId: String? = null,
    val scopeExpressionResolver: ExpressionResolver? = null,
)
