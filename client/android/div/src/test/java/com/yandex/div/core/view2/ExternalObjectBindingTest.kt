package com.yandex.div.core.view2

import android.view.View
import android.view.ViewGroup
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.yandex.div.DivDataTag
import com.yandex.div.core.Div2Context
import com.yandex.div.core.DivConfiguration
import com.yandex.div.core.DivCustomContainerViewAdapter
import com.yandex.div.core.state.DivStatePath
import com.yandex.div.json.expressions.ExpressionResolver
import com.yandex.div.serialization.Deserializer
import com.yandex.div.serialization.DivKitJsonParser
import com.yandex.div.serialization.ExternalObjectMatcher
import com.yandex.div.serialization.ParsingContext
import com.yandex.div.test.testContextThemeWrapper
import com.yandex.div2.DivCustom
import com.yandex.div2.DivExtension
import org.json.JSONObject
import org.junit.runner.RunWith
import org.mockito.kotlin.mock
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertSame

@RunWith(AndroidJUnit4::class)
class ExternalObjectBindingTest {

    private val type = "ad"
    private val tag = DivDataTag("test")
    private var propsParseCount = 0
    private var customViewReleaseCount = 0
    private val bindings = mutableListOf<Int>()
    private val propsMatcher = ExternalObjectMatcher<Int> { _, parent, key, _ ->
        parent is DivCustom && parent.customType == type && key == "custom_props"
    }
    private val parserBuilder = DivKitJsonParser.Builder()
    private val propsParser = object : Deserializer<JSONObject, Int> {
        override fun deserialize(context: ParsingContext, data: JSONObject): Int {
            propsParseCount++
            return data.getInt("value")
        }
    }
    private val adapter = object : DivCustomContainerViewAdapter by DivCustomContainerViewAdapter.STUB {
        override fun isCustomTypeSupported(type: String) = type == this@ExternalObjectBindingTest.type
        override fun createView(
            div: DivCustom,
            divView: Div2View,
            expressionResolver: ExpressionResolver,
            path: DivStatePath,
        ): View = View(divView.context)

        override fun bindView(
            view: View,
            div: DivCustom,
            divView: Div2View,
            expressionResolver: ExpressionResolver,
            path: DivStatePath,
        ) {
            bindings += requireNotNull(div.externalCustomProps?.getParsedSafely<Int>()).getOrThrow()
        }

        override fun release(view: View, div: DivCustom) {
            customViewReleaseCount++
        }
    }
    private val view = createView()

    @AfterTest
    fun tearDown() {
        view.cleanup()
    }

    @Test
    fun `simple rebind delivers updated custom props to the adapter`() {
        val parser = parserBuilder.externalObjectParser(propsMatcher, propsParser).build()
        val first = parser.deserializeData(card())
        val second = parser.deserializeData(card(custom(value = 2)))

        view.setData(first, tag)
        view.setData(second, tag)

        assertEquals(listOf(1, 2), bindings)
    }

    @Test
    fun `binding the same data after cleanup does not reparse custom props`() {
        val parser = parserBuilder.externalObjectParser(propsMatcher, propsParser).build()
        val data = parser.deserializeData(card())
        assertEquals(1, propsParseCount)

        view.setData(data, tag)
        view.cleanup()
        view.setData(data, tag)

        assertEquals(listOf(1, 1), bindings)
        assertEquals(1, propsParseCount)
    }

    @Test
    fun `complex rebind reuses custom view with constant template props`() {
        assertComplexRebindReusesTemplate(custom())

        assertEquals(2, propsParseCount)
        assertEquals(0, customViewReleaseCount)
    }

    @Test
    fun `complex rebind reuses container and children with prepared extension params`() {
        var paramsParseCount = 0
        val paramsMatcher = ExternalObjectMatcher<String> { _, parent, key, _ ->
            parent is DivExtension && parent.id == type && key == "params"
        }
        parserBuilder.externalObjectParser(paramsMatcher, object : Deserializer<JSONObject, String> {
            override fun deserialize(context: ParsingContext, data: JSONObject): String {
                paramsParseCount++
                return data.getString("value")
            }
        })
        assertComplexRebindReusesTemplate("""
            {
                "type": "container",
                "extensions": [{"id": "$type", "params": {"value": "prepared"}}],
                "items": [{"type": "text", "text": "child"}]
            }
        """.trimIndent())

        assertEquals(2, paramsParseCount)
    }

    private fun assertComplexRebindReusesTemplate(template: String) {
        val parser = parserBuilder.externalObjectParser(propsMatcher, propsParser).build()
        parser.retainTemplates(JSONObject("""{"reused": $template}"""))
        val first = parser.deserializeData(card("""
            {"type": "container", "items": [{"type": "reused"}]}
        """.trimIndent()))
        val second = parser.deserializeData(card("""
            {
                "type": "container",
                "items": [{"type": "reused"}, {"type": "text", "text": "new sibling"}]
            }
        """.trimIndent()))

        view.setData(first, tag)
        val root = assertIs<ViewGroup>(view.getChildAt(0))
        val original = assertIs<ViewGroup>(root.getChildAt(0))
        val child = assertNotNull(original.getChildAt(0))

        view.setData(second, tag)
        assertSame(second, view.divData)
        val updatedRoot = assertIs<ViewGroup>(view.getChildAt(0))
        val rebound = assertIs<ViewGroup>(updatedRoot.getChildAt(0))
        assertSame(original, rebound)
        assertSame(child, rebound.getChildAt(0))
    }

    private fun createView(): Div2View {
        val configuration = DivConfiguration.Builder(mock())
            .divCustomContainerViewAdapter(adapter)
            .enableBindOnAttach(false)
            .enableComplexRebind(true)
            .build()
        return Div2View(Div2Context(testContextThemeWrapper(), configuration))
    }

    private fun custom(value: Int = 1) = """
        {"type": "custom", "custom_type": "$type", "custom_props": {"value": $value}}
    """.trimIndent()

    private fun card(div: String = custom()) = JSONObject("""
        {
            "log_id": "test",
            "states": [{
                "state_id": 0,
                "div": $div
            }]
        }
    """.trimIndent())
}
