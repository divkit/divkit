package com.yandex.divkit.demo.utils

import androidx.core.net.toUri
import com.yandex.div.core.json.JsonObject
import com.yandex.div.core.json.asOrgJsonObject
import com.yandex.div.core.view2.Div2View
import com.yandex.div.data.DivParsingEnvironment
import com.yandex.div.json.ParsingErrorLogger
import com.yandex.div2.DivAction

/**
 * Dispatches an action, given as a JSON object or a URI string, to this [Div2View] via its own
 * action machinery, so built-in actions (e.g. `set_variable`, timers) are handled by the core
 * action performer and target the view that actually holds the data.
 */
fun Div2View.handleActionString(action: String) {
    val json = action.parseActionJson()
    if (json == null) {
        handleUri(action.toUri())
        return
    }
    val actionJson = try {
        json.asOrgJsonObject()
    } catch (e: IllegalArgumentException) {
        context.longToast("Invalid action: ${e.message}")
        return
    }
    val env = DivParsingEnvironment(ParsingErrorLogger.LOG)
    handleAction(DivAction(env, actionJson))
}

internal fun String.parseActionJson(): JsonObject? = try {
    JsonObject(this)
} catch (_: IllegalArgumentException) {
    null
}
