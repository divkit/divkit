package com.yandex.div.compose.screenshot

import androidx.compose.ui.unit.LayoutDirection
import com.yandex.div.core.json.JsonObject
import com.yandex.div.test.crossplatform.InteractiveScreenshotTestData.Step
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertIs
import kotlin.test.assertNotNull

class InteractiveScreenshotTestConfigurationTest {

    @Test
    fun `action payload is parsed on the host JVM`() {
        val configuration = InteractiveScreenshotTestConfiguration(
            name = "test",
            json = JsonObject(
                """
                {
                  "div_data": {},
                  "steps": [{
                    "type": "div_action",
                    "action": {
                      "log_id": "change_color",
                      "typed": { "type": "custom" },
                      "payload": { "color": "#FF0000" }
                    }
                  }]
                }
                """.trimIndent()
            ),
        )

        val step = assertIs<Step.Action>(configuration.steps.single())
        assertEquals("#FF0000", step.action.getObject("payload").getString("color"))
    }

    @Test
    fun `layoutDirection is parsed`() {
        val configuration = InteractiveScreenshotTestConfiguration(
            name = "test",
            json = JsonObject(
                """{"configuration":{"layout_direction":"rtl"},"div_data":{}}"""
            ),
        )

        assertEquals(LayoutDirection.Rtl, configuration.baseConfiguration.layoutDirection)
    }

    @Test
    fun `parseDivData() does not fail if fail_on_parsing_error is false`() {
        val configuration = InteractiveScreenshotTestConfiguration(
            name = "test",
            json = invalidDivDataJson().modify {
                put("configuration", JsonObject { put("fail_on_parsing_error", false) })
            },
        )

        assertNotNull(configuration.baseConfiguration.parseDivData())
    }

    @Test
    fun `parseDivData() fails by default`() {
        val configuration = InteractiveScreenshotTestConfiguration(
            name = "test",
            json = invalidDivDataJson(),
        )

        assertFailsWith<AssertionError> {
            configuration.baseConfiguration.parseDivData()
        }
    }

    private fun invalidDivDataJson() = JsonObject(
        """
        {
          "div_data": {
            "card": {
              "log_id": "test",
              "states": [
                {
                  "state_id": 0,
                  "div": {
                    "type": "container",
                    "items": [
                      { "type": "invalid" }
                    ]
                  }
                }
              ]
            }
          }
        }
        """.trimIndent()
    )
}
