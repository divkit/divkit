package com.yandex.div.serialization

import com.yandex.div.data.EntityTemplate
import com.yandex.div.json.ParsingErrorLogger
import com.yandex.div.json.expressions.Expression
import com.yandex.div.json.expressions.ExpressionResolver
import com.yandex.div.json.templates.TemplateProvider
import com.yandex.div2.DivCustom
import com.yandex.div2.DivExtension
import org.json.JSONObject
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNotEquals
import kotlin.test.assertNull
import kotlin.test.assertSame
import kotlin.test.assertTrue

class ExternalObjectTest {

    private val source = JSONObject("""{"value":42}""")
    private val matcher = ExternalObjectMatcher<Int> { _, _, _, _ -> true }
    private val deserializer = parser(42)
    private val context = object : ParsingContext {
        override val templates = TemplateProvider.empty<EntityTemplate<*>>()
        override val logger = ParsingErrorLogger { throw it }
    }

    @Test
    fun `getParsedSafely accepts primitive and boxed types and reports type mismatch`() {
        val data = prepare()
        val value: Int = data.getParsedSafely(Int::class.java).getOrThrow()
        assertEquals(42, value)
        assertEquals(42, data.getParsedSafely(Int::class.javaObjectType).getOrThrow())
        assertEquals(42, data.getParsedSafely<Int>().getOrThrow())
        assertIs<ClassCastException>(data.getParsedSafely<String>().exceptionOrNull())
        assertSame(source, data.source)
    }

    @Test
    fun `equivalent results preserve model equality and hashes`() {
        val first = prepare()
        val second = prepare()
        val model = DivCustom(customType = "ad", customProps = source, externalCustomProps = first)
        val other = DivCustom(customType = "ad", customProps = source, externalCustomProps = second)
        val extension = DivExtension(id = "x", params = source, externalParams = first)
        val otherExtension = DivExtension(id = "x", params = source, externalParams = second)
        val resolver = ExpressionResolver.EMPTY

        assertTrue(model.equals(other, resolver, resolver))
        assertEquals(model.hash(), other.hash())
        assertEquals(model.propertiesHash(), other.propertiesHash())
        assertTrue(extension.equals(otherExtension, resolver, resolver))
        assertEquals(extension.hash(), otherExtension.hash())
    }

    @Test
    fun `models distinguish successful and failed preparation from no preparation`() {
        val unprepared = DivCustom(customType = "ad", customProps = source)
        val failure = ExternalObject(source, Result.failure(IllegalArgumentException()))
        val prepared = unprepared.copy(externalCustomProps = prepare())
        val failed = unprepared.copy(externalCustomProps = failure)
        val resolver = ExpressionResolver.EMPTY

        assertFalse(prepared.equals(unprepared, resolver, resolver))
        assertFalse(failed.equals(unprepared, resolver, resolver))
    }

    @Test
    fun `failures with the same source are equal regardless of the exception`() {
        val failure = ExternalObject(source, Result.failure(IllegalArgumentException()))
        val anotherFailure = ExternalObject(source, Result.failure(IllegalStateException()))

        assertEquals(failure, anotherFailure)
        assertEquals(failure.hashCode(), anotherFailure.hashCode())
    }

    @Test
    fun `a successful JSON null differs from a failure in both directions`() {
        val success = ExternalObject(source, Result.success(JSONObject.NULL))
        val failure = ExternalObject(source, Result.failure(IllegalArgumentException()))

        assertNotEquals(success, failure)
        assertNotEquals(failure, success)
    }

    @Test
    fun `a failed result differs from a successful zero value`() {
        val failure = ExternalObject(source, Result.failure(IllegalArgumentException()))
        val success = ExternalObject(source, Result.success(0))

        assertNotEquals(failure, success)
        assertNotEquals(failure.hashCode(), success.hashCode())
    }

    @Test
    fun `copy checks custom type when reusing prepared props`() {
        val prepared = prepare()
        val model = DivCustom(customType = "ad", customProps = source, externalCustomProps = prepared)

        assertSame(prepared, model.copy().externalCustomProps)
        assertNull(model.copy(customType = "video").externalCustomProps)
        assertSame(prepared, model.copy(id = "banner").externalCustomProps)
    }

    @Test
    fun `copy checks extension id when reusing prepared params`() {
        val prepared = prepare()
        val extension = DivExtension(id = "x", params = source, externalParams = prepared)

        assertSame(prepared, extension.copy().externalParams)
        assertNull(extension.copy(id = "y").externalParams)
        assertSame(prepared, extension.copy(isEnabled = Expression.constant(false)).externalParams)
    }

    @Test
    fun `prepared fields only retain the result for their source JSON`() {
        val prepared = prepare()
        val model = DivCustom(
            customType = "ad",
            customProps = source,
            externalCustomProps = prepared,
        )
        val extension = DivExtension(id = "x", params = source, externalParams = prepared)
        val replacement = JSONObject(source.toString())

        assertNull(model.copy(externalCustomProps = null).externalCustomProps)
        assertNull(extension.copy(externalParams = null).externalParams)
        assertNull(model.copy(customProps = replacement).externalCustomProps)
        assertNull(extension.copy(params = replacement).externalParams)
        assertNull(model.copy(customProps = null).externalCustomProps)
        assertNull(extension.copy(params = null).externalParams)
        assertNull(DivCustom(customType = "ad", customProps = replacement, externalCustomProps = prepared)
            .externalCustomProps)
        assertNull(DivExtension(id = "x", params = replacement, externalParams = prepared).externalParams)
    }

    @Test
    fun `equal results from different JSON objects are distinct`() {
        val otherSource = JSONObject(source.toString())

        assertNotEquals(prepare(), prepare(otherSource))
    }

    @Test
    fun `equality compares successful values`() {
        data class Model(val value: Int)
        val first = ExternalObject(source, Result.success(Model(42)))
        val equivalent = ExternalObject(source, Result.success(Model(42)))
        val changed = ExternalObject(source, Result.success(Model(24)))

        assertEquals(first, equivalent)
        assertEquals(first.hashCode(), equivalent.hashCode())
        assertNotEquals(first, changed)
        assertNotEquals(first.hashCode(), changed.hashCode())
    }

    @Test
    fun `matcher failure is local to the external object`() {
        val failure = IllegalArgumentException("bad matcher")
        val failingMatcher = ExternalObjectMatcher<Int> { _, _, _, _ -> throw failure }
        val errors = mutableListOf<Exception>()
        val loggingContext = object : ParsingContext by context {
            override val logger = ParsingErrorLogger { errors += it }
        }
        val data = ExternalObjectParsers().withParser(failingMatcher, parser(1), loggingContext.logger)
            .parse(loggingContext, Any(), "payload", source)
        assertSame(failure, data?.getParsedSafely<Int>()?.exceptionOrNull())
        assertEquals(listOf<Exception>(failure), errors)
    }

    private fun prepare(source: JSONObject = this.source) = requireNotNull(
        ExternalObjectParsers().withParser(matcher, deserializer, context.logger)
            .parse(context, Any(), "payload", source)
    )

    private fun <T : Any> parser(value: T) = object : Deserializer<JSONObject, T> {
        override fun deserialize(context: ParsingContext, data: JSONObject) = value
    }
}
