package com.yandex.div.compose

import androidx.compose.runtime.mutableStateOf
import com.yandex.div.compose.actions.DivActionHandlingContext
import com.yandex.div.compose.di.DivLocalComponent
import com.yandex.div.compose.expressions.AndroidExpressionCacheResolver
import com.yandex.div.compose.expressions.DivComposeExpressionResolver
import com.yandex.div.compose.expressions.ExpressionCache
import com.yandex.div.compose.images.transformations.TransformationFactory
import com.yandex.div.compose.network.NetworkRestorationController
import com.yandex.div.compose.state.DivStateStorage
import com.yandex.div.compose.state.PermanentStateStorage
import com.yandex.div.compose.tooltips.TooltipStateStorage
import com.yandex.div.compose.variables.ScopedVariableProvider
import com.yandex.div.compose.variables.VariableAndConstantProvider
import com.yandex.div.compose.visibility.VisibilityActionTracker
import com.yandex.div.evaluable.ScopedStoredValueProvider
import com.yandex.div.evaluable.function.GeneratedBuiltinFunctionProvider
import com.yandex.div.model.Div
import com.yandex.div.model.DivData
import com.yandex.div.runtime.function.FunctionProviderDecorator
import com.yandex.div.runtime.variable.DivVariableController
import org.mockito.kotlin.doReturn
import org.mockito.kotlin.mock

internal fun createExpressionResolver(
    reporter: DivReporter = TestReporter(),
    storedValueProvider: ScopedStoredValueProvider = mock(),
    variableController: DivVariableController = DivVariableController(),
    variableProvider: VariableAndConstantProvider = rootVariableProvider(variableController),
): DivComposeExpressionResolver {
    return DivComposeExpressionResolver(
        functionProvider = FunctionProviderDecorator(GeneratedBuiltinFunctionProvider),
        reporter = reporter,
        storedValueProvider = storedValueProvider,
        variableProvider = variableProvider,
    )
}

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

internal fun rootVariableProvider(
    variableController: DivVariableController = DivVariableController(),
): ScopedVariableProvider = ScopedVariableProvider(variableController, parent = null)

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
    val expressionCache = ExpressionCache(AndroidExpressionCacheResolver(expressionResolver))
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
        variableSource = expressionResolver.variableSource,
        reporter = reporter,
        stateStorage = createStateStorage(rootStates = rootStates),
        tooltipStateStorage = tooltipStateStorage,
        localComponentStorage = mock(),
        collectionItemScopeStorage = mock(),
        states = mutableStateOf(rootStates),
        rootLocalComponent = lazyOf(rootComponent),
    )
}
