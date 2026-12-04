package com.yandex.div.runtime.variable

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
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertSame
import kotlin.test.assertTrue

@OptIn(ExperimentalCoroutinesApi::class)
class DivVariableControllerTest {

    private val internalVariableController = DivVariableController()
    private val underTest = DivVariableController(internalVariableController)

    @BeforeTest
    fun setUp() {
        Dispatchers.setMain(UnconfinedTestDispatcher())
    }

    @AfterTest
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun `putting variables with same name will update value of original one`() {
        val firstVar = Variable.StringVariable("str", "A")
        val secondVar = Variable.StringVariable("str", "B")

        underTest.putOrUpdate(firstVar)
        underTest.putOrUpdate(secondVar)

        val variableInSource = assertNotNull(underTest.variableSource.getMutableVariable("str"))
        assertSame(firstVar, variableInSource)
        assertEquals(secondVar.defaultValue, variableInSource.getValue())
    }

    @Test
    fun `original variable will track change of variable which updated its value`() {
        val firstVar = Variable.StringVariable("str", "A")
        val secondVar = Variable.StringVariable("str", "B")
        underTest.putOrUpdate(firstVar)
        underTest.putOrUpdate(secondVar)

        secondVar.setValue(Variable.StringVariable("unused", "C"))

        val variableInSource = assertNotNull(underTest.variableSource.getMutableVariable("str"))
        assertSame(firstVar, variableInSource)
        assertEquals("C", variableInSource.getValue())
    }

    @Test
    fun `variable declaration notification happens only once`() {
        val observer = RecordingDeclarationObserver()
        underTest.variableSource.observeDeclaration(observer)

        underTest.putOrUpdate(Variable.StringVariable("var_name", "A"))
        underTest.putOrUpdate(Variable.StringVariable("var_name", "B"))

        assertEquals(listOf<Any>("A"), observer.declaredValues)
    }

    @Test
    fun `variable declaration notifications happens after everything updated and declared`() {
        val firstVar = Variable.StringVariable("A", "value of A")
        val secondVar = Variable.StringVariable("B", "value of B")
        var secondVarAtDeclareTime: Variable? = null
        underTest.variableSource.observeDeclaration(object : DeclarationObserver {
            override fun onDeclared(variable: Variable) {
                secondVarAtDeclareTime = underTest.variableSource.getMutableVariable(secondVar.name)
            }

            override fun onUndeclared(variable: Variable) = Unit
        })

        underTest.putOrUpdate(firstVar, secondVar)

        assertSame(secondVar, secondVarAtDeclareTime)
    }

    @Test
    fun `put or update in declaration callback not lead to deadlock`() {
        val secondVar = Variable.StringVariable("B", "value of B")
        val observer = object : RecordingDeclarationObserver() {
            override fun onDeclared(variable: Variable) {
                super.onDeclared(variable)
                underTest.putOrUpdate(secondVar)
            }
        }
        underTest.variableSource.observeDeclaration(observer)

        underTest.putOrUpdate(Variable.StringVariable("A", "value of A"))

        assertEquals(listOf("A", "B"), observer.declared.map { it.name })
    }

    @Test
    fun `request to defined and undefined variable is notified to observer`() {
        val requests = mutableListOf<String>()
        underTest.putOrUpdate(Variable.StringVariable("Defined var", "value of A"))
        underTest.addVariableRequestObserver { requests += it }

        underTest.variableSource.getMutableVariable("Defined var")
        underTest.variableSource.getMutableVariable("Undefined var")

        assertEquals(listOf("Defined var", "Undefined var"), requests)
    }

    @Test
    fun `second declaration of variable throws and does not notify`() {
        val observer = RecordingDeclarationObserver()
        underTest.variableSource.observeDeclaration(observer)
        underTest.declare(Variable.StringVariable("var_name", "A"))

        assertFailsWith<VariableDeclarationException> {
            underTest.declare(Variable.StringVariable("var_name", "B"))
        }
        assertEquals(listOf<Any>("A"), observer.declaredValues)
    }

