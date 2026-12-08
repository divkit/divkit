package com.yandex.div.parser.json.logger

internal class TemplateParsingErrorLogger(
    private val logger: ParsingErrorLogger,
    private val templateId: String
) : ParsingErrorLogger {

    override fun logError(error: Exception) = logger.logTemplateError(error, templateId)
}
