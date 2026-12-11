package com.yandex.div.runtime.action

import com.yandex.div.core.annotations.InternalApi
import com.yandex.div.core.type.Url
import com.yandex.div.runtime.storedvalue.StoredValue
import com.yandex.div.runtime.storedvalue.StoredValueScope
import kotlin.jvm.JvmStatic

/**
 * Action described by a `div-action://` url instead of a typed action.
 */
@InternalApi
public sealed class DivUntypedAction {

    public data class Download(
        val url: String,
    ) : DivUntypedAction()

    public data class HideTooltip(
        val id: String,
    ) : DivUntypedAction()

    public data class SetState(
        val id: String,
        val isTemporary: Boolean,
    ) : DivUntypedAction()

    public data class SetStoredValue(
        val name: String,
        val value: String,
        val type: StoredValue.Type,
        val scope: StoredValueScope,
        val lifetime: Long,
    ) : DivUntypedAction()

    public data class SetVariable(
        val name: String,
        val value: String,
    ) : DivUntypedAction()

    public data class ShowTooltip(
        val id: String,
        val isMultiple: Boolean,
    ) : DivUntypedAction()

    public data class Timer(
        val id: String,
        val action: String,
    ) : DivUntypedAction()

    public data class Video(
        val id: String,
        val action: String,
    ) : DivUntypedAction()

    public companion object {

        @JvmStatic
        public fun parse(url: Url): DivUntypedAction? {
            if (!url.isDivAction) {
                return null
            }

            when (url.authority) {
                "download" -> {
                    val downloadUrl = url.getQueryParameter("url") ?: return null
                    return Download(url = downloadUrl)
                }
                "hide_tooltip" -> {
                    val id = url.getQueryParameter("id") ?: return null
                    return HideTooltip(id = id)
                }
                "set_state" -> {
                    val id = url.getQueryParameter("state_id") ?: return null
                    return SetState(
                        id = id,
                        isTemporary = url.getBooleanQueryParameter("temporary", true),
                    )
                }
                "set_stored_value" -> {
                    val name = url.getQueryParameter("name") ?: return null
                    val value = url.getQueryParameter("value") ?: return null
                    val type = url.getQueryParameter("type")
                        ?.let { StoredValue.Type.fromString(it) }
                        ?: return null
                    val lifetime = url.getQueryParameter("lifetime")?.toLongOrNull() ?: return null
                    return SetStoredValue(
                        name = name,
                        value = value,
                        type = type,
                        scope = StoredValueScope.fromString(url.getQueryParameter("scope")),
                        lifetime = lifetime,
                    )
                }
                "set_variable" -> {
                    val name = url.getQueryParameter("name") ?: return null
                    val value = url.getQueryParameter("value") ?: return null
                    return SetVariable(name = name, value = value)
                }
                "show_tooltip" -> {
                    val id = url.getQueryParameter("id") ?: return null
                    return ShowTooltip(
                        id = id,
                        isMultiple = url.getBooleanQueryParameter("multiple", false),
                    )
                }
                "timer" -> {
                    val id = url.getQueryParameter("id") ?: return null
                    val action = url.getQueryParameter("action") ?: return null
                    return Timer(id = id, action = action)
                }
                "video" -> {
                    val id = url.getQueryParameter("id") ?: return null
                    val action = url.getQueryParameter("action") ?: return null
                    return Video(id = id, action = action)
                }
            }
            return null
        }
    }
}

@InternalApi
public val Url.isDivAction: Boolean
    get() = scheme == "div-action"
