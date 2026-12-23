package com.yandex.div.runtime.variable

import com.yandex.div.core.json.JsonArray
import com.yandex.div.core.json.JsonObject
import com.yandex.div.core.type.Color
import com.yandex.div.core.type.Url
import com.yandex.div.model.DivAction
import com.yandex.div.model.DivEvaluableType
import com.yandex.div.model.expression.Expression
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertSame
import kotlin.test.assertTrue
import kotlin.test.fail

private const val VARIABLE_NAME_1 = "variable#1"

class VariableTest {

    @Test
    fun `variables of same type can change their values`() {
        val v1 = generateAllTypesOfRandomVariables()
        val v2 = generateAllTypesOfRandomVariables()
        v1.forEachIndexed { index, oldVariable ->
            val newVariable = v2[index]
            oldVariable.setValue(from = newVariable)
            assertEquals(newVariable.getValue(), oldVariable.getValue())
        }
    }

    @Test
    fun `variable sending change callbacks without actual change`() {
        generateAllTypesOfRandomVariables().forEach { variable ->
            variable.addObserver {
                fail("Got variable callback from $it despite no actual change happened")
            }
            variable.setValue(variable)
        }
    }

    @Test
    fun `array variable ignores structurally equal value from another json instance`() {
        val initialValue = JsonArray("""[1,{"nested":[true,null,"value"]}]""")
        val variable = Variable.ArrayVariable(VARIABLE_NAME_1, initialValue)
        var callbackCount = 0
        variable.addObserver { callbackCount++ }

        variable.setValue(
            Variable.ArrayVariable(
                VARIABLE_NAME_1,
                JsonArray("""[1,{"nested":[true,null,"value"]}]""")
            ),
        )

        assertEquals(0, callbackCount)
        assertSame(initialValue, variable.getValue())
    }

    @Test
    fun `dict variable ignores structurally equal value with different key order`() {
        val initialValue = JsonObject("""{"first":1,"second":{"nested":[true,null,"value"]}}""")
        val variable = Variable.DictVariable(VARIABLE_NAME_1, initialValue)
        var callbackCount = 0
        variable.addObserver { callbackCount++ }

        variable.setValue(
            Variable.DictVariable(
                VARIABLE_NAME_1,
                JsonObject("""{"second":{"nested":[true,null,"value"]},"first":1}""")
            ),
        )

        assertEquals(0, callbackCount)
        assertSame(initialValue, variable.getValue())
    }

    @Test
    fun `array variable notifies once when nested value changes`() {
        val variable =
            Variable.ArrayVariable(
                VARIABLE_NAME_1,
                JsonArray("""[1,{"nested":[true,null,"value"]}]""")
            )
        val newValue = JsonArray("""[1,{"nested":[false,null,"value"]}]""")
        var callbackCount = 0
        variable.addObserver { callbackCount++ }

        variable.set(newValue)

        assertEquals(1, callbackCount)
        assertSame(newValue, variable.getValue())
    }

    @Test
    fun `dict variable notifies once when nested value changes`() {
        val variable = Variable.DictVariable(
            VARIABLE_NAME_1,
            JsonObject("""{"first":1,"second":{"nested":[true,null,"value"]}}"""),
        )
        val newValue = JsonObject("""{"first":1,"second":{"nested":[true,null,"new value"]}}""")
        var callbackCount = 0
        variable.addObserver { callbackCount++ }

        variable.set(newValue)

        assertEquals(1, callbackCount)
        assertSame(newValue, variable.getValue())
    }

    @Test
    fun `array variable notifies when item order changes`() {
        val variable = Variable.ArrayVariable(VARIABLE_NAME_1, JsonArray("""[1,2]"""))
        var callbackCount = 0
        variable.addObserver { callbackCount++ }

        variable.set(JsonArray("""[2,1]"""))

        assertEquals(1, callbackCount)
    }

    @Test
    fun `array variable notifies when json value type changes`() {
        val variable = Variable.ArrayVariable(VARIABLE_NAME_1, JsonArray("""[1]"""))
        var callbackCount = 0
        variable.addObserver { callbackCount++ }

        variable.set(JsonArray("""[1.0]"""))

        assertEquals(1, callbackCount)
    }

    @Test
    fun `remove observer during set value iteration does not cause error`() {
        val v = Variable.BooleanVariable(VARIABLE_NAME_1, true)
        val observers = ArrayList<(Variable) -> Unit>().apply {
            add { }
            add { v.removeObserver(get(0)) }
            add { }
        }
        observers.forEach { v.addObserver(it) }

        v.setValue(Variable.BooleanVariable(VARIABLE_NAME_1, false))
    }

