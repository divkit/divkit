package com.yandex.div.test.crossplatform

import com.yandex.div.core.json.asJsonObject
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

public object LegacyParsingUtils {

    public fun <T : Any> parseFiles(
        relativePath: String,
        parseAction: (file: File, json: JSONObject) -> List<ParsingResult<T>>
    ): List<ParsingResult<T>> {
        return parseFiles(directory = File(TEST_DATA_PATH, relativePath), parseAction)
    }

    public fun <T : Any> parseFiles(
        directory: File,
        parseAction: (file: File, json: JSONObject) -> List<ParsingResult<T>>
    ): List<ParsingResult<T>> = ParsingUtils.parseSelectedFiles(directory) { file ->
        val json = JSONObject(file.readText())
        if (json.isForAndroid) parseAction(file, json) else emptyList()
    }
}

public val JSONObject.isForAndroid: Boolean
    get() = asJsonObject().isForAndroid

public val JSONObject.androidSnapshotFontScale: Float?
    get() = asJsonObject().androidSnapshotFontScale

public fun JSONArray?.toObjectList(): List<JSONObject> {
    if (this == null) return emptyList()
    return List(length(), ::getJSONObject)
}
