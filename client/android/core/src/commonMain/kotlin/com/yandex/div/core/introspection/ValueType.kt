package com.yandex.div.core.introspection

import com.yandex.div.core.annotations.ExperimentalApi
import com.yandex.div.core.type.DataArray
import com.yandex.div.core.type.DataObject

/**
 * The result type requested by a [ValueReader] client.
 */
@ExperimentalApi
public sealed class ValueType<T : Any> {
    public object String : ValueType<kotlin.String>()
    public object Integer : ValueType<Long>()
    public object Number : ValueType<Double>()
    public object Boolean : ValueType<kotlin.Boolean>()

    /**
     * Preserves URL references, including relative paths, without validating their syntax.
     */
    public object Url : ValueType<com.yandex.div.core.type.Url>()

    public object Color : ValueType<com.yandex.div.core.type.Color>()
    public object DateTime : ValueType<com.yandex.div.core.type.DateTime>()
    public object Object : ValueType<DataObject>()
    public object Array : ValueType<DataArray>()
}
