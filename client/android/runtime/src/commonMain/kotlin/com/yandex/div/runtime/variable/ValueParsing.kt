package com.yandex.div.runtime.variable

import com.yandex.div.core.json.JsonArray
import com.yandex.div.core.json.JsonObject
import com.yandex.div.core.type.Color
import com.yandex.div.core.type.Url
import com.yandex.div.evaluable.types.Url as EvaluableUrl

internal fun String.parseAsLong(): Long {
    return try {
        toLong()
    } catch (e: NumberFormatException) {
        throw VariableMutationException("Failed to convert value to Long: $this", e)
    }
}

internal fun String.parseAsBoolean(): Boolean {
    return toBooleanStrictOrNull() ?: parseAsInt().toBooleanOrNull()
        ?: throw VariableMutationException("Failed to convert value to Boolean: $this")
}

internal fun Int.toBooleanOrNull(): Boolean? = when (this) {
    0 -> false
    1 -> true
    else -> null
}

internal fun String.parseAsDouble(): Double {
    return try {
        toDouble()
    } catch (e: NumberFormatException) {
        throw VariableMutationException("Failed to convert value to Double: $this", e)
    }
}

internal fun String.parseAsColor(): Color {
    return try {
        Color.parse(this)
    } catch (e: IllegalArgumentException) {
        throw VariableMutationException(cause = e)
    }
}

internal fun String.parseAsUrl(): Url = parseUrl(Url::create)

internal fun String.parseAsJsonPropertyUrl(): Url = parseUrl {
    Url.createUnchecked(EvaluableUrl.from(it).value)
}

private inline fun String.parseUrl(create: (String) -> Url): Url {
    return try {
        create(this)
    } catch (e: IllegalArgumentException) {
        throw VariableMutationException(cause = e)
    }
}

internal fun String.parseAsJsonObject(): JsonObject {
    return try {
        JsonObject(this)
    } catch (e: IllegalArgumentException) {
        throw VariableMutationException(cause = e)
    }
}

internal fun String.parseAsJsonArray(): JsonArray {
    return try {
        JsonArray(this)
    } catch (e: IllegalArgumentException) {
        throw VariableMutationException(cause = e)
    }
}

private fun String.parseAsInt(): Int {
    return try {
        toInt()
    } catch (e: NumberFormatException) {
        throw VariableMutationException("Failed to convert value to Int: $this", e)
    }
}
