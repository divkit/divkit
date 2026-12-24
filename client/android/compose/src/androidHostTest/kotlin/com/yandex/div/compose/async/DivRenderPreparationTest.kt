package com.yandex.div.compose.async

import androidx.test.ext.junit.runners.AndroidJUnit4
import com.yandex.div.compose.DivContext
import com.yandex.div.compose.context.PreparedViewContext
import com.yandex.div.compose.divConfiguration
import com.yandex.div.compose.getViewContext
import com.yandex.div.compose.internal.DivDebugConfiguration
import com.yandex.div.core.annotations.InternalApi
import com.yandex.div.core.json.JsonObject
import com.yandex.div.core.state.DivStatePath
import com.yandex.div.model.Div
import com.yandex.div.model.DivData
import com.yandex.div.parser.json.context.DivParsingEnvironment
import com.yandex.div.parser.json.fromJson
import com.yandex.div.runtime.expression.evaluate
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.asCoroutineDispatcher
import kotlinx.coroutines.async
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.runner.RunWith
import org.robolectric.RuntimeEnvironment
import java.util.concurrent.Executor
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.fail

@RunWith(AndroidJUnit4::class)
@OptIn(ExperimentalCoroutinesApi::class, InternalApi::class)
class DivRenderPreparationTest {
    private val dispatcher = StandardTestDispatcher()
    private val context = DivContext(
        RuntimeEnvironment.getApplication(),
        divConfiguration {},
        DivDebugConfiguration(defaultDispatcher = dispatcher),
    )

    @BeforeTest
    fun setMain() = Dispatchers.setMain(UnconfinedTestDispatcher(dispatcher.scheduler))

    @AfterTest
    fun resetMain() = Dispatchers.resetMain()

    @Test
    fun `local variable shadowing is preserved through preparation and updates`() = runTest(dispatcher) {
        val data = model("@{name}")
        val factory = context.component.viewContextFactory
        val prepared = factory.prepareOnDemand(data)
        DivRenderPreparation.prepare(context, data, prepared)

        val view = context.getViewContext(data, prepared)
        val div = data.states.first().div as Div.Text
        val local = view.getOwnComponent(div.value, view.rootLocalComponent)
        assertEquals("local", div.value.text.evaluate(local.expressionResolver))
        assertEquals("local", local.expressionResolver.findPreparedExpression("@{name}")?.value)
        checkNotNull(local.expressionResolver.variableSource.getMutableVariable("name")).setValueDirectly("updated")
        assertEquals("updated", div.value.text.evaluate(local.expressionResolver))
        assertNull(local.expressionResolver.findPreparedExpression("@{name}"))
    }

    @Test
    fun `constant-only card does not initialize a view context`() = runTest(dispatcher) {
        val data = model("constant")
        val factory = context.component.viewContextFactory
        val prepared = PreparedViewContext(factory, data) { fail("Unexpected view context creation") }

        DivRenderPreparation.prepare(context, data, prepared)

        assertNull(context.component.viewContextStorage.get(data))
    }

    @Test
    fun `clearing prepared context leaves next rendering with a fresh resolver`() = runTest(dispatcher) {
        val data = model("@{name}")
        val factory = context.component.viewContextFactory
        val prepared = factory.prepareOnDemand(data)
        DivRenderPreparation.prepare(context, data, prepared)
        context.getViewContext(data, prepared)
        assertNotNull(context.component.viewContextStorage.get(data))

        context.clearViewContext(data)
        val view = context.getViewContext(data)
        val div = data.states.first().div as Div.Text
        val local = view.getOwnComponent(div.value, view.rootLocalComponent)
        assertEquals("local", div.value.text.evaluate(local.expressionResolver))
        assertNull(local.expressionResolver.findPreparedExpression("@{name}"))
    }

