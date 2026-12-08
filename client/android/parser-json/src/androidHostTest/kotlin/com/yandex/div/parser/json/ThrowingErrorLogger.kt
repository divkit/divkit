package com.yandex.div.parser.json

import com.yandex.div.parser.json.logger.ParsingErrorLogger

class ThrowingErrorLogger : ParsingErrorLogger {
    override fun logError(error: Exception) = throw LoggedException(error)
}

class LoggedException(cause: Exception) : RuntimeException(cause)