    @Test
    fun `add observer during set value iteration does not cause error`() {
        val v = Variable.BooleanVariable(VARIABLE_NAME_1, true)
        val observers = ArrayList<(Variable) -> Unit>().apply {
            add { }
            add { v.addObserver { } }
            add { }
        }
        observers.forEach { v.addObserver(it) }

        v.setValue(Variable.BooleanVariable(VARIABLE_NAME_1, false))
    }

    @Test
    fun `string value is parsed according to variable type`() {
        val color = Variable.ColorVariable("color", Color.create(0))
        val url = Variable.UrlVariable("url", Url.absolute("https://example.com"))
        val dict = Variable.DictVariable("dict", JsonObject())

        color.set("#FF0000")
        url.set("https://example.com/path")
        dict.set("""{"key":"value"}""")

        assertEquals(Color.parse("#FF0000"), color.getValue())
        assertEquals(Url.absolute("https://example.com/path"), url.getValue())
        assertEquals("value", (dict.getValue() as JsonObject).getString("key"))
    }

    @Test
    fun `invalid string value is rejected`() {
        assertFailsWith<VariableMutationException> {
            Variable.IntegerVariable("int", 1).set("one")
        }
        assertFailsWith<VariableMutationException> {
            Variable.ArrayVariable("array", JsonArray()).set("""{"not":"array"}""")
        }
    }

    @Test
    fun `value of another type is rejected`() {
        assertFailsWith<VariableMutationException> {
            Variable.StringVariable("string", "").setValueDirectly(1L)
        }
        assertFailsWith<VariableMutationException> {
            Variable.StringVariable(
                "string",
                ""
            ).setValue(from = Variable.IntegerVariable("int", 1))
        }
    }

    @Test
    fun `numeric property setters pass the converted value to actions`() {
        val executor = RecordingPropertyExecutor()
        val integer = numericProperty(DivEvaluableType.INTEGER, executor)
        val number = numericProperty(DivEvaluableType.NUMBER, executor)

        integer.setValueDirectly(2.5)
        number.setValueDirectly(3L)

        assertEquals(listOf<Any>(2L, 3.0), executor.values)
    }

    @Test
    fun `copied property still requires an absolute URL when its getter returns a relative URL`() {
        val executor = RecordingPropertyExecutor()
        val setActions = listOf(DivAction())
        val delegate = PropertyDelegate(
            variableName = "url",
            valueType = DivEvaluableType.URL,
            getExpression = Expression.constant(Url.absolute("https://example.test/")),
            setActions = setActions,
            newValueVarName = "new_value",
            executor = executor,
        )

        val copy = delegate.copy(
            getExpression = Expression.constant(Url.relative("details")),
            setActions = setActions,
            newValueVarName = "new_value",
        )

        assertFailsWith<VariableMutationException> { copy.set("details") }
        assertTrue(executor.values.isEmpty())

        copy.set("app://details")
        assertEquals(listOf<Any>(Url.absolute("app://details")), executor.values)
    }

    private fun numericProperty(type: DivEvaluableType, executor: PropertyVariableExecutor): Variable =
        Variable.PropertyVariable(
            name = "number",
            valueType = type,
            delegate = PropertyDelegate(
                variableName = "number",
                valueType = type,
                getExpression = Expression.constant(0),
                setActions = listOf(DivAction()),
                newValueVarName = "new_value",
                executor = executor,
            ),
        )

    private fun generateAllTypesOfRandomVariables(): List<Variable> {
        return listOf(
            Variable.StringVariable("string_var", Random.nextLong().toString()),
            Variable.IntegerVariable("int_var", Random.nextLong()),
            Variable.DoubleVariable("double_var", Random.nextDouble()),
            Variable.BooleanVariable("boolean_var", Random.nextBoolean()),
            Variable.ColorVariable("color_var", Color.create(Random.nextInt())),
            Variable.UrlVariable("url_var", Url.absolute("https://example.com/${Random.nextLong()}")),
            Variable.DictVariable(
                "dict_var",
                JsonObject { put(Random.nextLong().toString(), Random.nextLong()) }
            ),
            Variable.ArrayVariable("array_var", JsonArray { add(Random.nextLong().toString()) }),
        )
    }

    private class RecordingPropertyExecutor : PropertyVariableExecutor by PropertyVariableExecutor.STUB {
        val values = mutableListOf<Any>()

        override fun performSet(
            propertyName: String,
            newValueVarName: String,
            actions: List<DivAction>,
            newValue: Any,
        ) {
            values += newValue
        }
    }
}
