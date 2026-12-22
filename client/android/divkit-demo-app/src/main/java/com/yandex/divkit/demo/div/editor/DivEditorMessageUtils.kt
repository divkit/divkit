package com.yandex.divkit.demo.div.editor

import android.content.Context
import android.view.Surface
import androidx.core.content.edit
import com.yandex.div.core.json.JsonArray
import com.yandex.div.core.json.JsonObject
import com.yandex.divkit.demo.BuildConfig
import com.yandex.divkit.demo.utils.windowManager
import java.util.UUID

private const val DIV_EDITOR_PREFS = "div_editor_prefs"
private const val DIV_EDITOR_FINGERPRINT_KEY = "fingerprint"

object DivEditorMessageUtils {

    fun JsonObject.Builder.addMetadata(context: Context) {
        val display = context.windowManager.defaultDisplay
        val orientation = when (display.rotation) {
            Surface.ROTATION_90, Surface.ROTATION_270 -> "album"
            else -> "portrait"
        }
        val metadata = JsonObject {
            put("app", BuildConfig.APPLICATION_ID)
            put("version", BuildConfig.VERSION_NAME)
            put("os", "android")
            put("device", "${android.os.Build.MANUFACTURER}, ${android.os.Build.MODEL}")
            put("sdk_name", android.os.Build.VERSION.RELEASE)
            put("sdk", "${android.os.Build.VERSION.SDK_INT}")
            put("width", display.width)
            put("height", display.height)
            put("density", context.resources.displayMetrics.density)
            put("orientation", orientation)
            put("client_id", context.getFingerprint())
        }
        put("device", metadata)
    }

    fun JsonObject.Builder.addExceptions(exceptions: List<Exception>) {
        val errors = JsonArray {
            for (exception in exceptions) {
                add(JsonObject {
                    put("message", exception.message)
                    put("stack", JsonArray { addStackTrace(exception) })
                })
            }
        }
        put("errors", errors)
    }

    private fun JsonArray.Builder.addStackTrace(exception: Throwable) {
        for (element in exception.stackTrace) {
            val clazz = element.className
            val func = element.methodName
            val line = "${element.fileName}:${element.lineNumber}"
            add("at $clazz$$func($line)")
        }
        val cause = exception.cause ?: return
        add("Caused by ${cause.message}")
        addStackTrace(cause)
    }

    private fun Context.getFingerprint(): String {
        val prefs = getSharedPreferences(DIV_EDITOR_PREFS, Context.MODE_PRIVATE)
        if (!prefs.contains(DIV_EDITOR_FINGERPRINT_KEY)) {
            prefs.edit {
                putString(DIV_EDITOR_FINGERPRINT_KEY, UUID.randomUUID().toString())
            }
        }
        return prefs.getString(DIV_EDITOR_FINGERPRINT_KEY, "") as String
    }
}
