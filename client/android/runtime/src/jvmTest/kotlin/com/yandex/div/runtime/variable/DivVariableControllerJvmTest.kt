package com.yandex.div.runtime.variable

import kotlin.test.Test
import kotlin.test.assertEquals

class DivVariableControllerJvmTest {

    @Test
    fun `declares and updates variables without a main dispatcher`() {
        val controller = DivVariableController()
        controller.declare(Variable.StringVariable("declared", "before"))
        assertEquals("before", controller.get("declared")?.getValue())

        controller.putOrUpdate(
            Variable.StringVariable("declared", "after"),
            Variable.IntegerVariable("added", 3L),
        )

        assertEquals("after", controller.get("declared")?.getValue())
        assertEquals(3L, controller.get("added")?.getValue())
    }
}
