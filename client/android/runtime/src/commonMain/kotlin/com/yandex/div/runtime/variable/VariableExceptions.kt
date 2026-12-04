package com.yandex.div.runtime.variable

public class VariableDeclarationException(
    message: String? = null,
    cause: Throwable? = null,
) : RuntimeException(message, cause)

public class VariableMutationException(
    message: String? = null,
    cause: Throwable? = null,
) : RuntimeException(message, cause)
