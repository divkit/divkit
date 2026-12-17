package com.yandex.div.test.crossplatform


public class IntegrationTestLogger {

    private val _messages = mutableListOf<String>()
    public val messages: List<String> get() = _messages

    public fun logError(e: Exception) {
        val message = e.cause?.message ?: e.message
        message?.let { _messages.add(it) }
    }

    public fun logErrorDirectly(e: Throwable) {
        generateSequence(e) { it.cause }
            .mapNotNull { it.message }
            .forEach { _messages.add(it) }
    }
}
