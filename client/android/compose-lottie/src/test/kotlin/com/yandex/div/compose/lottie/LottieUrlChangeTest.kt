package com.yandex.div.compose.lottie

import android.content.Context
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.test.core.app.ApplicationProvider
import com.airbnb.lottie.LottieComposition
import com.airbnb.lottie.LottieCompositionFactory
import com.airbnb.lottie.LottieResult
import com.yandex.div.compose.DivConfiguration
import com.yandex.div.compose.DivContext
import com.yandex.div.compose.DivReporter
import com.yandex.div.compose.DivView
import com.yandex.div.core.json.JsonObject
import com.yandex.div.lottie.DivLottieResourceLoader
import com.yandex.div.model.Div
import com.yandex.div.model.DivExtension
import com.yandex.div.model.DivImage
import com.yandex.div.test.model.data
import com.yandex.div.test.model.jsonObject
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.test.runTest
import org.junit.Rule
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

@RunWith(RobolectricTestRunner::class)
class LottieUrlChangeTest {

    @get:Rule
    val rule = createComposeRule()

    @Test
    fun `pending URL does not inherit previous load error`() {
        // Arrange: the first URL fails; the second load remains pending.
        val errors = mutableListOf<String>()
        val loader = PendingSecondLoader()
        val currentData = mutableStateOf(lottieData(FIRST_URL))
        val configuration = configuration(loader, errors)
        rule.setContent {
            val baseContext = LocalContext.current
            val context = remember(baseContext) { DivContext(baseContext, configuration) }
            CompositionLocalProvider(LocalContext provides context) { DivView(currentData.value) }
        }
        rule.waitUntil { errors.isNotEmpty() }
        assertEquals(
            listOf("Failed to load Lottie composition from $FIRST_URL: first failed"),
            errors
        )

        // Act: replace the failed URL with a pending one at the same UI position.
        rule.runOnIdle { currentData.value = lottieData(SECOND_URL) }
        rule.waitForIdle()
        rule.waitUntil(timeoutMillis = 5_000) { loader.secondStarted.isCompleted }
        rule.waitForIdle()

        // Assert: only the first URL's own error was reported.
        assertEquals(listOf("Failed to load Lottie composition from $FIRST_URL: first failed"), errors)
    }

    @Test
    fun `failed URL is reported once across recomposition`() {
        val errors = mutableListOf<String>()
        val loader = RecordingLoader { LottieResult(IllegalStateException("load failed")) }
        val currentData = mutableStateOf(lottieData(FIRST_URL, isPlaying = true))
        val configuration = configuration(loader, errors)
        rule.setContent {
            val baseContext = LocalContext.current
            val context = remember(baseContext) { DivContext(baseContext, configuration) }
            CompositionLocalProvider(LocalContext provides context) { DivView(currentData.value) }
        }
        rule.waitUntil { errors.size == 1 }

        rule.runOnIdle { currentData.value = lottieData(FIRST_URL, isPlaying = false) }
        rule.waitForIdle()

        assertEquals(
            listOf("Failed to load Lottie composition from $FIRST_URL: load failed"),
            errors,
        )
    }

    @Test
    fun `preload warms handler cache for bind`() = runTest {
        val loader = RecordingLoader { LottieResult(composition()) }
        val configuration = configuration(loader, mutableListOf())
        val baseContext = ApplicationProvider.getApplicationContext<Context>()
        val context = DivContext(baseContext, configuration)
        val data = lottieData(FIRST_URL)

        assertTrue(context.preload(data).isSuccessful)
        assertEquals(listOf(FIRST_URL), loader.loadedUrls)

        rule.setContent {
            CompositionLocalProvider(LocalContext provides context) { DivView(data) }
        }
        rule.waitForIdle()

        assertEquals(listOf(FIRST_URL), loader.loadedUrls)
    }

    @Test
    fun `preload returns false and reports resource loader failure`() = runTest {
        val errors = mutableListOf<String>()
        val loader = RecordingLoader { LottieResult(IllegalStateException("load failed")) }
        val configuration = configuration(loader, errors)
        val baseContext = ApplicationProvider.getApplicationContext<Context>()
        val context = DivContext(baseContext, configuration)

        assertFalse(context.preload(lottieData(FIRST_URL)).isSuccessful)
        assertEquals(
            listOf("Failed to load Lottie composition from $FIRST_URL: load failed"),
            errors,
        )
    }

    @Test
    fun `preload returns true for inline json without loading a URL`() = runTest {
        val loader = RecordingLoader { LottieResult(composition()) }
        val configuration = configuration(loader, mutableListOf())
        val baseContext = ApplicationProvider.getApplicationContext<Context>()
        val context = DivContext(baseContext, configuration)

        val result = context.preload(
            lottieData(jsonObject("lottie_json" to JsonObject(MINIMAL_LOTTIE)))
        )

        assertTrue(result.isSuccessful)
        assertTrue(loader.loadedUrls.isEmpty())
    }

    @Test
    fun `preload returns false for missing or malformed params`() = runTest {
        val loader = RecordingLoader { LottieResult(composition()) }
        val configuration = configuration(loader, mutableListOf())
        val baseContext = ApplicationProvider.getApplicationContext<Context>()
        val context = DivContext(baseContext, configuration)

        assertFalse(context.preload(lottieData(null)).isSuccessful)
        assertFalse(
            context.preload(
                lottieData(jsonObject("lottie_json" to "not an object"))
            ).isSuccessful,
        )
        assertTrue(loader.loadedUrls.isEmpty())
    }

}

private fun configuration(
    loader: DivLottieResourceLoader,
    errors: MutableList<String>,
): DivConfiguration {
    return DivConfiguration(
        extensionHandlers = mapOf("lottie" to LottieExtensionHandler(loader)),
        reporter = object : DivReporter() {
            override fun reportError(message: String) {
                errors += message
            }
        },
    )
}

private fun lottieData(url: String, isPlaying: Boolean? = null) = lottieData(
    JsonObject {
        put("lottie_url", url)
        isPlaying?.let { put("is_playing", it) }
    },
)

private fun lottieData(params: JsonObject?) = data(
    Div.Image(DivImage(
        extensions = listOf(DivExtension(
            id = "lottie",
            params = params,
        )),
    )),
)

private class RecordingLoader(
    private val result: suspend (String) -> LottieResult<LottieComposition>,
) : DivLottieResourceLoader {
    val loadedUrls = mutableListOf<String>()

    override fun canLoad(url: String): Boolean = true

    override suspend fun load(url: String): LottieResult<LottieComposition> {
        loadedUrls += url
        return result(url)
    }
}

private class PendingSecondLoader : DivLottieResourceLoader {
    val secondStarted = CompletableDeferred<Unit>()
    private val pending = CompletableDeferred<LottieResult<LottieComposition>>()

    override fun canLoad(url: String): Boolean = true

    override suspend fun load(url: String): LottieResult<LottieComposition> {
        if (url == FIRST_URL) return LottieResult(IllegalStateException("first failed"))
        secondStarted.complete(Unit)
        return pending.await()
    }
}

private const val FIRST_URL = "custom://first"
private const val SECOND_URL = "custom://second"
private const val MINIMAL_LOTTIE = """
{
  "v": "5.5.7",
  "fr": 30,
  "ip": 0,
  "op": 1,
  "w": 1,
  "h": 1,
  "layers": []
}
"""

private fun composition(): LottieComposition {
    return requireNotNull(LottieCompositionFactory.fromJsonStringSync(MINIMAL_LOTTIE, null).value)
}
