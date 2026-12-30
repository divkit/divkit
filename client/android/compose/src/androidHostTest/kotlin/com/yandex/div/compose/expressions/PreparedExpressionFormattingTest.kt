package com.yandex.div.compose.expressions

import com.yandex.div.compose.ComposeTestBase
import com.yandex.div.compose.async.PreparedExpressionPlan
import com.yandex.div.compose.createExpressionResolver
import com.yandex.div.runtime.expression.evaluate
import com.yandex.div.test.model.expression
import java.util.Locale
import java.util.TimeZone
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull

class PreparedExpressionFormattingTest : ComposeTestBase() {
    private val resolver = createExpressionResolver()

    @Test
    fun `local date formatting uses the current timezone after preparation`() {
        val original = TimeZone.getDefault()
        try {
            TimeZone.setDefault(TimeZone.getTimeZone("UTC"))
            val raw = "@{formatDateAsLocalWithLocale(parseUnixTime(0), 'HH:mm', 'en-US')}"
            prepare(raw)

            TimeZone.setDefault(TimeZone.getTimeZone("Asia/Tokyo"))

            assertEquals("09:00", expression(raw).evaluate(resolver))
        } finally {
            TimeZone.setDefault(original)
        }
    }

    @Test
    fun `number formatting without a locale uses the current locale after preparation`() {
        val original = Locale.getDefault()
        try {
            Locale.setDefault(Locale.forLanguageTag("ru-RU"))
            val raw = "@{decimalFormat(1234.5, '#,##0.00')}"
            prepare(raw)

            Locale.setDefault(Locale.US)

            assertEquals("1,234.50", expression(raw).evaluate(resolver))
        } finally {
            Locale.setDefault(original)
        }
    }

    private fun prepare(raw: String) {
        val plan = assertNotNull(PreparedExpressionPlan.create(raw))
        val prepared = plan.evaluate(emptyMap()) ?: return
        resolver.installPreparedExpressions(
            resolver.expressionPreparationGeneration,
            listOf(prepared),
        )
    }
}
