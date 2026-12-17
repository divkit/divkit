package com.yandex.div.compose.actions

import androidx.compose.ui.focus.FocusRequester
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.yandex.div.compose.focus.FocusBindingStorage
import com.yandex.div.runtime.variable.Variable
import com.yandex.div.test.model.action
import com.yandex.div.test.model.container
import com.yandex.div.test.model.expression
import com.yandex.div.test.model.focusElementAction
import com.yandex.div.test.model.text
import org.junit.runner.RunWith
import org.mockito.kotlin.mock
import org.mockito.kotlin.never
import org.mockito.kotlin.verify
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals

@RunWith(AndroidJUnit4::class)
class FocusElementActionHandlerTest {
    private val firstModel = text(id = "first", text = "First")
    private val secondModel = text(id = "second", text = "Second")
    private val ambiguousModel = text(id = "twice", text = "First match")
    private val otherAmbiguousModel = text(id = "twice", text = "Second match")
    private val goneModel = text(id = "gone", text = "Removed binding")
    private val environment = ActionHandlerEnvironment(
        root = container(items = listOf(firstModel, secondModel, ambiguousModel, otherAmbiguousModel, goneModel)),
    )
    private val storage = FocusBindingStorage(environment.reporter)
    private val handler = FocusElementActionHandler(storage)
    private val requester = mock<FocusRequester>()

    @BeforeTest
    fun setUp() {
        environment.init(
            focusElementActionHandler = handler
        )
    }

    @Test
    fun `element id is evaluated again for each action`() {
        val target = Variable.StringVariable("target", "first")
        environment.variableController.declare(target)
        val second = mock<FocusRequester>()
        val resolver = environment.expressionResolver
        storage.register("first", FocusBindingStorage.Target(requester, firstModel.value(), resolver, null))
        storage.register("second", FocusBindingStorage.Target(second, secondModel.value(), resolver, null))
        val action = action(typed = focusElementAction(expression("@{target}")))

        environment.handle(action)
        target.setValueDirectly("second")
        environment.handle(action)

        verify(requester).requestFocus()
        verify(second).requestFocus()
    }

    @Test
    fun `element id uses the action context`() {
        val localModel = text(id = "local", text = "Local target")
        environment.variableController.declare(Variable.StringVariable("target", "root"))
        val local = ActionHandlerEnvironment(root = localModel)
        local.variableController.declare(Variable.StringVariable("target", "local"))
        storage.register("local", FocusBindingStorage.Target(requester, localModel.value(), local.expressionResolver, null))

        environment.actionHandler.handle(
            context = local.context,
            action = action(typed = focusElementAction(expression("@{target}"))),
            source = DivActionSource.TAP,
        )

        verify(requester).requestFocus()
    }

    @Test
    fun `disabled action does not evaluate element id`() {
        environment.handle(action(isEnabled = false, typed = focusElementAction(expression("@{missing}"))))

        assertEquals(emptyList(), environment.reporter.errors)
    }

    @Test
    fun `missing target reports the requested id`() {
        environment.reporter.failOnError = false

        environment.handle(action(typed = focusElementAction("missing")))

        assertEquals(listOf("Element with id 'missing' not found"), environment.reporter.errors)
    }

    @Test
    fun `ambiguous target reports the requested id and focuses nothing`() {
        environment.reporter.failOnError = false
        val resolver = environment.expressionResolver
        storage.register("twice", FocusBindingStorage.Target(requester, ambiguousModel.value(), resolver, null))
        storage.register("twice", FocusBindingStorage.Target(mock(), otherAmbiguousModel.value(), resolver, null))

        environment.handle(action(typed = focusElementAction("twice")))

        assertEquals(listOf("Element with id 'twice' is ambiguous"), environment.reporter.errors)
        verify(requester, never()).requestFocus()
    }

    @Test
    fun `target that left the composition is not found`() {
        environment.reporter.failOnError = false
        val target = FocusBindingStorage.Target(requester, goneModel.value(), environment.expressionResolver, null)
        storage.register("gone", target)
        storage.unregister("gone", target)

        environment.handle(action(typed = focusElementAction("gone")))

        assertEquals(listOf("Element with id 'gone' not found"), environment.reporter.errors)
    }
}
