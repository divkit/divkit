package com.yandex.div.compose.images

import androidx.compose.foundation.Image
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.v2.runComposeUiTest
import coil3.ColorImage
import coil3.ComponentRegistry
import coil3.asImage
import coil3.compose.AsyncImagePainter
import coil3.network.HttpException
import coil3.network.NetworkResponse
import coil3.request.ErrorResult
import coil3.request.ImageRequest
import coil3.request.ImageResult
import coil3.request.SuccessResult
import coil3.toBitmap
import com.yandex.div.compose.ComposeTestBase
import com.yandex.div.compose.createLocalComponent
import com.yandex.div.compose.di.DivLocalComponent
import com.yandex.div.compose.di.LocalComponent
import com.yandex.div.compose.network.NetworkRetryScheduler
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlin.concurrent.Volatile
import kotlin.concurrent.atomics.AtomicInt
import kotlin.concurrent.atomics.ExperimentalAtomicApi
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals

internal expect class TestImageNetwork(scope: CoroutineScope) {
    val retryScheduler: NetworkRetryScheduler
    fun triggerNetworkAvailable()
    fun unknownHostError(): Throwable
}

@OptIn(ExperimentalTestApi::class, ExperimentalAtomicApi::class)
class ImageNetworkRestorationTest : ComposeTestBase() {

    private val attempts = AtomicInt(0)
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val network = TestImageNetwork(scope)

    @Volatile
    private var nextResult: (ImageRequest) -> ImageResult = { networkErrorResult(it) }

    private var loadingGate: CompletableDeferred<Unit>? = null

    private val imageLoaderConfiguration = object : ImageLoaderConfiguration {
        override val reportErrors = false

        override fun applyComponents(builder: ComponentRegistry.Builder) {
            builder.add { chain ->
                attempts.fetchAndAdd(1)
                loadingGate?.await()
                nextResult(chain.request)
            }
        }
    }

    private val root = createLocalComponent {
        imageLoaderConfiguration = this@ImageNetworkRestorationTest.imageLoaderConfiguration
    }
    private val localComponent = object : DivLocalComponent by root {
        override val networkRetryScheduler = network.retryScheduler
    }

    @AfterTest
    fun tearDown() {
        scope.cancel()
    }

    @Test
    fun `restarts on an unresolved host`() = expectRestart {
        networkErrorResult(it)
    }

    @Test
    fun `restarts on HTTP error result`() = expectRestart {
        ErrorResult(
            image = null,
            request = it,
            throwable = HttpException(NetworkResponse()),
        )
    }

    @Test
    fun `does not restart on non-network error`() = expectNoRestart {
        ErrorResult(
            image = null,
            request = it,
            throwable = IllegalStateException("decoding failed"),
        )
    }

    @Test
    fun `does not restart when painter is in success state`() = runComposeUiTest {
        nextResult = ::successResult
        setPainterContent { rememberObservedPainter() }
        waitForIdle()
        assertEquals(1, attempts.load())

        network.triggerNetworkAvailable()
        waitForIdle()

        assertEquals(1, attempts.load())
    }

    @Test
    fun `restarts on every network event while still in network error`() = runComposeUiTest {
        setPainterContent { rememberObservedPainter() }
        waitForIdle()

        network.triggerNetworkAvailable()
        waitForIdle()
        network.triggerNetworkAvailable()
        waitForIdle()

        assertEquals(3, attempts.load())
    }

    @Test
    fun `stops observing when painter leaves composition`() = runComposeUiTest {
        val visible = mutableStateOf(true)
        setPainterContent {
            if (visible.value) rememberObservedPainter()
        }
        waitForIdle()
        val attemptsBefore = attempts.load()

        visible.value = false
        waitForIdle()
        network.triggerNetworkAvailable()
        waitForIdle()

        assertEquals(attemptsBefore, attempts.load())
    }

    @Test
    fun `does not restart an in-flight retry on another network event`() = runComposeUiTest {
        setPainterContent { rememberObservedPainter() }
        waitForIdle()
        loadingGate = CompletableDeferred()
        network.triggerNetworkAvailable()
        waitForIdle()

        network.triggerNetworkAvailable()
        waitForIdle()

        assertEquals(2, attempts.load())
    }

