package com.yandex.div.parser.json

import com.yandex.div.core.annotations.ExperimentalApi
import com.yandex.div.core.json.JsonArray
import com.yandex.div.core.json.JsonObject
import com.yandex.div.parser.json.logger.ParsingErrorLogger
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertIs
import kotlin.test.assertTrue

internal expect fun loadParsingTestData(): Map<String, String>
internal expect fun loadTestDataFile(path: String): String

@OptIn(ExperimentalApi::class)
class ParsingCorpusTest {
    @Test
    fun parsesSharedCards() {
        val failures = mutableListOf<String>()
        var executed = 0
        for ((path, contents) in loadParsingTestData().entries.sortedBy { it.key }) {
            val fixture = JsonObject(contents)
            val platforms = fixture.optArray("platforms")
            if (platforms != null && ("android" !in platforms || "ios" !in platforms)) continue
            executed++
            runCatching { checkFixture(fixture) }.onFailure { error ->
                failures.add("$path: ${error.message}")
            }
        }
        assertTrue(executed > 0, "No shared parsing cases executed")
        println("Parsing corpus: $executed shared cases")
        assertTrue(failures.isEmpty(), failures.joinToString("\n"))
    }

    @Test
    fun corpusComparisonDistinguishesAdjacentLargeIntegers() {
        val expected = JsonObject("""{"state_id":9007199254740993}""")
        compare(expected, JsonObject(expected.toString()), "card")

        assertFailsWith<AssertionError> {
            compare(expected, JsonObject("""{"state_id":9007199254740992}"""), "card")
        }
        assertFailsWith<AssertionError> {
            compare(expected, JsonObject("""{"state_id":9007199254740992.0}"""), "card")
        }
    }

    @Test
    fun corpusComparisonAcceptsEquivalentNumericRepresentations() {
        compare(JsonArray("[1, 2.0, 2.5]"), JsonArray("[1.0, 2, 2.5]"), "numbers")
        compare(Long.MIN_VALUE, Long.MIN_VALUE.toDouble(), "number")
        assertFailsWith<AssertionError> {
            compare(Long.MAX_VALUE, Long.MAX_VALUE.toDouble(), "number")
        }
    }

    @Test
    fun preservesInlineSvgInRegressionCard() {
        val fixture = JsonObject(loadTestDataFile("regression_test_data/animated_text_gradient.json"))
        val errors = mutableListOf<Exception>()
        val parser = DivKitJsonParser.Builder().logger(ParsingErrorLogger { errors.add(it) }).build()
        parser.retainTemplates(fixture.getObject("templates"))
        val card = fixture.getObject("card")

        val serialized = parser.serializeData(parser.deserializeData(card))
        val images = inlineImages(serialized)

        assertEquals(1, images.length(), errors.joinToString { it.message.orEmpty() })
        assertEquals(inlineImages(card).getObject(0).getString("url"), images.getObject(0).getString("url"))
        assertTrue(errors.isEmpty(), errors.joinToString { it.message.orEmpty() })
    }

    private fun inlineImages(card: JsonObject): JsonArray = card.getArray("states").getObject(0)
        .getObject("div").getArray("items").filterIsInstance<JsonObject>()
        .single { it.optString("id") == "animated-image" }.getArray("images")

    private fun checkFixture(fixture: JsonObject) {
        val errors = mutableListOf<Exception>()
        val parser = DivKitJsonParser.Builder().logger(ParsingErrorLogger { errors.add(it) }).build()
        fixture.optObject("templates")?.let(parser::retainTemplates)
        val expected = fixture.getObject("expected")
        val card = fixture.getObject("card")
        val actual = try {
            parser.serializeData(parser.deserializeData(card))
        } catch (error: ParsingException) {
            errors.add(error)
            null
        }
        compare(expected.optObject("card"), actual, "card")
        assertEquals(expected.optInt("error_count", 0), errors.size, errors.joinToString { it.message.orEmpty() })
    }

    private fun compare(expected: Any?, actual: Any?, path: String) {
        when (expected) {
            is JsonObject -> {
                val obj = assertIs<JsonObject>(actual, path)
                expected.forEach { (key, value) -> compare(value, obj.opt(key), "$path/$key") }
            }
            is JsonArray -> {
                val array = assertIs<JsonArray>(actual, path)
                assertEquals(expected.length(), array.length(), path)
                repeat(expected.length()) { index -> compare(expected.opt(index), array.opt(index), "$path/$index") }
            }
            is Number -> {
                val number = assertIs<Number>(actual, path)
                assertEquals(expected.comparableNumber(), number.comparableNumber(), path)
            }
            else -> assertEquals(expected, actual, path)
        }
    }

    private fun Number.comparableNumber(): Number {
        if (this is Byte || this is Short || this is Int || this is Long) return toLong()

        val decimal = toDouble()
        // Long.MAX_VALUE rounds up to 2^63 as a Double, which is outside the Long range.
        if (decimal >= Long.MIN_VALUE.toDouble() && decimal < Long.MAX_VALUE.toDouble()) {
            val integer = decimal.toLong()
            if (integer.toDouble().equals(decimal)) return integer
        }
        return decimal
    }
}
