package com.yandex.div.runtime.action

import com.yandex.div.core.type.Url
import com.yandex.div.runtime.storedvalue.StoredValue
import com.yandex.div.runtime.storedvalue.StoredValueScope
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class DivUntypedActionTest {

    @Test
    fun `non div-action url`() {
        assertNull(parse("non-div-action://"))
        assertFalse(Url.absolute("non-div-action://").isDivAction)
        assertTrue(Url.absolute("div-action://set_state?state_id=0").isDivAction)
    }

    @Test
    fun `download action`() {
        assertEquals(
            DivUntypedAction.Download(url = "https://example.test/patch?id=1&version=2"),
            parse(
                "div-action://download?url=" +
                    "https%3A%2F%2Fexample.test%2Fpatch%3Fid%3D1%26version%3D2"
            ),
        )
    }

    @Test
    fun `download action without url fails`() {
        assertNull(parse("div-action://download"))
    }

    @Test
    fun `set_state action`() {
        assertEquals(
            DivUntypedAction.SetState(id = "state1", isTemporary = true),
            parse("div-action://set_state?state_id=state1"),
        )
    }

    @Test
    fun `set_state action with temporary=false`() {
        assertEquals(
            DivUntypedAction.SetState(id = "state1", isTemporary = false),
            parse("div-action://set_state?state_id=state1&temporary=false"),
        )
    }

    @Test
    fun `set_state action without id fails`() {
        assertNull(parse("div-action://set_state"))
    }

    @Test
    fun `set_stored_value action`() {
        assertEquals(
            DivUntypedAction.SetStoredValue(
                name = "boolean_value",
                value = "true",
                type = StoredValue.Type.BOOLEAN,
                scope = StoredValueScope.Global,
                lifetime = 1000L,
            ),
            parse(
                "div-action://set_stored_value?name=boolean_value" +
                    "&value=true&type=boolean&lifetime=1000"
            ),
        )
    }

    @Test
    fun `set_stored_value action with card scope`() {
        assertEquals(
            DivUntypedAction.SetStoredValue(
                name = "value",
                value = "stored value",
                type = StoredValue.Type.STRING,
                scope = StoredValueScope.Card,
                lifetime = 1000L,
            ),
            parse(
                "div-action://set_stored_value?name=value&value=stored%20value" +
                    "&type=string&scope=card&lifetime=1000"
            ),
        )
    }

    @Test
    fun `set_stored_value action with invalid scope fallbacks to global scope`() {
        assertEquals(
            DivUntypedAction.SetStoredValue(
                name = "value",
                value = "stored value",
                type = StoredValue.Type.STRING,
                scope = StoredValueScope.Global,
                lifetime = 1000L,
            ),
            parse(
                "div-action://set_stored_value?name=value&value=stored%20value" +
                    "&type=string&scope=invalid&lifetime=1000"
            ),
        )
    }

    @Test
    fun `set_stored_value with invalid type fails`() {
        assertNull(
            parse(
                "div-action://set_stored_value?name=boolean_value" +
                    "&value=true&type=invalid&lifetime=1000"
            )
        )
    }

    @Test
    fun `set_variable action`() {
        assertEquals(
            DivUntypedAction.SetVariable(name = "var", value = "new value"),
            parse("div-action://set_variable?name=var&value=new%20value"),
        )
    }

    @Test
    fun `set_variable action without value fails`() {
        assertNull(parse("div-action://set_variable?name=var"))
    }

    @Test
    fun `hide_tooltip action`() {
        assertEquals(
            DivUntypedAction.HideTooltip(id = "tooltip_id"),
            parse("div-action://hide_tooltip?id=tooltip_id")
        )
    }

    @Test
    fun `show_tooltip action`() {
        assertEquals(
            DivUntypedAction.ShowTooltip(id = "tooltip_id", isMultiple = false),
            parse("div-action://show_tooltip?id=tooltip_id"),
        )
    }

    @Test
    fun `timer action`() {
        assertEquals(
            DivUntypedAction.Timer(id = "timer_id", action = "start"),
            parse("div-action://timer?id=timer_id&action=start"),
        )
    }

    @Test
    fun `timer action without action fails`() {
        assertNull(parse("div-action://timer?id=timer_id"))
    }

    @Test
    fun `video action`() {
        assertEquals(
            DivUntypedAction.Video(id = "video_id", action = "start"),
            parse("div-action://video?id=video_id&action=start"),
        )
    }

    @Test
    fun `video action without action fails`() {
        assertNull(parse("div-action://video?id=video_id"))
    }
}

private fun parse(url: String): DivUntypedAction? = DivUntypedAction.parse(Url.absolute(url))
