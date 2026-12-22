package com.yandex.div.rive

import com.yandex.div.serialization.DivKitJsonParser
import com.yandex.div2.DivCustom
import org.json.JSONObject
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertSame

class RivePropsParserTest {

    @Test
    fun `rive props reuse the result prepared by the configured parser`() {
        val custom = DivKitJsonParser.Builder().withRivePropsParser().build()
            .deserializeData(JSONObject("""
                {"log_id":"test","states":[{"state_id":0,"div":{
                    "type":"custom","custom_type":"rive_animation","custom_props":{"url":"asset.riv"}
                }}]}
            """.trimIndent())).states.single().div.value() as DivCustom
        val props = requireNotNull(
            custom.externalCustomProps?.getParsedSafely<DivRiveCustomProps>()
        ).getOrThrow()
        assertEquals(DivRiveCustomProps.DEFAULT.copy(url = "asset.riv"), props)
        assertSame(props, custom.riveAnimationProps)
    }

    @Test
    fun `unprepared models retain raw JSON fallback and defaults`() {
        val custom = DivCustom(
            customType = "rive_animation",
            customProps = JSONObject("""{"url":"old.riv"}"""),
        )
        assertEquals(DivRiveCustomProps.DEFAULT.copy(url = "old.riv"), custom.riveAnimationProps)
        assertSame(DivRiveCustomProps.DEFAULT, DivCustom(customType = "rive_animation").riveAnimationProps)
    }
}
