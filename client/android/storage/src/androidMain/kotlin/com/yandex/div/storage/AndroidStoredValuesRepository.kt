package com.yandex.div.storage

import android.content.Context
import androidx.sqlite.SQLiteException
import com.yandex.div.core.annotations.InternalApi
import com.yandex.div.core.json.JsonObject
import com.yandex.div.storage.database.createAndroidDatabaseOpenHelper
import com.yandex.div.storage.internal.DivStorage
import com.yandex.div.storage.internal.RawJsonRepository

@InternalApi
public fun createAndroidStoredValuesRepository(context: Context): StoredValuesRepository {
    val storage = DivStorage(
        codec = object : StorageCodec<JsonObject> {
            override fun encode(value: JsonObject): ByteArray {
                return value.toString().encodeToByteArray()
            }

            override fun decode(bytes: ByteArray): JsonObject {
                return JsonObject(bytes.decodeToString())
            }
        },
        openHelperProvider = { name, version, create, upgrade ->
            createAndroidDatabaseOpenHelper(
                context, name, version, create, upgrade, reportOpenTime = {},
            )
        },
        sqlExceptionFactory = ::SQLiteException,
    )
    return createPersistentStoredValuesRepository(RawJsonRepository(storage))
}