    @Test
    fun `changing declared variable variable will change variable the variable source`() {
        underTest.declare(Variable.StringVariable("str", "A"))

        underTest.get("str")?.setValue(Variable.StringVariable("str", "B"))

        assertEquals("B", underTest.variableSource.getMutableVariable("str")?.getValue())
    }

    @Test
    fun `lookup checks the internal controller when the variable is missing locally`() {
        internalVariableController.declare(
            Variable.StringVariable("str_internal", "internal_value")
        )

        assertEquals("internal_value", underTest.get("str_internal")?.getValue())
    }

    @Test
    fun `observing variables also observes the internal controller`() {
        val requests = mutableListOf<String>()
        underTest.declare(Variable.StringVariable("strA", "A"))
        internalVariableController.declare(Variable.StringVariable("strB", "B"))
        underTest.addVariableRequestObserver { requests += it }

        underTest.variableSource.getMutableVariable("strA")
        internalVariableController.variableSource.getMutableVariable("strB")

        assertEquals(listOf("strA", "strB"), requests)
    }

    @Test
    fun `removing variable removes only provided variables`() {
        underTest.declare(
            Variable.StringVariable("str_original", "original_value"),
            Variable.StringVariable("str_original2", "original_value"),
            Variable.StringVariable("str_original3", "original_value"),
        )

        underTest.removeAll("str_original")

        assertNull(underTest.get("str_original"))
        assertNotNull(underTest.get("str_original2"))
        assertNotNull(underTest.get("str_original3"))
    }

    @Test
    fun `redeclaration after removal uses only the new variable`() {
        val original = Variable.StringVariable("name", "original_value")
        val redeclared = Variable.StringVariable("name", "redeclared_value")
        underTest.declare(original)
        underTest.removeAll("name")
        assertNull(underTest.get("name"))

        underTest.putOrUpdate(redeclared)
        assertEquals("redeclared_value", underTest.get("name")?.getValue())

        original.setValue(Variable.StringVariable("name", "updated_original"))
        assertEquals("redeclared_value", underTest.get("name")?.getValue())

        redeclared.setValue(Variable.StringVariable("name", "updated_value"))
        assertEquals("updated_value", underTest.get("name")?.getValue())
    }

    @Test
    fun `replacing variable with a variable of other type throws an exception`() {
        underTest.declare(Variable.StringVariable("str_original", "original_value"))

        assertFailsWith<VariableMutationException> {
            underTest.replaceAll(Variable.DoubleVariable("str_original", 1.0))
        }
    }

    @Test
    fun `redeclaration after removal with another type throws`() {
        underTest.declare(Variable.StringVariable("str_original", "original_value"))
        underTest.removeAll("str_original")

        assertFailsWith<VariableMutationException> {
            underTest.putOrUpdate(Variable.DoubleVariable("str_original", 1.0))
        }
    }

    @Test
    fun `isDeclared is true for local and internal variables only`() {
        underTest.declare(Variable.StringVariable("local", "A"))
        internalVariableController.declare(Variable.StringVariable("internal", "B"))

        assertTrue(underTest.isDeclared("local"))
        assertTrue(underTest.isDeclared("internal"))
        assertFalse(underTest.isDeclared("unknown"))
        assertFalse(internalVariableController.isDeclared("local"))
    }

    @Test
    fun `declaring several variables fails entirely if one of them is already declared`() {
        underTest.declare(Variable.StringVariable("existing", "A"))

        assertFailsWith<VariableDeclarationException> {
            underTest.declare(
                Variable.StringVariable("new", "B"),
                Variable.StringVariable("existing", "C")
            )
        }
        assertNull(underTest.get("new"))
        assertEquals("A", underTest.get("existing")?.getValue())
    }

