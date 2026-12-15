package com.yandex.div.test.model

import com.yandex.div.model.BoolVariable
import com.yandex.div.model.DivAction
import com.yandex.div.model.DivEvaluableType
import com.yandex.div.model.DivVariable
import com.yandex.div.model.IntegerVariable
import com.yandex.div.model.NumberVariable
import com.yandex.div.model.PropertyVariable
import com.yandex.div.model.StrVariable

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

public fun property(
    name: String,
    valueType: DivEvaluableType,
    get: String,
    set: List<DivAction>? = null,
    newValueVariableName: String = "new_value",
): DivVariable {
    return DivVariable.Property(
        PropertyVariable(
            name = name,
            get = constant(get),
            valueType = valueType,
            set = set,
            newValueVariableName = newValueVariableName
        )
    )
}

public fun stringProperty(
    name: String,
    get: String,
    set: List<DivAction>? = null,
    newValueVariableName: String = "new_value",
): DivVariable {
    return property(
        name = name,
        valueType = DivEvaluableType.STRING,
        get = get,
        set = set,
        newValueVariableName = newValueVariableName
    )
}
