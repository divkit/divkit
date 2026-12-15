package com.yandex.div.internal.util

import android.net.Uri
import androidx.core.net.toUri
import com.yandex.div.core.annotations.InternalApi
import com.yandex.div.core.type.Color
import com.yandex.div.core.type.Url
import com.yandex.div.data.VariableMutationException
import com.yandex.div.evaluable.types.createForExpression
import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject

@InternalApi
object ParsingValueUtils {

    fun String.parseAsLong(): Long {
        return try {
            this.toLong()
        } catch (e: NumberFormatException) {
            throw VariableMutationException("Failed to convert value to Long: $this", e)
        }
    }

    fun String.parseAsInt(): Int {
        return try {
            this.toInt()
        } catch (e: NumberFormatException) {
            throw VariableMutationException("Failed to convert value to Int: $this", e)
        }
    }

    fun String.parseAsBoolean(): Boolean {
        return toBooleanStrictOrNull() ?: parseAsInt().toBoolean()
            ?: throw VariableMutationException("Failed to convert value to Boolean: $this")
    }

    fun String.parseAsDouble(): Double {
        return try {
            this.toDouble()
        } catch (e: NumberFormatException) {
            throw VariableMutationException("Failed to convert value to Double: $this", e)
        }
    }

    fun String.parseAsColor(): Color {
        return try {
            Color.parse(this)
        } catch (e: IllegalArgumentException) {
            throw VariableMutationException(cause = e)
        }
    }

    fun String.parseAsUri(): Uri {
        return try {
            toUri()
        } catch (e: IllegalArgumentException) {
            throw VariableMutationException(cause = e)
        }
    }

    fun String.parseAsUrl(): Url {
        return try {
            Url.createForExpression(this)
        } catch (e: IllegalArgumentException) {
            throw VariableMutationException(cause = e)
        }
    }

    fun String.parseAsJsonObject(): JSONObject {
        return try {
            JSONObject(this)
        } catch (e: JSONException) {
            throw VariableMutationException(cause = e)
        }
    }

    fun String.parseAsJsonArray(): JSONArray {
        return try {
            JSONArray(this)
        } catch (e: JSONException) {
            throw VariableMutationException(cause = e)
        }
    }
}
