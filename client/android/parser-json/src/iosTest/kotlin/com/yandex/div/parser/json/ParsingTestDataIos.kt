@file:OptIn(kotlinx.cinterop.ExperimentalForeignApi::class)

package com.yandex.div.parser.json

import kotlinx.cinterop.readBytes
import kotlinx.cinterop.toKString
import platform.Foundation.NSFileManager
import platform.posix.getenv

private val testDataRoot: String
    get() = checkNotNull(getenv("DIVKIT_TEST_DATA")?.toKString())

internal actual fun loadParsingTestData(): Map<String, String> {
    val root = "$testDataRoot/parsing_test_data"
    val files = NSFileManager.defaultManager
    val entries = checkNotNull(files.subpathsAtPath(root)) { "Parsing fixtures directory is missing: $root" }
    return entries.filterIsInstance<String>().filter { it.endsWith(".json") }.associateWith { path ->
        readFixture("$root/$path")
    }
}

internal actual fun loadTestDataFile(path: String): String = readFixture("$testDataRoot/$path")

private fun readFixture(path: String): String {
    val data = checkNotNull(NSFileManager.defaultManager.contentsAtPath(path)) { "Unable to read fixture: $path" }
    return data.bytes?.readBytes(data.length.toInt())?.decodeToString(throwOnInvalidSequence = true).orEmpty()
}
