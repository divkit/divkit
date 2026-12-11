package com.yandex.div.runtime.action

import com.yandex.div.core.json.JsonArray
import com.yandex.div.core.json.JsonObject
import com.yandex.div.runtime.variable.Variable
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue

class UpdateStructureHelperTest {

    private val errors = mutableListOf<String>()
    private val underTest = UpdateStructureHelper(reportError = { errors += it })

    @Test
    fun `nested dict value is replaced and observers are notified`() {
        val initialValue = JsonObject("""{"user":{"tags":["a","b"]}}""")
        val variable = Variable.DictVariable("dict", initialValue)
        var callbackCount = 0
        variable.addObserver { callbackCount++ }

        underTest.updateDictStructure(variable, "user/tags/1", "c")

        assertEquals(
            JsonObject("""{"user":{"tags":["a","c"]}}""").toString(),
            variable.getValue().toString()
        )
        assertEquals("""{"user":{"tags":["a","b"]}}""", initialValue.toString())
        assertEquals(1, callbackCount)
        assertTrue(errors.isEmpty())
    }

    @Test
    fun `value is appended at array end`() {
        val variable = Variable.ArrayVariable("array", JsonArray("""[1,[2]]"""))

        underTest.updateArrayStructure(variable, "1/1", 3L)

        assertEquals("[1,[2,3]]", variable.getValue().toString())
    }

    @Test
    fun `new dict key is added`() {
        val variable = Variable.DictVariable("dict", JsonObject("""{"a":1}"""))

        underTest.updateDictStructure(variable, "/b/", true)

        assertEquals(JsonObject("""{"a":1,"b":true}""").toString(), variable.getValue().toString())
    }

    @Test
    fun `position after array end is rejected`() {
        assertError("Position '3' is out of array bounds") {
            underTest.updateArrayStructure(
                Variable.ArrayVariable("array", JsonArray("[1,2]")),
                "3",
                3L
            )
        }
    }

    @Test
    fun `non numeric array index is rejected`() {
        assertError("Unable to use 'first' as array index") {
            underTest.updateArrayStructure(
                Variable.ArrayVariable("array", JsonArray("[[1]]")),
                "first/0",
                3L
            )
        }
        assertError("Unable to use 'last' as array index") {
            underTest.updateArrayStructure(
                Variable.ArrayVariable("array", JsonArray("[1]")),
                "last",
                3L
            )
        }
    }

    @Test
    fun `missing intermediate element is rejected`() {
        assertError("Element with path 'a/b' is not found") {
            underTest.updateDictStructure(
                Variable.DictVariable("dict", JsonObject("""{"a":{"b":null}}""")),
                "a/b/c",
                1L
            )
        }
    }

    @Test
    fun `primitive intermediate element is rejected`() {
        assertError("Element with path 'a' is not a structure") {
            underTest.updateDictStructure(
                Variable.DictVariable("dict", JsonObject("""{"a":1}""")),
                "a/b",
                1L
            )
        }
    }

    @Test
    fun `path of separators only is rejected`() {
        assertError("Malformed path '//': all path segments are empty") {
            underTest.updateDictStructure(Variable.DictVariable("dict", JsonObject()), "//", 1L)
        }
    }

    @Test
    fun `empty path is not supported`() {
        assertFailsWith<NoSuchElementException> {
            underTest.updateDictStructure(Variable.DictVariable("dict", JsonObject()), "", 1L)
        }
    }

    private fun assertError(message: String, block: () -> Unit) {
        errors.clear()
        block()
        assertEquals(listOf(message), errors)
    }
}
