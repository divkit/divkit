package com.yandex.div.compose.actions

import com.yandex.div.compose.DivReporter
import com.yandex.div.compose.storedvalues.LazyStoredValuesStorage
import com.yandex.div.model.DivActionSetStoredValue
import com.yandex.div.runtime.action.DivUntypedAction
import com.yandex.div.runtime.expression.evaluate
import com.yandex.div.runtime.storedvalue.StoredValueActionParser
import com.yandex.div.runtime.storedvalue.toStoredValue
import com.yandex.div.runtime.storedvalue.toStoredValueScope
import dev.zacsweers.metro.Inject

@Inject
internal class SetStoredValueActionHandler(
    private val reporter: DivReporter,
    private val storedValuesStorage: LazyStoredValuesStorage
) {
    private val parser = StoredValueActionParser(
        reportError = { message -> reporter.reportError(message) }
    )

    fun handle(
        context: DivActionHandlingContext,
        action: DivActionSetStoredValue
    ) {
        val expressionResolver = context.expressionResolver
        storedValuesStorage.setValue(
            value = action.value.toStoredValue(
                name = action.name.evaluate(expressionResolver),
                resolver = expressionResolver
            ),
            scope = action.scope?.evaluate(expressionResolver).toStoredValueScope(),
            lifetime = action.lifetime.evaluate(expressionResolver)
        )
    }

    fun handle(action: DivUntypedAction.SetStoredValue) {
        val value = parser.parse(
            type = action.type,
            name = action.name,
            value = action.value
        ) ?: return

        storedValuesStorage.setValue(
            value = value,
            scope = action.scope,
            lifetime = action.lifetime
        )
    }
}
