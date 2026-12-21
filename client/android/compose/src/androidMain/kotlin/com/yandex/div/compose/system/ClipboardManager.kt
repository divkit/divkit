package com.yandex.div.compose.system

import android.content.ClipData
import android.content.ClipDescription
import android.content.ClipboardManager
import android.content.Context
import androidx.core.content.getSystemService
import com.yandex.div.compose.DivReporter
import com.yandex.div.compose.di.DivContextScope
import com.yandex.div.core.type.Url
import com.yandex.div.core.type.toAndroidUri
import dev.zacsweers.metro.Inject

@DivContextScope
@Inject
internal actual class ClipboardManager(
    private val context: Context,
    private val reporter: DivReporter,
) {
    private val clipboard by lazy {
        val clipboard = context.getSystemService<ClipboardManager>()
        if (clipboard == null) {
            reporter.reportError("Failed to access clipboard manager")
            return@lazy null
        }
        return@lazy clipboard
    }

    actual fun putText(text: String) {
        clipboard?.setPrimaryClip(
            ClipData(
                "Copied text",
                arrayOf(ClipDescription.MIMETYPE_TEXT_PLAIN),
                ClipData.Item(text)
            )
        )
    }

    actual fun putUrl(url: Url) {
        val uri = url.toAndroidUri()
        clipboard?.setPrimaryClip(
            ClipData(
                "Copied url",
                arrayOf(
                    ClipDescription.MIMETYPE_TEXT_URILIST,
                    ClipDescription.MIMETYPE_TEXT_PLAIN,
                ),
                ClipData.Item(uri.toString(), null, uri)
            )
        )
    }
}
