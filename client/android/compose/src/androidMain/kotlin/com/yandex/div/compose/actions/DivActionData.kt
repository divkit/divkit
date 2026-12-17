package com.yandex.div.compose.actions

import android.net.Uri
import com.yandex.div.core.json.JsonObject

/**
 * Data associated with a DivKit action.
 */
@ConsistentCopyVisibility
public data class DivActionData internal constructor(
    val id: String?,
    val payload: JsonObject?,
    val source: DivActionSource,
    val url: Uri?,
    @Deprecated("Use custom actions or payload to pass application-specific parameters.")
    val logUrl: Uri? = null,
    @Deprecated("Use custom action or payload to pass application-specific parameters.")
    val referer: Uri? = null,
)
