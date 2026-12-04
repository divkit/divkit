package com.yandex.div.test.crossplatform

import com.yandex.div.evaluable.types.DateTime
import com.yandex.div.internal.util.map
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import kotlin.test.fail

const val TEST_DATA_PATH = "../../../test_data"

object ParsingUtils {

    fun <T : Any> parseFiles(
        relativePath: String,
        parseAction: (file: File, json: JSONObject) -> List<ParsingResult<T>>
    ): List<ParsingResult<T>> {
        return parseFiles(directory = File(TEST_DATA_PATH, relativePath), parseAction)
    }

    fun <T : Any> parseFiles(
        directory: File,
        parseAction: (file: File, json: JSONObject) -> List<ParsingResult<T>>
    ): List<ParsingResult<T>> {
        val filter = System.getProperty("divkit.test.filter")?.takeIf { it.isNotBlank() }
        val results = mutableListOf<ParsingResult<T>>()
        getFiles(directory).forEach { file ->
            if (!file.isSelected(filter)) {
                return@forEach
            }
            try {
                val json = JSONObject(file.readText())
                if (json.isForAndroid) {
                    results.addAll(parseAction(file, json))
                }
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

val JSONObject.isForAndroid: Boolean
    get() = platforms?.contains("android") ?: true

val JSONObject.androidSnapshotFontScale: Float?
    get() {
        val value = optJSONObject("configuration")?.opt("font_scale") ?: return null
        val scale = (value as? Number)?.toFloat()
        require(scale != null && scale.isFinite() && scale > 0) {
            "font_scale must be a positive finite number"
        }
        return scale
    }

fun JSONArray?.toObjectList(): List<JSONObject> {
    if (this == null) {
        return emptyList()
    }
    val result = mutableListOf<JSONObject>()
    for (i in 0 until this.length()) {
        result.add(this.getJSONObject(i))
    }
    return result
}

fun parseDateTime(utcString: String): DateTime {
    val dateFormat = SimpleDateFormat("yyyy-MM-dd hh:mm:ss", Locale.getDefault())
    val date: Date = dateFormat.parse(utcString)!!
    return DateTime(
        timestampMillis = date.time + Calendar.getInstance().timeZone.rawOffset,
        timezone = TimeZone.getTimeZone("UTC")
    )
}

private fun File.isSelected(filter: String?): Boolean {
    return filter == null || invariantSeparatorsPath.endsWith("/$filter")
}

private val JSONObject.platforms: List<String>?
    get() = optJSONArray("platforms")?.map { it as String }
