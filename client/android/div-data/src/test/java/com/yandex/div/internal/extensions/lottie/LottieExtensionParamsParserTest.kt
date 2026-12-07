package com.yandex.div.internal.extensions.lottie

import android.net.Uri
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.yandex.div.json.expressions.ExpressionResolver
import com.yandex.div.test.data.constant
import org.json.JSONArray
import org.json.JSONObject
import org.junit.runner.RunWith
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.test.fail

@RunWith(AndroidJUnit4::class)
class LottieExtensionParamsParserTest {
    private val assetMap = mutableMapOf<String, String>()
    private val rawResMap = mutableMapOf<String, Int>()
    private val expressionResolver = ExpressionResolver.EMPTY

    private val parser = LottieExtensionParamsParser(
        assetMapper = { assetMap[it] },
        rawResMapper = { rawResMap[it] },
        reportError = {
            if (!isErrorExpected) {
                fail(it)
            }
        }
    )

    private var isErrorExpected = false

    @Test
    fun `parse() returns null for empty json`() {
        assertNull(parser.parse(JSONObject(), expressionResolver))
    }

    @Test
    fun `parse() ignores params for empty lottie urls`() {
        listOf("", "empty://").forEach { url ->
            val json = JSONObject()
                .put("lottie_url", url)
                .put("lottie_json", JSONObject().put("value", "inline"))
                .put("repeat_count", "@{missing}")
                .put("repeat_mode", "@{missing}")

            assertEquals(
                LottieExtensionParams(
                    data = LottieData.Url(url),
                    isPlaying = constant(true),
                    repeatCount = 1,
                    repeatMode = LottieRepeatMode.RESTART,
                    repeats = emptyList(),
                    safeMode = false,
                ),
                parser.parse(json, expressionResolver),
            )
        }
    }

    @Test
    fun `parse() with lottie_url`() {
        val json = JSONObject()
            .put("lottie_url", "https://example.com/animation.json")

        assertEquals(
            LottieExtensionParams(
                data = LottieData.Url("https://example.com/animation.json"),
                isPlaying = constant(true),
                repeatCount = 1,
                repeatMode = LottieRepeatMode.RESTART,
                repeats = emptyList(),
                safeMode = false,
            ),
            parser.parse(json, expressionResolver)
        )
    }

    @Test
    fun `parse() with asset url maps url`() {
        assetMap["asset://local_animation.json"] = "mapped.json"

        val json = JSONObject()
            .put("lottie_url", "asset://local_animation.json")

        assertEquals(
            LottieExtensionParams(
                data = LottieData.Asset("mapped.json"),
                isPlaying = constant(true),
                repeatCount = 1,
                repeatMode = LottieRepeatMode.RESTART,
                repeats = emptyList(),
                safeMode = false,
            ),
            parser.parse(json, expressionResolver)
        )
    }

    @Test
    fun `parse() with asset url fails if mapper returns null`() {
        isErrorExpected = true

        val json = JSONObject()
            .put("lottie_url", "asset://local_animation.json")

        assertNull(parser.parse(json, expressionResolver))
    }

    @Test
    fun `parse() with divkit-asset url`() {
        val json = JSONObject()
            .put("lottie_url", "divkit-asset://local_animation.json")

        assertEquals(
            LottieExtensionParams(
                data = LottieData.Asset("divkit/local_animation.json"),
                isPlaying = constant(true),
                repeatCount = 1,
                repeatMode = LottieRepeatMode.RESTART,
                repeats = emptyList(),
                safeMode = false,
            ),
            parser.parse(json, expressionResolver)
        )
    }

    @Test
    fun `parse() with res url maps resource`() {
        rawResMap["res://local_animation.json"] = 123

        val json = JSONObject()
            .put("lottie_url", "res://local_animation.json")

        assertEquals(
            LottieExtensionParams(
                data = LottieData.RawRes(id = 123, url = "res://local_animation.json"),
                isPlaying = constant(true),
                repeatCount = 1,
                repeatMode = LottieRepeatMode.RESTART,
                repeats = emptyList(),
                safeMode = false,
            ),
            parser.parse(json, expressionResolver)
        )
    }

    @Test
    fun `parse() with res url fails if mapper returns null`() {
        isErrorExpected = true

        val json = JSONObject()
            .put("lottie_url", "res://local_animation.json")

        assertNull(parser.parse(json, expressionResolver))
    }

    @Test
    fun `parse() with lottie_json`() {
        val json = JSONObject()
            .put("lottie_json", JSONObject().put("key", "value"))

        assertEquals(
            LottieExtensionParams(
                data = LottieData.Json("{\"key\":\"value\"}"),
                isPlaying = constant(true),
                repeatCount = 1,
                repeatMode = LottieRepeatMode.RESTART,
                repeats = emptyList(),
                safeMode = false,
            ),
            parser.parse(json, expressionResolver)
        )
    }

    @Test
    fun `parse() prefers lottie_url over lottie_json`() {
        val json = JSONObject()
            .put("lottie_json", JSONObject().put("key", "value"))
            .put("lottie_url", "https://example.com/animation.json")

        assertEquals(
            LottieExtensionParams(
                data = LottieData.Url("https://example.com/animation.json"),
                isPlaying = constant(true),
                repeatCount = 1,
                repeatMode = LottieRepeatMode.RESTART,
                repeats = emptyList(),
                safeMode = false,
            ),
            parser.parse(json, expressionResolver)
        )
    }

