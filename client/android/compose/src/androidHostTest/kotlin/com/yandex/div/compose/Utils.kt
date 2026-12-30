package com.yandex.div.compose

import androidx.compose.runtime.mutableStateOf
import com.yandex.div.compose.actions.ActionBlockLocatorFactory
import com.yandex.div.compose.actions.DivActionHandlingContext
import com.yandex.div.compose.context.DivViewContextStorage
import com.yandex.div.compose.di.DivLocalComponent
import com.yandex.div.compose.expressions.DivComposeExpressionResolver
import com.yandex.div.compose.state.DivStateStorage
import com.yandex.div.compose.tooltips.TooltipStateStorage
import com.yandex.div.model.Div
import com.yandex.div.model.DivData
import com.yandex.div.test.model.data
import com.yandex.div.test.model.text
import org.mockito.kotlin.doReturn
import org.mockito.kotlin.mock

internal fun createStateStorage(
    data: DivData = data(content = text(text = "Root")),
): DivStateStorage {
    return DivStateStorage(
        data = data,
        viewContextStorage = DivViewContextStorage(),
    )
}

internal fun createActionHandlingContext(
    expressionResolver: DivComposeExpressionResolver,
    reporter: DivReporter = TestReporter(),
    tooltipStateStorage: TooltipStateStorage = mock(),
    root: Div? = null,
): DivActionHandlingContext {
    val rootStates = root?.let { listOf(DivData.State(stateId = 0L, div = it)) }.orEmpty()
    val rootComponent = mock<DivLocalComponent> {
        on { this.expressionResolver } doReturn expressionResolver
    }
    return DivActionHandlingContext(
        cardId = "test",
        expressionResolver = expressionResolver,
        locatorFactory = ActionBlockLocatorFactory(
            collectionItemScopeStorage = mock(),
            localComponentStorage = mock(),
            rootLocalComponent = lazyOf(rootComponent),
            states = mutableStateOf(rootStates),
            stateStorage = createStateStorage(),
            tooltipStateStorage = tooltipStateStorage,
        ),
        reporter = reporter,
        variableSource = expressionResolver.variableSource,
    )
}
