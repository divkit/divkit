package com.yandex.div.test.crossplatform

import com.yandex.div.core.json.JsonObject
import com.yandex.div.core.type.DateTime
import java.io.File
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import kotlin.test.fail

public const val TEST_DATA_PATH: String = "../../../test_data"

public object ParsingUtils {

    /**
     * Robolectric discovers parameterized tests on the host JVM before Android APIs are available.
     */
    public fun <T : Any> parseJsonFiles(
        relativePath: String,
        parseAction: (file: File, json: JsonObject) -> List<ParsingResult<T>>
    ): List<ParsingResult<T>> {
        return parseSelectedFiles(File(TEST_DATA_PATH, relativePath)) { file ->
            val json = JsonObject(file.readText())
            if (json.isForAndroid) {
                parseAction(file, json)
            } else {
                emptyList()
            }
        }
    }

    public fun <T : Any> parseSelectedFiles(
        directory: File,
        parseAction: (File) -> List<ParsingResult<T>>
    ): List<ParsingResult<T>> {
        val filter = System.getProperty("divkit.test.filter")?.takeIf { it.isNotBlank() }
        val results = mutableListOf<ParsingResult<T>>()
        getFiles(directory).forEach { file ->
            if (!file.isSelected(filter)) {
                return@forEach
            }
            try {
                results.addAll(parseAction(file))
            } catch (e: Exception) {
                results.add(ParsingResult.Error(fileName = file.name, error = e))
                return@forEach
            }
        }

        if (filter != null && results.isEmpty()) {
            fail("No files match filter: $filter")
        }

        return results
    }

    private fun getFiles(dir: File): List<File> {
        val (directories, files) = dir.listFiles().orEmpty()
            .partition { it.isDirectory }
        return arrayListOf<File>().apply {
            addAll(files.filter { file -> file.extension == "json" })
            addAll(directories.flatMap { getFiles(it) })
        }
    }
}

public val JsonObject.isForAndroid: Boolean
    get() {
        val platforms = optArray("platforms") ?: return true
        return (0 until platforms.length()).any { platforms.getString(it) == "android" }
    }

public val JsonObject.androidSnapshotFontScale: Float?
    get() {
        val value = optObject("configuration")?.opt("font_scale") ?: return null
        val scale = (value as? Number)?.toFloat()
        require(scale != null && scale.isFinite() && scale > 0) {
            "font_scale must be a positive finite number"
        }
        return scale
    }

public fun parseDateTime(utcString: String): DateTime {
    val dateFormat = SimpleDateFormat("yyyy-MM-dd hh:mm:ss", Locale.getDefault())
    val date: Date = dateFormat.parse(utcString)!!
    return DateTime.create(date.time + Calendar.getInstance().timeZone.rawOffset)
}

private fun File.isSelected(filter: String?): Boolean {
    return filter == null || invariantSeparatorsPath.endsWith("/$filter")
}
