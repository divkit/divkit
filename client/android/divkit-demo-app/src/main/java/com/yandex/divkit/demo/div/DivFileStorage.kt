package com.yandex.divkit.demo.div

import android.os.Environment
import com.yandex.div.core.json.JsonArray
import java.io.File
import java.util.concurrent.TimeUnit

/**
 * Use to save/load div data to json.
 */
class DivFileStorage {

    fun readJsonFromFile(fileName: String): JsonResult = File(fileName).readText().parseJson()

    fun saveJsonToFile(divData: JsonArray) {
        val timeStamp = TimeUnit.MILLISECONDS.toSeconds(System.currentTimeMillis()).toString(radix = 16)
        File(filesPath, "$timeStamp$JSON_FILE_EXT").writeText(divData.toString())
    }

    private val filesPath
        get() = FILES_PATH.also {
            File(it).apply { if (!exists()) mkdir() }
        }

    companion object {
        private const val JSON_FILE_EXT = ".json"
        private const val FILES_DIR = "div"
        private val EXT_STORAGE_PATH = Environment.getExternalStorageDirectory().path
        private val FILES_PATH = "$EXT_STORAGE_PATH/$FILES_DIR"
    }
}
