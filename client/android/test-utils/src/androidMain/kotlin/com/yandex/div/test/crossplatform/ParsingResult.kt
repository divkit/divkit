package com.yandex.div.test.crossplatform

import org.json.JSONObject

public sealed class ParsingResult<out T> {

    public class Success<out T>(public val value: T) : ParsingResult<T>() {
        override fun toString(): String = value.toString()
    }

    public class Error(
        private val fileName: String,
        private val json: JSONObject? = null,
        private val error: Exception
    ) : ParsingResult<Nothing>() {
        public fun throwException(): Nothing {
            if (json == null) {
                throw Exception("$fileName parsing failed", error)
            }
            throw Exception(
                "Test case parsing failed: $fileName, $json",
                error
            )
        }

        override fun toString(): String = "$fileName/${error.message ?: "?"}"
    }

    public fun getOrThrow(): T {
        when (this) {
            is Success -> return value
            is Error -> throwException()
        }
    }
}
