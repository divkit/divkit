package com.yandex.div.evaluable.function

import com.yandex.div.core.json.JsonArray
import com.yandex.div.core.type.Url
import com.yandex.div.evaluable.Evaluable
import com.yandex.div.evaluable.EvaluableException
import com.yandex.div.evaluable.EvaluableType
import com.yandex.div.evaluable.EvaluationContext
import com.yandex.div.evaluable.Evaluator
import com.yandex.div.evaluable.ExpressionContext
import com.yandex.div.evaluable.Function
import com.yandex.div.evaluable.FunctionArgument
import com.yandex.div.evaluable.FunctionProvider
import com.yandex.div.evaluable.ScopedStoredValueProvider
import com.yandex.div.evaluable.builtinFunctionProvider
import com.yandex.div.evaluable.warmUpBuiltinFunctionProvider
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertIs
import kotlin.test.assertSame

class EvaluablePortabilityTest {

    @Test
    fun repeatedWarmUpPreservesBuiltinProvider() {
        val provider = builtinFunctionProvider
        warmUpBuiltinFunctionProvider()
        warmUpBuiltinFunctionProvider()

        assertSame(provider, builtinFunctionProvider)
        assertEquals(EvaluableType.INTEGER, provider.get("abs", listOf(EvaluableType.INTEGER)).resultType)
        assertEquals(EvaluableType.BOOLEAN, provider.getMethod("isEmpty", listOf(EvaluableType.DICT)).resultType)
    }

    @Test
    fun resolvesLeapYearMonthBoundaries() {
        assertEquals(
            "2024-02-29",
            evaluate("formatDateAsUTC(setDay(setMonth(setYear(parseUnixTime(0), 2024), 3), -1), 'yyyy-MM-dd')"),
        )
        assertEquals(
            "2024-02-29",
            evaluate("formatDateAsUTC(setDay(setMonth(setYear(parseUnixTime(0), 2024), 2), 29), 'yyyy-MM-dd')"),
        )
    }

    @Test
    fun preservesMillisWhenSettingCalendarFieldsBeforeEpoch() {
        assertEquals(
            "1969-12-01 23:59:59.999",
            evaluate("formatDateAsUTC(setDay(addMillis(parseUnixTime(0), -1), 1), 'yyyy-MM-dd HH:mm:ss.SSS')"),
        )
    }

    @Test
    fun formatsUtcWithLocaleAndRepeatedPatternFields() {
        assertEquals(
            "015/02/70 012:034:056",
            evaluate("formatDateAsUTCWithLocale(parseUnixTime(3933296), 'ddd/MM/yy HHH:mmm:sss', 'en-US')"),
        )
    }

    @Test
    fun toUrlAcceptsAbsoluteUrlsIncludingCustomSchemes() {
        val evaluator = createEvaluator()
        for (url in listOf("https://ya.ru", "div-action://set_variable?name=x&value=1")) {
            val result = evaluator.eval<Url>(Evaluable.prepare("@{toUrl('$url')}"))
            assertEquals(url, result.toString())
        }
    }

    @Test
    fun toUrlRejectsRelativeAndMalformedUrls() {
        val evaluator = createEvaluator()
        val invalidUrls = listOf(
            "",
            "relative/path",
            "https://ya.ru/a b",
            "https://ya.ru/%ZZ",
            "https://ya.ru:65536/",
        )
        for (url in invalidUrls) {
            val failure = assertFailsWith<EvaluableException>(url) {
                evaluator.eval<Url>(Evaluable.prepare("@{toUrl('$url')}"))
            }
            assertEquals("Failed to evaluate [toUrl('$url')]. Unable to convert value to Url.", failure.message)
        }
    }

    @Test
    fun arrayUrlConversionAcceptsCustomSchemesAndFallsBackForMalformedUrls() {
        val evaluator = createEvaluator(variable = JsonArray {
            add("app://details")
            add("https://ya.ru/%ZZ")
        })
        val valid = Evaluable.prepare("@{getUrlFromArray(destination, 0)}")
        val invalid = Evaluable.prepare("@{getOptUrlFromArray(destination, 1, 'app://fallback')}")

        assertEquals(Url.absolute("app://details"), evaluator.eval<Url>(valid))
        assertEquals(Url.absolute("app://fallback"), evaluator.eval<Url>(invalid))
    }

    @Test
    fun variableKeepsItsUrlType() {
        val destination = Url.absolute("https://example.org/destination")
        val evaluator = createEvaluator(variable = destination)
        val expressions = listOf(
            Evaluable.prepare("@{destination}"),
            Evaluable.lazy("@{destination}"),
            Evaluable.prepare("@{true ? destination : other}"),
            Evaluable.prepare("@{missing !: destination}"),
        )

        for (expression in expressions) {
            assertEquals(destination, evaluator.eval<Url>(expression), expression.rawExpr)
        }
    }

    @Test
    fun urlFromVariableReachesCustomFunction() {
        val variable = Url.absolute("https://example.org/variable")
        val echoUrl = object : Function() {
            override val name = "echoUrl"
            override val declaredArgs = listOf(FunctionArgument(type = EvaluableType.URL))
            override val resultType = EvaluableType.URL
            override val isPure = true

            override fun evaluate(
                evaluationContext: EvaluationContext,
                expressionContext: ExpressionContext,
                args: List<Any>,
            ): Any = assertIs<Url>(args.single())
        }
        val functions = object : FunctionProvider by builtinFunctionProvider {
            override fun get(name: String, args: List<EvaluableType>): Function =
                if (name == echoUrl.name) {
                    echoUrl
                } else {
                    builtinFunctionProvider.get(name, args)
                }
        }
        val evaluator = createEvaluator(variable = variable, functions = functions)
        val expression = Evaluable.prepare(
            "@{echoUrl(getUrlValue('destination', toUrl('https://example.org/fallback')))}"
        )

        assertEquals(variable, evaluator.eval<Url>(expression))
    }

    @Test
    fun storedUrlTakesPrecedenceOverFallback() {
        val stored = Url.absolute("https://example.org/stored")
        val evaluator = createEvaluator(stored = stored)
        val expression = Evaluable.prepare(
            "@{getStoredUrlValue('saved', 'global', toUrl('https://example.org/fallback'))}"
        )

        assertEquals(stored, evaluator.eval<Url>(expression))
    }

    @Test
    fun rejectsMalformedDecimalPatterns() {
        for (pattern in listOf("..", ".,", "#,.", "0#0", "#.##0")) {
            val failure = assertFailsWith<EvaluableException> { evaluate("0.decimalFormat('$pattern')") }
            assertEquals("Failed to evaluate [decimalFormat('$pattern')]. Incorrect format pattern.", failure.message)
        }
    }

    @Test
    fun formatsDecimalsUsingTheRequestedLocale() {
        assertEquals("123,4", evaluate("123.4.decimalFormat('.#', 'ru-RU')"))
        assertEquals("123.4", evaluate("123.4.decimalFormat('.#', 'en-US')"))
    }

    private fun evaluate(expression: String): String =
        createEvaluator().eval(Evaluable.prepare("@{$expression}"))

    private fun createEvaluator(
        variable: Any? = null,
        stored: Url? = null,
        functions: FunctionProvider = builtinFunctionProvider,
    ): Evaluator {
        val context = EvaluationContext(
            variableProvider = { if (it == "destination") variable else null },
            storedValueProvider = object : ScopedStoredValueProvider {
                override fun get(name: String, scope: String): Any? =
                    if (name == "saved" && scope == "global") stored else null
            },
            functionProvider = functions,
            warningSender = { _, _ -> },
        )
        return Evaluator(context)
    }
}
