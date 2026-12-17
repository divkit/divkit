package com.yandex.div.compose.patch

import androidx.core.net.toUri
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.yandex.div.compose.TestReporter
import com.yandex.div.compose.utils.TestNetworkClient
import com.yandex.div.core.network.DivNetworkClient
import com.yandex.div.core.network.DivNetworkResponse
import com.yandex.div.core.network.DivNetworkResponseBody
import com.yandex.div.model.DivPatch
import com.yandex.div.parser.json.DivKitJsonParser
import com.yandex.div.test.model.change
import com.yandex.div.test.model.text
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.cancel
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runCurrent
import org.junit.runner.RunWith
import org.mockito.kotlin.any
import org.mockito.kotlin.argumentCaptor
import org.mockito.kotlin.doReturn
import org.mockito.kotlin.mock
import org.mockito.kotlin.verify
import org.mockito.kotlin.whenever
import kotlin.test.Test
import kotlin.test.assertContains
import kotlin.test.assertEquals
import kotlin.test.assertTrue

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(AndroidJUnit4::class)
class PatchDownloaderTest {
    private val url = "https://example.test/patch?id=1&version=2".toUri()
    private val scope = TestScope()
    private val patchCoordinator = mock<DivPatchCoordinator>()
    private val reporter = TestReporter()

    private val responseBody = DivNetworkResponseBody.fromBytes(
        """{"patch":{"changes":[{"id":"target"}]}}""".toByteArray()
    )

    private val response = mock<DivNetworkResponse> {
        on { isSuccessful } doReturn true
        on { body } doReturn responseBody
    }

    private val client = TestNetworkClient().also { it.response.complete(response) }

    @Test
    fun `download() sends GET to the requested url`() {
        download()

        val request = client.requests.single()
        assertEquals(url.toString(), request.url)
        assertEquals("GET", request.method)
    }

    @Test
    fun `download() closes response after successful download`() {
        download()

        verify(response).close()
    }

    @Test
    fun `download() applies parsed patch without templates`() {
        download()

        assertAppliedPatch(DivPatch(changes = listOf(change(id = "target"))))
    }

    @Test
    fun `download() applies parsed patch with templates`() {
        mockResponse(
            """
            {
              "templates":{"title":{"type":"text","text":"Updated"}},
              "patch":{"changes":[{"id":"target","items":[{"type":"title"}]}]}
            }
            """
        )

        download()

        val expectedPatch = DivPatch(
            changes = listOf(change(id = "target", items = listOf(text(text = "Updated"))))
        )
        assertAppliedPatch(expectedPatch)
    }

    @Test
    fun `download() reports failed HTTP request`() {
        reporter.failOnError = false
        whenever(response.isSuccessful) doReturn false
        whenever(response.code) doReturn 404

        download()

        assertEquals("Patch request failed: HTTP 404", reporter.errors.single())
        verify(response).close()
    }

    @Test
    fun `download() reports empty response`() {
        reporter.failOnError = false
        whenever(response.body) doReturn null

        download()

        assertEquals("Empty patch response", reporter.errors.single())
        verify(response).close()
    }

    @Test
    fun `download() reports invalid json`() {
        reporter.failOnError = false
        mockResponse("invalid")

        download()

        assertContains(reporter.errors.single(), "Expected JSON object")
        verify(response).close()
    }

    @Test
    fun `cancelling view scope cancels network request`() {
        var cancelled = false
        download {
            try {
                awaitCancellation()
            } finally {
                cancelled = true
            }
        }

        scope.cancel()
        scope.runCurrent()

        assertTrue(cancelled)
    }

    private fun download(networkClient: DivNetworkClient = client) {
        val downloader = PatchDownloader(
            coroutineScopeProvider = mock { on { get() } doReturn scope },
            ioDispatcher = StandardTestDispatcher(scope.testScheduler),
            networkClient = networkClient,
            patchCoordinator = patchCoordinator,
            reporter = reporter,
        )
        downloader.download(url, onSuccess = {}, onFail = {})
        scope.runCurrent()
    }

    private fun assertAppliedPatch(expected: DivPatch) {
        val patch = argumentCaptor<DivPatch>()
        verify(patchCoordinator).applyPatch(patch.capture(), any())
        val parser = DivKitJsonParser.Builder().build()
        assertEquals(
            parser.serializePatch(expected).asKtxJsonObject(),
            parser.serializePatch(patch.firstValue).asKtxJsonObject(),
        )
    }

    private fun mockResponse(json: String) {
        whenever(response.body) doReturn DivNetworkResponseBody.fromBytes(json.toByteArray())
    }
}
