package com.yandex.div.storage

import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.yandex.div2.DivCustom
import org.json.JSONObject
import org.junit.runner.RunWith
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertSame
import kotlin.test.assertTrue

@RunWith(AndroidJUnit4::class)
class ExternalObjectStorageTest {

    private val loggedErrors = mutableListOf<Exception>()
    private val payload = DivDataRepository.Payload(
        divs = listOf(RawDataAndMetadata("card", JSONObject("""
            {
                "log_id": "test",
                "states": [{
                    "state_id": 0,
                    "div": {
                        "type": "custom",
                        "custom_type": "ad",
                        "custom_props": {"name": "ad"}
                    }
                }]
            }
        """.trimIndent()))),
        templates = emptyMap(),
    )

    @Test
    fun `memory and disk preserve custom props without preparing them`() {
        val repository = createRepository()
        val saved = repository.put(payload).customModel()
        val cached = repository.get(listOf("card")).customModel()
        val restored = createRepository().get(listOf("card")).customModel()

        assertSame(saved.customProps, cached.customProps)
        for (model in listOf(saved, cached, restored)) {
            assertEquals("ad", model.customProps?.getString("name"))
            assertNull(model.externalCustomProps)
        }
        assertTrue(loggedErrors.isEmpty())
    }

    private fun createRepository() = DivStorageComponent.create(
        ApplicationProvider.getApplicationContext(),
        errorLogger = { loggedErrors += it },
        databaseNamePrefix = "external-object-test",
    ).repository

    private fun DivDataRepositoryResult.customModel(): DivCustom {
        assertTrue(errors.isEmpty())
        return resultData.single().divData.states.single().div.value() as DivCustom
    }
}
