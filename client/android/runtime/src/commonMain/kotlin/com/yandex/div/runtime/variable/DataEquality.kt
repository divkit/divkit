package com.yandex.div.runtime.variable

import com.yandex.div.core.type.DataArray
import com.yandex.div.core.type.DataObject

/**
 * JSON backends may compare containers by reference. Variable values are commonly reparsed between
 * document updates, so equal JSON must be compared recursively to avoid false change callbacks.
 */
internal fun DataObject.isStructurallyEqualTo(other: DataObject): Boolean {
    if (this === other) return true
    if (size != other.size) return false

    return keys.all { key ->
        other.containsKey(key) && opt(key).isDataValueEqualTo(other.opt(key))
    }
}

internal fun DataArray.isStructurallyEqualTo(other: DataArray): Boolean {
    if (this === other) return true
    if (size != other.size) return false

    return indices.all { index ->
        opt(index).isDataValueEqualTo(other.opt(index))
    }
}

private fun Any?.isDataValueEqualTo(other: Any?): Boolean {
    if (this === other) return true
    if (this == null || other == null) return false

    return when (this) {
        is DataObject if other is DataObject -> isStructurallyEqualTo(other)
        is DataArray if other is DataArray -> isStructurallyEqualTo(other)
        else -> this == other
    }
}
