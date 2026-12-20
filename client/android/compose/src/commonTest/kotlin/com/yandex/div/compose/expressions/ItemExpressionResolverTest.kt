package com.yandex.div.compose.expressions

import com.yandex.div.compose.collection.ItemVariableProvider
import com.yandex.div.compose.createExpressionResolver
import com.yandex.div.compose.rootVariableProvider
import com.yandex.div.runtime.expression.observeWithInitialValue
import com.yandex.div.runtime.variable.DivVariableController
import com.yandex.div.runtime.variable.Variable
import com.yandex.div.test.model.expression
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals

@OptIn(ExperimentalCoroutinesApi::class)
class ItemExpressionResolverTest {
    private val controller = DivVariableController()
    private val provider = ItemVariableProvider(
        rootVariableProvider(controller),
        mapOf("index" to 0L),
    )
    private val resolver = createExpressionResolver(variableProvider = provider)

    @BeforeTest
    fun setMain() = Dispatchers.setMain(UnconfinedTestDispatcher())

    @AfterTest
    fun resetMain() = Dispatchers.resetMain()

    // `other` makes the resolver observe the controller, so only the constant check in
    // onVariableChanged keeps the shadowed `index` from notifying.
    @Test
    fun `update of a shadowed controller variable is ignored`() {
        val index = Variable.IntegerVariable("index", 10)
        val other = Variable.StringVariable("other", "a")
        controller.declare(index, other)
        val values = mutableListOf<String>()
        expression("@{index}:@{other}").observeWithInitialValue(resolver, values::add)

        index.set(20)
        other.set("b")

        assertEquals(listOf("0:a", "0:b"), values)
    }

    @Test
    fun `declaration of a shadowed controller variable is ignored`() {
        val other = Variable.StringVariable("other", "a")
        controller.declare(other)
        val values = mutableListOf<String>()
        expression("@{index}:@{other}").observeWithInitialValue(resolver, values::add)

        controller.declare(Variable.IntegerVariable("index", 10))
        other.set("b")

        assertEquals(listOf("0:a", "0:b"), values)
    }

    @Test
    fun `item provider updates notify item expression`() {
        val values = mutableListOf<String>()
        expression("@{index}").observeWithInitialValue(resolver, values::add)

        provider.update(mapOf("index" to 1L))
        provider.notifyChanges()

        assertEquals(listOf("0", "1"), values)
    }

    @Test
    fun `close closes item provider subscription`() {
        val values = mutableListOf<String>()
        expression("@{index}").observeWithInitialValue(resolver, values::add)
        resolver.close()

        provider.update(mapOf("index" to 1L))
        provider.notifyChanges()

        assertEquals(listOf("0"), values)
    }
}
