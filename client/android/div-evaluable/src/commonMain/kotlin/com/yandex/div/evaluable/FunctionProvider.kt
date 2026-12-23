package com.yandex.div.evaluable

/**
 * Interface for providing functions.
 */
public interface FunctionProvider {

    public fun get(name: String, args: List<EvaluableType>): Function

    public fun getMethod(name: String, args: List<EvaluableType>): Function
}
