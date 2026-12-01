package com.yandex.div.model.value

import com.yandex.div.core.annotations.InternalApi

public fun interface ValueValidator<T> {
    public fun isValid(value: T): Boolean
}

public fun interface ListValidator<T> {
    public fun isValid(value: List<T>): Boolean
}

private val ALWAYS_VALID: ValueValidator<Any?> = ValueValidator { true }

private val ALWAYS_VALID_LIST: ListValidator<Any?> = ListValidator { true }

@InternalApi
@Suppress("UNCHECKED_CAST")
public fun <T> alwaysValid(): ValueValidator<T> = ALWAYS_VALID as ValueValidator<T>

@InternalApi
@Suppress("UNCHECKED_CAST")
public fun <T> alwaysValidList(): ListValidator<T> = ALWAYS_VALID_LIST as ListValidator<T>
