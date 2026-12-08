package com.yandex.div.parser.json.logger

import com.yandex.div.core.annotations.ExperimentalApi
import com.yandex.div.core.log.Log
import kotlin.jvm.JvmField

@ExperimentalApi
public fun interface ParsingErrorLogger {
    public fun logError(error: Exception)

    public fun logTemplateError(error: Exception, templateId: String) {
        logError(error)
    }

    public companion object {
        @JvmField
        public val LOG: ParsingErrorLogger = ParsingErrorLogger {
            Log.e("ParsingErrorLogger", "An error occurred during parsing", it)
        }
    }
}