    @Test
    fun `unsafe inactive root does not prevent preparing the active root`() = runTest(dispatcher) {
        val data = modelWithStates("""
            {"state_id":0,"div":{"type":"text","text":"@{name}"}},
            {"state_id":1,"div":$textWithDynamicInitializer}
        """.trimIndent())
        val factory = context.component.viewContextFactory
        val prepared = factory.prepareOnDemand(data)

        DivRenderPreparation.prepare(context, data, prepared)

        val view = context.getViewContext(data, prepared)
        val text = (view.activeRootState?.div as Div.Text).value.text
        val resolver = view.rootLocalComponent.expressionResolver
        assertEquals("root", text.evaluate(resolver))
        assertEquals("root", resolver.findPreparedExpression("@{name}")?.value)
    }

    @Test
    fun `unsafe child does not prevent preparing its sibling`() = runTest(dispatcher) {
        val data = modelWithStates("""
            {"state_id":0,"div":{"type":"container","items":[
                $textWithDynamicInitializer, {"type":"text","text":"@{name}"}
            ]}}
        """.trimIndent())
        val factory = context.component.viewContextFactory
        val prepared = factory.prepareOnDemand(data)

        DivRenderPreparation.prepare(context, data, prepared)

        val view = context.getViewContext(data, prepared)
        val container = (view.activeRootState?.div as Div.Container).value
        val text = (container.items.orEmpty().last() as Div.Text).value.text
        val resolver = view.rootLocalComponent.expressionResolver
        assertEquals("root", text.evaluate(resolver))
        assertEquals("root", resolver.findPreparedExpression("@{name}")?.value)
    }

    @Test
    fun `preparation follows the legacy id of a parent state`() = runTest(dispatcher) {
        val data = modelWithStates("""
            {"state_id":0,"div":{"type":"state","id":"outer","div_id":"legacy",
             "states":[{"state_id":"outer_state","div":{"type":"state","id":"inner","states":[
               {"state_id":"default","div":{"type":"text","text":"@{'default'}"}},
               {"state_id":"selected","div":{"type":"text","text":"@{'selected'}"}}
             ]}}]}}
        """.trimIndent())
        val view = context.getViewContext(data)
        val path = DivStatePath.fromState(0)
            .append("legacy", "outer_state", "outer_state")
            .append("inner", "selected", "selected")
        view.component.stateStorage.setActiveState(path)
        val prepared = context.component.viewContextFactory.prepareOnDemand(data)

        DivRenderPreparation.prepare(context, data, prepared)

        val resolver = view.rootLocalComponent.expressionResolver
        assertEquals("selected", resolver.findPreparedExpression("@{'selected'}")?.value)
    }

    @Test
    fun `expression evaluation runs on the default dispatcher`() = runTest(dispatcher) {
        val workerTasks = ArrayDeque<Runnable>()
        val defaultDispatcher = Executor { workerTasks.addLast(it) }.asCoroutineDispatcher()
        val context = DivContext(
            RuntimeEnvironment.getApplication(),
            divConfiguration {},
            DivDebugConfiguration(defaultDispatcher = defaultDispatcher),
        )
        val data = model("@{name}")
        val prepared = context.component.viewContextFactory.prepareOnDemand(data)
        val preparation = async { DivRenderPreparation.prepare(context, data, prepared) }

        runCurrent()
        workerTasks.removeFirst().run()
        runCurrent()

        assertFalse(preparation.isCompleted)
        workerTasks.removeFirst().run()
        preparation.await()
    }

    private val textWithDynamicInitializer = """
        {"type":"text","text":"@{derived}",
         "variables":[{"name":"derived","type":"string","value":"@{name}"}]}
    """.trimIndent()

    private fun modelWithStates(states: String): DivData = DivData.fromJson(
        DivParsingEnvironment({ throw it }),
        JsonObject("""
            {"log_id":"prepare-test","variables":[{"name":"name","type":"string","value":"root"}],
             "states":[$states]}
        """.trimIndent()),
    )

    private fun model(text: String): DivData = modelWithStates("""
        {"state_id":0,"div":{"type":"text","text":"$text",
            "variables":[{"name":"name","type":"string","value":"local"}]}}
    """.trimIndent())
}
