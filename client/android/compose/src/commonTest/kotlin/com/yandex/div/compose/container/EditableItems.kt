package com.yandex.div.compose.container

import com.yandex.div.model.Div
import com.yandex.div.model.expression.Expression
import com.yandex.div.test.model.action
import com.yandex.div.test.model.arrayExpression
import com.yandex.div.test.model.container
import com.yandex.div.test.model.expression
import com.yandex.div.test.model.itemBuilder
import com.yandex.div.test.model.prototype
import com.yandex.div.test.model.text
import com.yandex.div.test.model.variable

/** Items showing `<local> <id> <index>`; a click sets the item's local variable to `changed`. */
internal fun editableItems(
    id: Expression<String>? = expression("@{it.getString('id')}"),
): Div = container(
    itemBuilder = itemBuilder(
        data = arrayExpression("@{elements}"),
        prototypes = listOf(
            prototype(
                id = id,
                div = text(
                    text = expression("@{local} @{it.getString('id')} @{index}"),
                    variables = listOf(variable("local", "initial")),
                    action = action(url = "div-action://set_variable?name=local&value=changed")
                )
            )
        )
    )
)