    @Test
    fun `declaring a batch with a repeated name leaves the names available`() {
        val first = Variable.StringVariable("name", "first")
        val second = Variable.StringVariable("name", "second")

        assertFailsWith<VariableDeclarationException> { underTest.declare(first, second) }

        assertNull(underTest.get("name"))
        underTest.declare(first)
        assertSame(first, underTest.get("name"))
    }

    @Test
    fun `a type conflict in a declaration batch leaves all names available for retry`() {
        underTest.declare(Variable.StringVariable("removed", "original"))
        underTest.removeAll("removed")
        val observer = RecordingDeclarationObserver()
        underTest.variableSource.observeDeclaration(observer)
        val fresh = Variable.StringVariable("fresh", "new")

        assertFailsWith<VariableMutationException> {
            underTest.declare(fresh, Variable.IntegerVariable("removed", 1L))
        }

        assertNull(underTest.get("fresh"))
        assertNull(underTest.get("removed"))
        assertTrue(observer.declared.isEmpty())
        val restored = Variable.StringVariable("removed", "restored")
        underTest.declare(fresh, restored)
        assertEquals(listOf<Variable>(fresh, restored), observer.declared)
    }

    @Test
    fun `variable declared in internal controller can be redeclared locally`() {
        internalVariableController.declare(Variable.StringVariable("name", "internal"))

        underTest.declare(Variable.StringVariable("name", "local"))

        assertEquals("local", underTest.get("name")?.getValue())
        assertEquals("internal", internalVariableController.get("name")?.getValue())
    }

    @Test
    fun `replaceAll removes variables which are not provided`() {
        underTest.declare(
            Variable.StringVariable("kept", "A"),
            Variable.StringVariable("dropped", "B")
        )

        underTest.replaceAll(
            Variable.StringVariable("kept", "A2"),
            Variable.StringVariable("added", "C")
        )

        assertEquals("A2", underTest.get("kept")?.getValue())
        assertEquals("C", underTest.get("added")?.getValue())
        assertFalse(underTest.isDeclared("dropped"))
    }

    @Test
    fun `replaceAll and removeAll do not affect internal controller`() {
        internalVariableController.declare(Variable.StringVariable("internal", "A"))

        underTest.replaceAll(Variable.StringVariable("local", "B"))
        underTest.removeAll("internal")

        assertEquals("A", underTest.get("internal")?.getValue())
    }

    @Test
    fun `removing variable notifies declaration observer about undeclaration`() {
        val variable = Variable.StringVariable("name", "A")
        underTest.declare(variable)
        val observer = RecordingDeclarationObserver()
        underTest.variableSource.observeDeclaration(observer)

        underTest.removeAll("name")

        assertEquals(listOf<Variable>(variable), observer.undeclared)
    }

    @Test
    fun `captureAllVariables returns local and internal variables`() {
        val local = Variable.StringVariable("local", "A")
        val internal = Variable.StringVariable("internal", "B")
        underTest.declare(local)
        internalVariableController.declare(internal)

        assertEquals(setOf<Variable>(local, internal), underTest.captureAllVariables().toSet())
    }

    @Test
    fun `removed request observer is not notified`() {
        val requests = mutableListOf<String>()
        val observer: VariableRequestObserver = { requests += it }
        underTest.addVariableRequestObserver(observer)
        underTest.removeVariableRequestObserver(observer)

        underTest.variableSource.getMutableVariable("name")

        assertEquals(emptyList(), requests)
    }
}

private open class RecordingDeclarationObserver : DeclarationObserver {
    val declared = mutableListOf<Variable>()
    val declaredValues = mutableListOf<Any>()
    val undeclared = mutableListOf<Variable>()

    override fun onDeclared(variable: Variable) {
        declared += variable
        declaredValues += variable.getValue()
    }

    override fun onUndeclared(variable: Variable) {
        undeclared += variable
    }
}
