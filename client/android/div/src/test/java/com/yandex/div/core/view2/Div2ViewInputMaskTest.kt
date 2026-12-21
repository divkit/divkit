package com.yandex.div.core.view2

import android.view.inputmethod.EditorInfo
import android.widget.EditText
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.yandex.div.DivDataTag
import com.yandex.div.core.Div2Context
import com.yandex.div.core.DivConfiguration
import com.yandex.div.core.DivKit
import com.yandex.div.data.DivParsingEnvironment
import com.yandex.div.test.testContextThemeWrapper
import com.yandex.div2.DivData
import org.json.JSONObject
import org.junit.runner.RunWith
import org.mockito.kotlin.mock
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

@RunWith(AndroidJUnit4::class)
class Div2ViewInputMaskTest {
    private val context =
        Div2Context(
            testContextThemeWrapper(),
            DivConfiguration.Builder(mock()).enableBindOnAttach(false).build(),
        )
    private val divView = Div2View(context)

    @AfterTest
    fun tearDown() {
        divView.cleanup()
        DivKit.resetSingletonForTesting()
    }

    @Test
    fun `cursor stays after inserted digit when mask separator changes`() {
        checkCursorAfterInsertion(alwaysVisible = "@{false}")
    }

    @Test
    fun `cursor stays after inserted digit when pattern and always_visible change together`() {
        checkCursorAfterInsertion(alwaysVisible = "@{len(raw) >= 5}")
    }

    @Test
    fun `cursor stays after replacing a digit with itself when always_visible changes`() {
        val input = createInput(pattern = "00-00", alwaysVisible = "@{visible}")
        val connection = requireNotNull(input.onCreateInputConnection(EditorInfo()))
        input.setSelection(3, 4)
        assertTrue(connection.commitText("3", 1))
        assertEquals(4, input.selectionStart)

        assertNull(divView.setVariable("visible", "true"))

        assertEquals("12-34", input.text.toString())
        assertEquals(4, input.selectionStart)
    }

    private fun checkCursorAfterInsertion(alwaysVisible: String) {
        val input = createInput(pattern = "@{len(raw) >= 5 ? '00 000' : '00-000'}", alwaysVisible = alwaysVisible)
        input.setSelection(3)

        input.editableText.insert(input.selectionStart, "8")

        assertEquals("12 834", input.text.toString())
        assertEquals(4, input.selectionStart)
        assertEquals("12 834", divView.expressionResolver.getVariable("formatted")?.getValue())
        assertEquals("12834", divView.expressionResolver.getVariable("raw")?.getValue())
    }

    private fun createInput(pattern: String, alwaysVisible: String): EditText {
        val card =
            JSONObject(
                """
                {
                  "log_id": "test",
                  "variables": [
                    {"type": "boolean", "name": "visible", "value": false},
                    {"type": "string", "name": "raw", "value": "1234"},
                    {"type": "string", "name": "formatted", "value": ""}
                  ],
                  "states": [{"state_id": 0, "div": {
                    "type": "input",
                    "id": "input",
                    "text_variable": "formatted",
                    "mask": {
                      "type": "fixed_length",
                      "raw_text_variable": "raw",
                      "always_visible": "$alwaysVisible",
                      "pattern": "$pattern",
                      "pattern_elements": [{"key": "0", "regex": "[0-9]"}]
                    }
                  }}]
                }
                """.trimIndent(),
            )
        val data = DivData(DivParsingEnvironment(logger = { throw it }), card)
        divView.setData(data, DivDataTag("test"))
        val input = divView.findViewWithTag<EditText>("input")
        input.requestFocus()
        return input
    }
}
