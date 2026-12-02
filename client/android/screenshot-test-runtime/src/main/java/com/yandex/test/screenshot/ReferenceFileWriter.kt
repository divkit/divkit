package com.yandex.test.screenshot

private const val REFERENCE_FILE_NAME = "reference-overrides.json"

/**
 * Keep in sync with `ReferenceFileReader`
 */
object ReferenceFileWriter {
    private val writer = TestFile(REFERENCE_FILE_NAME).open().writer()

    fun append(targetFile: String, compareWith: String) {
        writer.appendLine("""{"target":"$targetFile", "compareWith":"$compareWith"}""")
        writer.flush()
    }
}
