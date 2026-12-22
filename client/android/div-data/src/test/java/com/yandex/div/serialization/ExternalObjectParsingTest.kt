package com.yandex.div.serialization

import com.yandex.div.json.expressions.ExpressionResolver
import com.yandex.div2.Div
import com.yandex.div2.DivCustom
import com.yandex.div2.DivData
import com.yandex.div2.DivExtension
import org.json.JSONObject
import java.util.concurrent.CancellationException
import java.util.concurrent.CyclicBarrier
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertSame
import kotlin.test.assertTrue

class ExternalObjectParsingTest {

    private val type = "ad"
    private val errors = mutableListOf<Exception>()
    private val resolver = ExpressionResolver.EMPTY
    private var calls = 0
    private val builder = DivKitJsonParser.Builder().logger { errors += it }
    private val propsMatcher = ExternalObjectMatcher<Model> { _, parent, key, _ ->
        parent is DivCustom && parent.customType == type && key == "custom_props"
    }
    private val paramsMatcher = ExternalObjectMatcher<Model> { _, parent, key, _ ->
        parent is DivExtension && parent.id == type && key == "params"
    }

    @Test
    fun `direct parsing prepares once on caller thread and retains raw JSON`() {
        val thread = Thread.currentThread()
        var received: JSONObject? = null
        lateinit var created: Model
        registerProps { props ->
            assertSame(thread, Thread.currentThread())
            received = props
            calls++
            Model(props.getString("name")).also { created = it }
        }
        val model = builder.build().deserializeData(card(custom())).customModel()

        assertSame(received, model.customProps)
        assertSame(created, model.parsedProps())
        assertSame(created, model.parsedProps())
        assertEquals("one", created.name)
        assertEquals(1, calls)
    }

    @Test
    fun `template definitions do not prepare and aliases resolve for each instance`() {
        registerProps()
        val parser = builder.build()
        parser.retainTemplates(JSONObject("""{
            "base":{"type":"custom","custom_type":"$type"},
            "ad_template":{"type":"base","${'$'}custom_props":"ad_data"}
        }"""))
        assertEquals(0, calls)
        val first = parser.deserializeData(card("""{"type":"ad_template","ad_data":{"name":"first"}}"""))
        val second = parser.deserializeData(card("""{"type":"ad_template","ad_data":{"name":"second"}}"""))

        assertEquals("first", first.customModel().parsedProps().name)
        assertEquals("second", second.customModel().parsedProps().name)
        assertEquals(2, calls)
    }

    @Test
    fun `failed and successful parses of the same template props compare differently`() {
        val results = listOf<Result<Model>>(
            Result.failure(IllegalStateException("first attempt failed")),
            Result.success(Model("one")),
        )
        registerProps { results[calls++].getOrThrow() }
        val parser = builder.build()
        parser.retainTemplates(JSONObject("""{"ad_template":${custom()}}"""))
        val json = card("""{"type":"ad_template"}""")
        val failed = parser.deserializeData(json).customModel()
        val recovered = parser.deserializeData(json).customModel()

        assertSame(failed.customProps, recovered.customProps)
        assertTrue(requireNotNull(failed.externalCustomProps?.getParsedSafely<Model>()).isFailure)
        assertEquals("one", recovered.parsedProps().name)
        assertFalse(failed.equals(recovered, resolver, resolver))
        assertEquals(2, calls)
        assertEquals(1, errors.size)
    }

    @Test
    fun `failure preserves root and sibling models and is not retried or logged on read`() {
        val cause = IllegalArgumentException("bad document")
        registerProps {
            calls++
            throw cause
        }
        val parser = builder.build()
        val data = parser.deserializeData(card("""
            {
                "type": "container",
                "items": [${custom()}, {"type": "text", "text": "sibling"}]
            }
        """.trimIndent()))
        val items = assertNotNull((data.states.single().div as Div.Container).value.items)
        assertEquals(2, items.size)
        val model = items.first().value() as DivCustom
        val failure = requireNotNull(model.externalCustomProps?.getParsedSafely<Model>())
            .exceptionOrNull()
        assertSame(cause, failure)
        assertSame(failure, model.externalCustomProps?.getParsedSafely<Model>()?.exceptionOrNull())
        assertEquals(listOf(failure), errors)
        assertEquals(errors, data.parsingErrors)
        assertEquals(1, calls)
    }

