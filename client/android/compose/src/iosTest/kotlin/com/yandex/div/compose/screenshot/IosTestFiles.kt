@file:OptIn(ExperimentalForeignApi::class)

package com.yandex.div.compose.screenshot

import coil3.Uri
import coil3.pathSegments
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.readBytes
import kotlinx.cinterop.toKString
import platform.Foundation.NSFileManager
import platform.posix.getenv

internal fun testEnvironment(name: String): String? = getenv(name)?.toKString()

/**
 * Returns the absolute path to a file of the host machine by its [path] relative to the
 * `:compose` module. The directories have to be listed in the inputs of the test task.
 */
internal fun testFilePath(path: String): String {
    val projectDir = checkNotNull(testEnvironment("DIVKIT_TEST_PROJECT_DIR")) {
        "DIVKIT_TEST_PROJECT_DIR is not set"
    }
    return "$projectDir/$path"
}

internal fun readTestFile(relativePath: String): ByteArray {
    val path = testFilePath(relativePath)
    val data = checkNotNull(NSFileManager.defaultManager.contentsAtPath(path)) {
        "Unable to read $path"
    }
    return data.bytes?.readBytes(data.length.toInt()) ?: ByteArray(0)
}

/**
 * Returns paths to all JSON files in the directory, including nested ones, relative to it.
 */
internal fun findTestFiles(relativePath: String): List<String> {
    val path = testFilePath(relativePath)
    val files = checkNotNull(NSFileManager.defaultManager.subpathsAtPath(path)) {
        "Unable to list $path"
    }
    return files.map { it.toString() }.filter { it.endsWith(".json") }.sorted()
}

/**
 * Returns the local copy of a network image, the same one as in the Android screenshot tests.
 * Fails if there is no copy, so that the tests never access the network.
 */
internal fun loadTestImage(uri: Uri): ByteArray? {
    if (uri.scheme != "http" && uri.scheme != "https") return null
    val name = checkNotNull(uri.pathSegments.lastOrNull()) { "Missing image file name: $uri" }
    return readTestFile("../test-utils/src/androidMain/assets/images/$name")
}