    @Test
    fun `does not restart after retry succeeds`() = runComposeUiTest {
        setPainterContent { rememberObservedPainter() }
        waitForIdle()
        nextResult = ::successResult
        network.triggerNetworkAvailable()
        waitForIdle()

        network.triggerNetworkAvailable()
        waitForIdle()

        assertEquals(2, attempts.load())
    }

    @Test
    fun `does not restart a new loading model because the old model failed`() = runComposeUiTest {
        val model = mutableStateOf("https://example/old")
        setPainterContent { rememberObservedPainter(model.value) }
        waitForIdle()
        loadingGate = CompletableDeferred()
        model.value = "https://example/new"
        waitForIdle()

        network.triggerNetworkAvailable()
        waitForIdle()

        assertEquals(2, attempts.load())
    }

    @Test
    fun `retries a new model after it fails`() = runComposeUiTest {
        val model = mutableStateOf("https://example/old")
        setPainterContent { rememberObservedPainter(model.value) }
        waitForIdle()
        model.value = "https://example/new"
        waitForIdle()
        val retriedModels = mutableListOf<String>()
        nextResult = { request ->
            retriedModels.add(request.data.toString())
            networkErrorResult(request)
        }

        network.triggerNetworkAvailable()
        waitForIdle()

        assertEquals(listOf("https://example/new"), retriedModels)
    }

    @Test
    fun `forwards retry state to the current state listener after recomposition`() = runComposeUiTest {
        val received = mutableListOf<String>()
        val listener = mutableStateOf("old")
        setPainterContent {
            val name = listener.value
            rememberObservedPainter(onState = { state ->
                if (state is AsyncImagePainter.State.Success) received.add(name)
            })
        }
        waitForIdle()
        listener.value = "new"
        waitForIdle()
        nextResult = ::successResult

        network.triggerNetworkAvailable()
        waitForIdle()

        assertEquals(listOf("new"), received)
    }

    @Test
    fun `retries every failed painter sharing one controller`() = runComposeUiTest {
        val retriedModels = mutableListOf<String>()
        setPainterContent {
            rememberObservedPainter("https://example/first")
            rememberObservedPainter("https://example/second")
        }
        waitForIdle()
        nextResult = { request ->
            retriedModels.add(request.data.toString())
            networkErrorResult(request)
        }

        network.triggerNetworkAvailable()
        waitForIdle()

        assertEquals(listOf("https://example/first", "https://example/second"), retriedModels.sorted())
    }

    private fun expectRestart(error: (ImageRequest) -> ErrorResult) = runComposeUiTest {
        nextResult = error
        setPainterContent { rememberObservedPainter() }
        waitForIdle()
        assertEquals(1, attempts.load())

        network.triggerNetworkAvailable()
        waitForIdle()

        assertEquals(2, attempts.load())
    }

    private fun expectNoRestart(error: (ImageRequest) -> ErrorResult) = runComposeUiTest {
        nextResult = error
        setPainterContent { rememberObservedPainter() }
        waitForIdle()
        assertEquals(1, attempts.load())

        network.triggerNetworkAvailable()
        waitForIdle()

        assertEquals(1, attempts.load())
    }

    @Composable
    private fun rememberObservedPainter(
        model: String = "https://example/img",
        onState: ((AsyncImagePainter.State) -> Unit)? = null,
    ): AsyncImagePainter {
        val painter = rememberNetworkRestoringImagePainter(
            model = model,
            onState = onState,
        )
        Image(painter = painter, contentDescription = null)
        return painter
    }

    private fun ComposeUiTest.setPainterContent(content: @Composable () -> Unit) {
        setContent {
            CompositionLocalProvider(LocalComponent provides localComponent, content = content)
        }
    }

    private fun successResult(request: ImageRequest): SuccessResult {
        return SuccessResult(
            image = ColorImage(color = 0, width = 1, height = 1).toBitmap().asImage(),
            request = request,
        )
    }

    private fun networkErrorResult(request: ImageRequest): ErrorResult {
        return ErrorResult(
            image = null,
            request = request,
            throwable = network.unknownHostError(),
        )
    }
}