    @Test
    fun `throwing logger retains its existing failure policy`() {
        registerProps { error("bad document") }
        val loggerError = IllegalStateException("logger failed")
        val parser = builder.logger { throw loggerError }.build()

        val thrown = assertFailsWith<IllegalStateException> { parser.deserializeData(card(custom())) }

        assertSame(loggerError, thrown)
    }

    @Test
    fun `cancellation escapes required optional and list deserializers without logging`() {
        val cancellation = CancellationException("cancel parse")
        registerProps { throw cancellation }
        registerParams { throw cancellation }
        val parser = builder.build()
        val roots = listOf(
            custom(),
            """{"type": "container", "items": [${custom()}]}""",
            """{"type": "state", "states": [{"state_id": "one", "div": ${custom()}}]}""",
            """{"type": "text", "text": "ok", "extensions": [{"id": "$type", "params": {}}]}""",
        )

        roots.forEach { root ->
            val thrown = assertFailsWith<CancellationException> { parser.deserializeData(card(root)) }
            assertSame(cancellation, thrown)
        }
        assertTrue(errors.isEmpty())
    }

    @Test
    fun `cancellation escapes template values references and overrides`() {
        val cancellation = CancellationException("cancel resolve")
        registerProps { throw cancellation }
        val parser = builder.build()
        parser.retainTemplates(JSONObject("""{
            "ad_template":${custom()},
            "list_template":{"type":"container","${'$'}items":"children"},
            "constant_template":{"type":"container","items":[${custom()}]}
        }"""))
        val instances = listOf(
            """{"type": "ad_template"}""",
            """{"type": "list_template", "children": [${custom()}]}""",
            """{"type": "constant_template"}""",
            """{"type": "constant_template", "items": [${custom()}]}""",
        )

        instances.forEach { instance ->
            val thrown = assertFailsWith<CancellationException> { parser.deserializeData(card(instance)) }
            assertSame(cancellation, thrown)
        }
        assertTrue(errors.isEmpty())
    }

    @Test
    fun `fatal errors escape preparation`() {
        val fatal = AssertionError("fatal")
        registerProps { throw fatal }
        assertSame(fatal, assertFailsWith<AssertionError> { builder.build().deserializeData(card(custom())) })
        assertTrue(errors.isEmpty())
    }

    @Test
    fun `extension preparation is independent from custom props`() {
        registerProps { Model("custom") }
        registerParams { params ->
            calls++
            Model(params.getString("name"))
        }
        val model = builder.build().deserializeData(card("""
            {
                "type": "custom",
                "custom_type": "$type",
                "custom_props": {},
                "extensions": [{
                    "id": "$type",
                    "is_enabled": false,
                    "params": {"name": "extension"}
                }]
            }
        """.trimIndent())).customModel()
        val extension = assertNotNull(model.extensions).single()

        assertEquals("custom", model.parsedProps().name)
        val result = extension.externalParams?.getParsedSafely<Model>()
        assertEquals("extension", requireNotNull(result).getOrThrow().name)
        assertEquals(1, calls)
    }

    @Test
    fun `extension callback errors stay on extension`() {
        registerParams { error("bad params") }
        val root = """{"type":"text","text":"ok","extensions":[{"id":"$type","params":{}}]}"""
        val data = builder.build().deserializeData(card(root))
        val extension = assertNotNull(data.states.single().div.value().extensions).single()
        assertTrue(requireNotNull(extension.externalParams?.getParsedSafely<Model>()).isFailure)
        assertEquals(1, errors.size)
    }

