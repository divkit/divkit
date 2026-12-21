package com.yandex.div.compose

import androidx.compose.runtime.mutableStateOf
import com.yandex.div.compose.actions.AndroidActionBlockLocatorFactory
import com.yandex.div.compose.actions.DivActionHandlingContext
import com.yandex.div.compose.di.DivLocalComponent
import com.yandex.div.compose.expressions.DivComposeExpressionResolver
import com.yandex.div.compose.expressions.ExpressionCache
import com.yandex.div.compose.images.transformations.TransformationFactory
import com.yandex.div.compose.network.NetworkRestorationController
import com.yandex.div.compose.state.DivStateStorage
import com.yandex.div.compose.state.PermanentStateStorage
import com.yandex.div.compose.tooltips.TooltipStateStorage
import com.yandex.div.compose.visibility.VisibilityActionTracker
import com.yandex.div.model.Div
import com.yandex.div.model.DivData
import com.yandex.div.runtime.variable.DivVariableController
import org.mockito.kotlin.doReturn
import org.mockito.kotlin.mock

internal fun createStateStorage(
    data: DivData = mock(),
    permanentStateStorage: PermanentStateStorage = PermanentStateStorage(),
    rootStates: List<DivData.State> = emptyList(),
): DivStateStorage = DivStateStorage(
    data = data,
    permanentStateStorage = permanentStateStorage,
    rootStates = mutableStateOf(rootStates),
    viewContextStorage = mock(),
)

internal fun mockLocalComponent(
    reporter: DivReporter = TestReporter(),
    networkRestorationController: NetworkRestorationController? = null,
    stateStorage: DivStateStorage = createStateStorage(),
    transformationFactory: TransformationFactory = mock(),
    variableController: DivVariableController = DivVariableController(),
    visibilityActionTracker: VisibilityActionTracker = mock(),
): DivLocalComponent {
    val variableProvider = rootVariableProvider(variableController)
    val expressionResolver = createExpressionResolver(
        reporter = reporter,
        variableProvider = variableProvider
    )
    val actionHandlingContext = createActionHandlingContext(expressionResolver)
    val expressionCache = ExpressionCache(expressionResolver)
    return mock<DivLocalComponent> {
        on { this.actionHandlingContext } doReturn actionHandlingContext
        on { this.expressionCache } doReturn expressionCache
        on { this.expressionResolver } doReturn expressionResolver
        on { this.reporter } doReturn reporter
        on { this.stateStorage } doReturn stateStorage
        on { this.transformationFactory } doReturn transformationFactory
        on { this.variableProvider } doReturn variableProvider
        on { this.visibilityActionTracker } doReturn visibilityActionTracker
        networkRestorationController?.let {
            on { this.networkRestorationController } doReturn it
        }
    }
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
        locatorFactory = AndroidActionBlockLocatorFactory(
            collectionItemScopeStorage = mock(),
            localComponentStorage = mock(),
            rootLocalComponent = lazyOf(rootComponent),
            states = mutableStateOf(rootStates),
            stateStorage = createStateStorage(rootStates = rootStates),
            tooltipStateStorage = tooltipStateStorage,
        ),
        reporter = reporter,
        variableSource = expressionResolver.variableSource,
    )
}
