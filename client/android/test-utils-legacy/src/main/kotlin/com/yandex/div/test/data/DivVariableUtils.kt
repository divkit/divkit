package com.yandex.div.test.data

import com.yandex.div2.BoolVariable
import com.yandex.div2.DivVariable
import com.yandex.div2.IntegerVariable
import com.yandex.div2.NumberVariable
import com.yandex.div2.StrVariable

public fun variable(name: String, value: Boolean): DivVariable {
    return DivVariable.Bool(BoolVariable(name = name, value = constant(value)))
}

public fun variable(name: String, value: Long): DivVariable {
    return DivVariable.Integer(IntegerVariable(name = name, value = constant(value)))
}

public fun variable(name: String, value: Double): DivVariable {
    return DivVariable.Number(NumberVariable(name = name, value = constant(value)))
}

public fun variable(name: String, value: String): DivVariable {
    return DivVariable.Str(StrVariable(name = name, value = constant(value)))
}
