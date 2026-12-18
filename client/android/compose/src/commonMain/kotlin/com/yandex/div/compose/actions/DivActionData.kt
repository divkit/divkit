package com.yandex.div.compose.actions

import com.yandex.div.core.json.JsonObject
import com.yandex.div.core.type.Url

/**
 * Data associated with a DivKit action.
 */
@ConsistentCopyVisibility
public data class DivActionData internal constructor(
    val id: String?,
    val payload: JsonObject?,
    val source: DivActionSource,
    val url: Url?,
    @Deprecated("Use custom actions or payload to pass application-specific parameters.")
    val logUrl: Url? = null,
    @Deprecated("Use custom action or payload to pass application-specific parameters.")
    val referer: Url? = null,
)
