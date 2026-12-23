package com.yandex.div.compose.system

import com.yandex.div.compose.DivReporter
import com.yandex.div.compose.di.DivContextScope
import com.yandex.div.core.type.Url
import dev.zacsweers.metro.Inject
import platform.Foundation.NSURL
import platform.UIKit.UIPasteboard
import platform.UniformTypeIdentifiers.UTTypeURL
import platform.UniformTypeIdentifiers.UTTypeUTF8PlainText

/**
 * Copies to the system pasteboard, which is shared with other apps.
 */
@DivContextScope
internal actual class ClipboardManager(
    private val reporter: DivReporter,
    private val pasteboard: UIPasteboard,
) {

    @Inject
    constructor(reporter: DivReporter) : this(reporter, UIPasteboard.generalPasteboard)

    actual fun putText(text: String) {
        pasteboard.string = text
    }

    /**
     * Writes one item that is both a URL and a text, so an app asking for a URL gets one and
     * a text field pastes the string from the card. The text is written explicitly because
     * `NSURL` re-encodes the string: the text made from it by `UIPasteboard.URL` has an
     * internationalized host in Punycode and other characters percent-encoded.
     *
     * A string that `NSURL` cannot represent is still copied, as text only: the user asked to
     * copy it, and keeping the previous pasteboard content would paste something unrelated.
     */
    actual fun putUrl(url: Url) {
        val urlString = url.toString()
        val nsUrl = NSURL.URLWithString(urlString)
        if (nsUrl == null) {
            reporter.reportError("Failed to copy '$urlString' as a URL, it is copied as a text")
            putText(urlString)
            return
        }
        pasteboard.setItems(
            listOf(
                mapOf(
                    UTTypeURL.identifier to nsUrl,
                    UTTypeUTF8PlainText.identifier to urlString,
                )
            )
        )
    }
}
