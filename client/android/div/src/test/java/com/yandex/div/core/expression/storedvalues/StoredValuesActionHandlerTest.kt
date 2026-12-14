package com.yandex.div.core.expression.storedvalues

import android.net.Uri
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.yandex.div.DivDataTag
import com.yandex.div.core.dagger.Div2Component
import com.yandex.div.core.util.EnableAssertsRule
import com.yandex.div.core.view2.Div2View
import com.yandex.div.core.view2.errors.ErrorCollector
import com.yandex.div.internal.storedvalues.StoredValueScope
import com.yandex.div2.DivActionSetStoredValue
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import org.junit.Rule
import org.junit.runner.RunWith
import org.mockito.kotlin.any
import org.mockito.kotlin.argumentCaptor
import org.mockito.kotlin.doReturn
import org.mockito.kotlin.mock
import org.mockito.kotlin.never
import org.mockito.kotlin.verify
import org.mockito.kotlin.verifyNoInteractions

@RunWith(AndroidJUnit4::class)
class StoredValuesActionHandlerTest {

    @get:Rule
    val enableAssertsRule = EnableAssertsRule()

    private val storedValuesController = mock<StoredValuesController>()
    private val div2Component = mock<Div2Component> {
        on { storedValuesController } doReturn storedValuesController
    }
    private val errorCollector = mock<ErrorCollector>()
    private val view = mock<Div2View> {
        on { div2Component } doReturn div2Component
        on { divTag } doReturn DivDataTag("card")
        on { errorCollector } doReturn errorCollector
    }
    private val scopeCaptor = argumentCaptor<StoredValueScope>()

    @Test
    fun `missing scope uses global scope without assertion`() {
        handleAction()

        verifyStoredValue(StoredValueScope.Global)
        verify(view, never()).logError(any())
    }

    @Test
    fun `card scope is passed to controller`() {
        handleAction(scope = "card")

        verifyStoredValue(StoredValueScope.Card)
    }

    @Test
    fun `global scope is passed to controller`() {
        handleAction(scope = "global")

        verifyStoredValue(StoredValueScope.Global)
    }

    @Test
    fun `unknown scope logs error and uses global scope`() {
        handleAction(scope = "unknown")

        verify(view).logError(any())
        verifyStoredValue(StoredValueScope.Global)
    }

    @Test
    fun `missing required name triggers assertion`() {
        assertFailsWith<AssertionError> {
            handleAction(name = null)
        }

        verifyNoInteractions(storedValuesController)
    }

    private fun handleAction(
        scope: String? = null,
        name: String? = VALUE_NAME,
    ) {
        val nameParameter = name?.let { "&name=$it" } ?: ""
        val scopeParameter = scope?.let { "&scope=$it" } ?: ""
        val uri = Uri.parse(
            "div-action://set_stored_value" +
                "?value=value&type=string&lifetime=10$nameParameter$scopeParameter"
        )

        StoredValuesActionHandler.handleAction(uri, view)
    }

    private fun verifyStoredValue(expectedScope: StoredValueScope) {
        verify(storedValuesController).setStoredValue(
            value = any(),
            lifetime = any(),
            scope = scopeCaptor.capture(),
            dataTag = any(),
            errorCollector = any(),
        )
        assertEquals(expectedScope, scopeCaptor.firstValue)
    }

    private companion object {
        const val VALUE_NAME = "stored"
    }
}
