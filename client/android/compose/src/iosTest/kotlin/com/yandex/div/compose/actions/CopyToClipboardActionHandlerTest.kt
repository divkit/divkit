package com.yandex.div.compose.actions

import com.yandex.div.compose.TestReporter
import com.yandex.div.compose.createExpressionResolver
import com.yandex.div.compose.system.ClipboardManager
import com.yandex.div.core.type.Url
import com.yandex.div.model.DivActionTyped
import com.yandex.div.test.model.constant
import com.yandex.div.test.model.copyTextToClipboardAction
import com.yandex.div.test.model.copyUrlToClipboardAction
import platform.UIKit.UIPasteboard
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNull

/**
 * The general pasteboard needs the pasteboard server, which a standalone simulator test process
 * cannot reach, so the tests write to a pasteboard of the same class that lives in the process.
 */
class CopyToClipboardActionHandlerTest {
    private val reporter = TestReporter()
    private val expressionResolver = createExpressionResolver(reporter = reporter)
    private val context = DivActionHandlingContext(
        cardId = "test",
        expressionResolver = expressionResolver,
        variableSource = expressionResolver.variableSource,
        locatorFactory = { _, _, _ -> error("Unexpected block lookup") },
        reporter = reporter,
    )

    private val pasteboard = UIPasteboard.pasteboardWithUniqueName()
    private val handler = CopyToClipboardActionHandler(ClipboardManager(reporter, pasteboard))

    @AfterTest
    fun tearDown() {
        UIPasteboard.removePasteboardWithName(pasteboard.name)
    }

    @Test
    fun `text is copied as a string`() {
        handle(copyTextToClipboardAction("Copied string"))

        assertEquals("Copied string", pasteboard.string)
        assertFalse(pasteboard.hasURLs)
    }

    @Test
    fun `url is copied as a URL and as the string from the card`() {
        handle(copyUrlToClipboardAction(constant(Url.createUnchecked("https://example.com/a b"))))

        assertEquals("https://example.com/a%20b", pasteboard.URL?.absoluteString)
        assertEquals("https://example.com/a b", pasteboard.string)
        assertEquals(1, pasteboard.numberOfItems)
    }

    @Test
    fun `url that NSURL cannot represent is copied as a text and reported`() {
        reporter.failOnError = false

        handle(copyUrlToClipboardAction(constant(Url.createUnchecked("ht tp://example.com"))))

        assertEquals("ht tp://example.com", pasteboard.string)
        assertNull(pasteboard.URL)
        assertEquals(
            listOf("Failed to copy 'ht tp://example.com' as a URL, it is copied as a text"),
            reporter.errors
        )
    }

    private fun handle(action: DivActionTyped) {
        handler.handle(context, assertIs<DivActionTyped.CopyToClipboard>(action).value)
    }
}
