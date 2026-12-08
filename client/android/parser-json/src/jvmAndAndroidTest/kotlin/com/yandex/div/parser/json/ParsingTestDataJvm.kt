package com.yandex.div.parser.json

import java.io.File

private val testDataRoot: File
    get() = File(checkNotNull(System.getenv("DIVKIT_TEST_DATA")))

internal actual fun loadParsingTestData(): Map<String, String> {
    val root = testDataRoot.resolve("parsing_test_data")
    check(root.isDirectory) { "Parsing fixtures directory is missing: $root" }
    return root.walkTopDown()
        .filter { it.isFile && it.extension == "json" }
        .associate { it.relativeTo(root).invariantSeparatorsPath to it.readText() }
}

internal actual fun loadTestDataFile(path: String): String = testDataRoot.resolve(path).readText()