    @Test
    fun `parse() with repeat_count and repeat_mode`() {
        val json = JSONObject()
            .put("lottie_url", "https://example.com/animation.json")
            .put("repeat_count", 4)
            .put("repeat_mode", "reverse")

        assertEquals(
            LottieExtensionParams(
                data = LottieData.Url("https://example.com/animation.json"),
                isPlaying = constant(true),
                repeatCount = 4,
                repeatMode = LottieRepeatMode.REVERSE,
                repeats = emptyList(),
                safeMode = false,
            ),
            parser.parse(json, expressionResolver)
        )
    }

    @Test
    fun `parse() uses defaults for invalid values`() {
        isErrorExpected = true

        val json = JSONObject()
            .put("lottie_url", "https://example.com/animation.json")
            .put("repeat_count", "invalid")
            .put("repeat_mode", "invalid")

        assertEquals(
            LottieExtensionParams(
                data = LottieData.Url("https://example.com/animation.json"),
                isPlaying = constant(true),
                repeatCount = 1,
                repeatMode = LottieRepeatMode.RESTART,
                repeats = emptyList(),
                safeMode = false,
            ),
            parser.parse(json, expressionResolver)
        )
    }

    @Test
    fun `parse() with is_playing`() {
        val json = JSONObject()
            .put("lottie_url", "https://example.com/animation.json")
            .put("is_playing", true)

        val params = parser.parse(json, expressionResolver)!!

        assertTrue(params.isPlaying.evaluate(expressionResolver))
    }

    @Test
    fun `is playing defaults to true when omitted`() {
        val json = JSONObject().put("lottie_url", "https://example.com/animation.json")

        val params = parser.parse(json, expressionResolver)!!

        assertTrue(params.isPlaying.evaluate(expressionResolver))
    }

    @Test
    fun `is playing preserves explicit false`() {
        val json = JSONObject()
            .put("lottie_url", "https://example.com/animation.json")
            .put("is_playing", false)

        val params = parser.parse(json, expressionResolver)!!

        assertFalse(params.isPlaying.evaluate(expressionResolver))
    }

    @Test
    fun `is playing defaults to true when expression fails`() {
        isErrorExpected = true
        val json = JSONObject()
            .put("lottie_url", "https://example.com/animation.json")
            .put("is_playing", "@{missing}")

        val params = parser.parse(json, expressionResolver)!!

        assertTrue(params.isPlaying.evaluate(expressionResolver))
    }

    @Test
    fun `parse() with repeats`() {
        val repeatJson = JSONObject()
            .put("repeat_count", 3)
            .put("repeat_mode", "reverse")
            .put("min_frame", 123)
            .put("max_frame", 321)
        val json = JSONObject()
            .put("lottie_url", "https://example.com/animation.json")
            .put("repeats", JSONArray().put(repeatJson))

        assertEquals(
            LottieExtensionParams(
                data = LottieData.Url("https://example.com/animation.json"),
                isPlaying = constant(true),
                repeatCount = 1,
                repeatMode = LottieRepeatMode.RESTART,
                repeats = listOf(
                    LottieRepeat(
                        count = 3,
                        mode = LottieRepeatMode.REVERSE,
                        minFrame = 123,
                        maxFrame = 321
                    )
                ),
                safeMode = false,
            ),
            parser.parse(json, expressionResolver)
        )
    }

    @Test
    fun `parse() skips invalid repeats entries`() {
        val json = JSONObject()
            .put("lottie_url", "https://example.com/animation.json")
            .put(
                "repeats",
                JSONArray()
                    .put("invalid")
                    .put(JSONObject().put("repeat_count", 3))
            )

        assertEquals(
            LottieExtensionParams(
                data = LottieData.Url("https://example.com/animation.json"),
                isPlaying = constant(true),
                repeatCount = 1,
                repeatMode = LottieRepeatMode.RESTART,
                repeats = listOf(
                    LottieRepeat(
                        count = 3,
                        mode = LottieRepeatMode.RESTART,
                        minFrame = null,
                        maxFrame = null
                    )
                ),
                safeMode = false,
            ),
            parser.parse(json, expressionResolver)
        )
    }

    @Test
    fun `parse() with safe mode as boolean`() {
        val json = JSONObject()
            .put("lottie_url", "https://example.com/animation.json")
            .put("safe_mode", true)

        assertEquals(
            LottieExtensionParams(
                data = LottieData.Url("https://example.com/animation.json"),
                isPlaying = constant(true),
                repeatCount = 1,
                repeatMode = LottieRepeatMode.RESTART,
                repeats = emptyList(),
                safeMode = true,
            ),
            parser.parse(json, expressionResolver)
        )
    }

    @Test
    fun `parse() with safe mode as bool int`() {
        val json = JSONObject()
            .put("lottie_url", "https://example.com/animation.json")
            .put("safe_mode", 1)

        assertEquals(
            LottieExtensionParams(
                data = LottieData.Url("https://example.com/animation.json"),
                isPlaying = constant(true),
                repeatCount = 1,
                repeatMode = LottieRepeatMode.RESTART,
                repeats = emptyList(),
                safeMode = true,
            ),
            parser.parse(json, expressionResolver)
        )
    }

    @Test
    fun `parseUrl() returns parsed uri`() {
        val json = JSONObject().put("lottie_url", "https://example.com/animation.json")

        assertEquals(
            Uri.parse("https://example.com/animation.json"),
            parser.parseUrl(json, expressionResolver)
        )
    }

    @Test
    fun `parseUrl() returns null when key missing`() {
        assertNull(parser.parseUrl(JSONObject(), expressionResolver))
    }
}
