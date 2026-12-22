package com.yandex.divkit.demo.div

import com.yandex.div.core.json.JsonObject
import com.yandex.div2.DivCustom
import com.yandex.divkit.demo.screenshot.parseScreenshotCard
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull

class ScenarioParserTest {

    @Test
    fun `Rive props are prepared for demo scenarios but not screenshots`() {
        val templates = JsonObject("""
            {"animation":{"type":"custom","custom_type":"rive_animation","custom_props":{"url":"asset.riv"}}}
        """.trimIndent())
        val card = JsonObject("""{"log_id":"test","states":[{"state_id":0,"div":{"type":"animation"}}]}""")
        val document = JsonObject {
            put("templates", templates)
            put("card", card)
        }

        val animation = parseDivData(templates, card).states.single().div.value() as DivCustom
        val screenshot = parseScreenshotCard(document).states.single().div.value() as DivCustom

        assertNotNull(animation.externalCustomProps)
        assertNull(screenshot.externalCustomProps)
        assertEquals("asset.riv", screenshot.customProps?.getString("url"))
    }
}
