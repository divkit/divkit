package com.yandex.div.runtime.introspection

import com.yandex.div.core.introspection.ValueType
import com.yandex.div.core.json.JsonObject
import com.yandex.div.runtime.expression.ExpressionResolverImpl
import com.yandex.div.runtime.expression.ExpressionScope
import com.yandex.div.runtime.variable.DivVariableController
import com.yandex.div.runtime.variable.Variable
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertSame

@OptIn(ExperimentalCoroutinesApi::class)
class JsonValueProviderLazyVariableTest {
    private val controller = DivVariableController()
    private val title = Variable.StringVariable("title", "A")
    private val resolver = ExpressionResolverImpl(ExpressionScope(controller.variableSource))
    private val provider = JsonValueProvider(JsonObject("""{"text":"@{title}"}"""), resolver)

    @BeforeTest
    fun setUp() {
        Dispatchers.setMain(UnconfinedTestDispatcher())
        controller.addVariableRequestObserver { name ->
            if (name == title.name && !controller.isDeclared(name)) controller.declare(title)
        }
    }

    @AfterTest
    fun tearDown() {
        resolver.close()
        Dispatchers.resetMain()
    }

    @Test
    fun `observe delivers a lazily declared value once`() {
        val values = mutableListOf<String?>()

        provider.observe(ValueType.String, "text") { values.add(it.getOrThrow()) }.close()

        assertEquals(listOf<String?>("A"), values)
    }

    @Test
    fun `observe delivers an update from the initial callback once`() {
        val values = mutableListOf<String?>()

        provider.observe(ValueType.String, "text") {
            val value = it.getOrThrow()
            values.add(value)
            if (value == "A") title.set("B")
        }.close()

        assertEquals(listOf<String?>("A", "B"), values)
    }

    @Test
    fun `observe propagates the initial callback exception without wrapping it as a read error`() {
        val failure = IllegalArgumentException("Callback failed")

        val thrown = assertFailsWith<IllegalArgumentException> {
            provider.observe(ValueType.String, "text") {
                it.getOrThrow()
                throw failure
            }.close()
        }

        assertSame(failure, thrown)
    }
}
