package com.yandex.div.serialization

import com.yandex.div.json.ParsingException
import com.yandex.div2.DivCustom
import org.json.JSONObject
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.test.assertSame
import kotlin.test.assertTrue

class DivKitJsonParserTest {

    private val matcher = ExternalObjectMatcher<Int> { _, parent, key, _ ->
        parent is DivCustom && parent.customType == "ad" && key == "custom_props"
    }
    private val deserializer = object : Deserializer<JSONObject, Int> {
        override fun deserialize(context: ParsingContext, data: JSONObject) = data.getInt("value")
    }
    private val custom = """{"type":"custom","custom_type":"ad","custom_props":{"value":42}}"""

    @Test
    fun `new builders inherit registered handlers`() {
        val original = DivKitJsonParser.Builder().externalObjectParser(matcher, deserializer).build()
        val first = original.newBuilder().build()
        val second = original.newBuilder().build()

        assertEquals(42, parseCustom(first, custom).externalCustomProps?.getParsedOrThrow(Int::class.java))
        assertEquals(42, parseCustom(second, custom).externalCustomProps?.getParsedOrThrow(Int::class.java))
    }

    @Test
    fun `new builders start with independent empty template contexts`() {
        val original = DivKitJsonParser.Builder().logger { }.build()
        original.retainTemplates(JSONObject("""{"original":{"type":"custom","custom_type":"original"}}"""))
        val first = original.newBuilder().build()
        val second = original.newBuilder().build()
        first.retainTemplates(JSONObject("""{"shared":{"type":"custom","custom_type":"first"}}"""))
        second.retainTemplates(JSONObject("""{"shared":{"type":"custom","custom_type":"second"}}"""))

        assertEquals("first", parseCustom(first, """{"type":"shared"}""").customType)
        assertEquals("second", parseCustom(second, """{"type":"shared"}""").customType)
        assertEquals("original", parseCustom(original, """{"type":"original"}""").customType)
        assertFailsWith<ParsingException> { parseCustom(first, """{"type":"original"}""") }
    }

    @Test
    fun `withLogger shares templates and handlers but reports card errors separately`() {
        val errors = mutableListOf<Exception>()
        val templates = DivKitJsonParser.Builder()
            .logger { throw it }
            .externalObjectParser(matcher, deserializer)
            .build()
        val cards = templates.withLogger { errors += it }
        templates.retainTemplates(JSONObject("""{"banner":{"type":"custom","custom_type":"ad"}}"""))

        val model = parseCustom(cards, """{"type":"banner","custom_props":{}}""")
        val props = requireNotNull(model.externalCustomProps)
        assertSame(errors.single(), props.getParsedSafely<Int>().exceptionOrNull())
    }

    @Test
    fun `shared handlers report errors to independent loggers`() {
        val failure = IllegalArgumentException("bad props")
        val originalErrors = mutableListOf<Exception>()
        val otherErrors = mutableListOf<Exception>()
        val original = DivKitJsonParser.Builder()
            .logger { originalErrors += it }
            .externalObjectParser(matcher, object : Deserializer<JSONObject, Int> {
                override fun deserialize(context: ParsingContext, data: JSONObject): Int = throw failure
            })
            .build()
        val first = original.newBuilder().build()
        val second = original.newBuilder().logger { otherErrors += it }.build()

        parseCustom(first, custom)
        assertSame(failure, originalErrors.single())
        assertTrue(otherErrors.isEmpty())
        parseCustom(second, custom)
        assertSame(failure, originalErrors.single())
        assertSame(failure, otherErrors.single())
    }

    @Test
    fun `a fallback handler only applies to unmatched types in the new parser`() {
        val original = DivKitJsonParser.Builder().externalObjectParser(matcher, deserializer).build()
        val fallback = ExternalObjectMatcher<String> { _, _, _, _ -> true }
        val extended = original.newBuilder()
            .externalObjectParser(fallback, object : Deserializer<JSONObject, String> {
                override fun deserialize(context: ParsingContext, data: JSONObject) = "fallback"
            })
            .build()
        val other = """{"type":"custom","custom_type":"other","custom_props":{}}"""

        val adProps = parseCustom(extended, custom).externalCustomProps
        val otherProps = parseCustom(extended, other).externalCustomProps

        assertEquals(42, adProps?.getParsedOrThrow(Int::class.java))
        assertEquals("fallback", otherProps?.getParsedOrThrow(String::class.java))
        assertNull(parseCustom(original, other).externalCustomProps)
    }

    @Test
    fun `duplicate registration reports an error and keeps the original handler`() {
        val errors = mutableListOf<Exception>()
        val original = DivKitJsonParser.Builder().externalObjectParser(matcher, deserializer).build()
        val parser = original.newBuilder()
            .logger { errors += it }
            .externalObjectParser(matcher, object : Deserializer<JSONObject, Int> {
                override fun deserialize(context: ParsingContext, data: JSONObject) = 24
            })
            .build()

        assertIs<IllegalStateException>(errors.single())
        assertEquals(42, parseCustom(parser, custom).externalCustomProps?.getParsedOrThrow(Int::class.java))
    }

    private fun parseCustom(parser: DivKitJsonParser, root: String): DivCustom =
        parser.deserializeData(JSONObject("""{"log_id":"test","states":[{"state_id":0,"div":$root}]}"""))
            .states.single().div.value() as DivCustom
}
