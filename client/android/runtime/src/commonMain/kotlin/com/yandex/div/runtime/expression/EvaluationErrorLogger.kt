package com.yandex.div.runtime.expression

import kotlin.jvm.JvmField

public fun interface EvaluationErrorLogger {

    public fun logError(e: Exception)

    public companion object {

        @JvmField
        public val LOG: EvaluationErrorLogger = EvaluationErrorLogger(::logEvaluationError)
    }
}
