package com.yandex.div.test.data

import com.yandex.div.core.type.DataArray
import com.yandex.div.core.type.DataObject

/**
 * Creates a [DataObject] that is not backed by JSON, like the ones external providers and functions may return.
 */
public fun dataObject(vararg entries: Pair<String, Any?>): DataObject =
    com.yandex.div.test.model.dataObject(*entries)

/**
 * Creates a [DataArray] that is not backed by JSON, like the ones external providers and functions may return.
 */
public fun dataArray(vararg values: Any?): DataArray = com.yandex.div.test.model.dataArray(*values)