    @Test
    fun `new registrations do not affect a previously built parser`() {
        val firstParser = builder.build()
        registerProps()
        val configured = builder.build()

        val before = firstParser.deserializeData(card(custom())).customModel()
        val prepared = configured.deserializeData(card(custom())).customModel()

        assertEquals("one", before.customProps?.getString("name"))
        assertNull(before.externalCustomProps)
        assertEquals("one", prepared.parsedProps().name)
        assertNull(firstParser.deserializeData(card(custom())).customModel().externalCustomProps)
        assertEquals(1, calls)
    }

    @Test
    fun `missing custom props skip preparation`() {
        registerProps()
        val json = card("""{"type":"custom","custom_type":"$type"}""")

        val model = builder.build().deserializeData(json).customModel()

        assertNull(model.customProps)
        assertNull(model.externalCustomProps)
        assertEquals(0, calls)
    }

    @Test
    fun `unmatched custom types skip preparation`() {
        registerProps()
        val json = card("""{"type":"custom","custom_type":"other","custom_props":{}}""")

        val model = builder.build().deserializeData(json).customModel()

        assertNull(model.externalCustomProps)
        assertEquals(0, calls)
    }

    @Test
    fun `patches use registered deserializers`() {
        registerProps()
        val json = JSONObject("""{"changes":[{"id":"target","items":[${custom()}]}]}""")
        val patch = builder.build().deserializePatch(json)
        val items = assertNotNull(patch.changes.single().items)
        val model = items.single().value() as DivCustom
        assertEquals("one", model.parsedProps().name)
        assertEquals(1, calls)
    }

    @Test
    fun `serialization preserves raw custom props and reparsing prepares them again`() {
        registerProps()
        val parser = builder.build()
        val data = parser.deserializeData(card(custom()))
        val serialized = parser.serializeData(data)
        val props = serialized.getJSONArray("states").getJSONObject(0)
            .getJSONObject("div").getJSONObject("custom_props")
        assertEquals("""{"name":"one"}""", props.toString())
        assertEquals("one", parser.deserializeData(serialized).customModel().parsedProps().name)
        assertEquals(2, calls)
    }

    @Test
    fun `a shared parser keeps results separate across concurrent requests`() {
        val names = listOf("first", "second")
        val barrier = CyclicBarrier(names.size)
        val count = AtomicInteger()
        registerProps { props ->
            count.incrementAndGet()
            barrier.await()
            Model(props.getString("name"))
        }
        val parser = builder.build()
        val executor = Executors.newFixedThreadPool(names.size)
        try {
            val jobs = names.map { name ->
                executor.submit<DivCustom> {
                    parser.deserializeData(card(custom(name))).customModel()
                }
            }

            val results = jobs.map { it.get(10, TimeUnit.SECONDS).parsedProps().name }
            assertEquals(names, results)
            assertEquals(names.size, count.get())
        } finally {
            executor.shutdownNow()
        }
    }

    private fun registerProps(block: (JSONObject) -> Model = { props ->
        calls++
        Model(props.getString("name"))
    }) {
        builder.externalObjectParser(propsMatcher, deserializer(block))
    }

    private fun registerParams(block: (JSONObject) -> Model) {
        builder.externalObjectParser(paramsMatcher, deserializer(block))
    }

    private fun deserializer(block: (JSONObject) -> Model) = object : Deserializer<JSONObject, Model> {
        override fun deserialize(context: ParsingContext, data: JSONObject) = block(data)
    }

    private fun DivCustom.parsedProps() =
        requireNotNull(externalCustomProps).getParsedSafely<Model>().getOrThrow()

    private fun DivData.customModel() = states.single().div.value() as DivCustom

    private fun card(root: String) = JSONObject("""
        {
            "log_id": "test",
            "states": [{"state_id": 0, "div": $root}]
        }
    """.trimIndent())

    private fun custom(name: String = "one") = """
        {
            "type": "custom",
            "custom_type": "$type",
            "custom_props": {"name": "$name"}
        }
    """.trimIndent()

    private data class Model(val name: String)
}
