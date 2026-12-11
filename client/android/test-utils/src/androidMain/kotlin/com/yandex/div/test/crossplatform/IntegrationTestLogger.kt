package com.yandex.div.test.crossplatform

import com.yandex.div.json.ParsingErrorLogger

public class IntegrationTestLogger : ParsingErrorLogger {

    private val _messages = mutableListOf<String>()
    public val messages: List<String> get() = _messages

    override fun logError(e: Exception) {
        val message = e.cause?.message ?: e.message
        message?.let { _messages.add(it) }
    }

    public fun logErrorDirectly(e: Throwable) {
        generateSequence(e) { it.cause }
            .mapNotNull { it.message }
            .forEach { _messages.add(it) }
    }
}
