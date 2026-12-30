package com.yandex.div.compose.patch

import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.v2.runComposeUiTest
import com.yandex.div.compose.TestExternalActionHandler
import com.yandex.div.compose.actionData
import com.yandex.div.compose.actions.ActionHandlerTestBase
import com.yandex.div.compose.actions.DivActionSource
import com.yandex.div.compose.createDivContext
import com.yandex.div.compose.divConfiguration
import com.yandex.div.compose.getViewContext
import com.yandex.div.compose.internal.DivDebugConfiguration
import com.yandex.div.compose.setDivContent
import com.yandex.div.compose.utils.TestNetworkClient
import com.yandex.div.model.DivAction
import com.yandex.div.model.DivDownloadCallbacks
import com.yandex.div.test.model.action
import com.yandex.div.test.model.container
import com.yandex.div.test.model.data
import com.yandex.div.test.model.downloadAction
import com.yandex.div.test.model.text
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runCurrent
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

@OptIn(ExperimentalTestApi::class, ExperimentalCoroutinesApi::class)
class DownloadActionHandlerTest : ActionHandlerTestBase() {
    private val networkClient = TestNetworkClient()
    private val testScope = TestScope()
    private val externalActionHandler = TestExternalActionHandler()

    private val divContext = createDivContext(
        configuration = divConfiguration {
            actionHandler = externalActionHandler
            networkClient = this@DownloadActionHandlerTest.networkClient
            reporter = this@DownloadActionHandlerTest.reporter
        },
        debugConfiguration = DivDebugConfiguration(
            coroutineScope = testScope,
            ioDispatcher = StandardTestDispatcher(testScope.testScheduler),
        ),
    )
    private val card = data(
        container(
            items = listOf(
                text(id = "target", text = "Remove"),
                text(id = "sibling", text = "Keep"),
            )
        )
    )

    override val root = divContext.getViewContext(card).rootLocalComponent

    @Test
    fun `div-action sends request and executes onSuccessActions`() = runComposeUiTest {
        startDownload(
            action(
                url = "div-action://download?url=https%3A%2F%2Fexample.test%2Fpatch%3Fid%3D1%26version%3D2",
                downloadCallbacks = DivDownloadCallbacks(
                    onSuccessActions = listOf(action(id = "legacy-success")),
                )
            )
        )

        completeDownload()

        assertEquals(
            "https://example.test/patch?id=1&version=2",
            networkClient.requests.single().url
        )

        assertEquals(
            listOf(actionData(id = "legacy-success", source = DivActionSource.PATCH)),
            externalActionHandler.handledActions
        )
    }

    @Test
    fun `typed action sends request and executes onSuccessActions`() = runComposeUiTest {
        startDownload(
            action(
                typed = downloadAction(
                    url = "https://example.test/patch",
                    onSuccessActions = listOf(action(id = "success")),
                ),
            )
        )

        completeDownload()

        assertEquals("https://example.test/patch", networkClient.requests.single().url)

        assertEquals(
            listOf(actionData(id = "success", source = DivActionSource.PATCH)),
            externalActionHandler.handledActions
        )
    }

    @Test
    fun `typed action executes onFailActions after the request failure`() = runComposeUiTest {
        reporter.failOnError = false

        startDownload(
            action(
                typed = downloadAction(
                    url = "https://example.test/patch",
                    onFailActions = listOf(action(id = "failure")),
                ),
            )
        )

        networkClient.response.completeExceptionally(Exception("Download failed"))
        testScope.runCurrent()

        onNodeWithTag("target").assertExists()
        assertEquals("Download failed", reporter.lastError)

        assertEquals(
            listOf(actionData(id = "failure", source = DivActionSource.PATCH)),
            externalActionHandler.handledActions
        )
    }

    @Test
    fun `typed action does not execute legacy downloadCallbacks`() = runComposeUiTest {
        startDownload(
            action(
                typed = downloadAction(url = "https://example.test/patch"),
                downloadCallbacks = DivDownloadCallbacks(
                    onSuccessActions = listOf(action(id = "legacy-success")),
                ),
            )
        )

        completeDownload()

        assertTrue(externalActionHandler.handledActions.isEmpty())
    }

    private fun ComposeUiTest.startDownload(action: DivAction) {
        setDivContent(divContext, card)
        onNodeWithTag("target").assertExists()
        runOnIdle { handle(action) }
        testScope.runCurrent()
        assertTrue(externalActionHandler.handledActions.isEmpty())
    }

    private fun ComposeUiTest.completeDownload() {
        networkClient.completeResponse(body = """{"patch":{"changes":[{"id":"target"}]}}""")
        testScope.runCurrent()
        waitForIdle()
        onNodeWithTag("target").assertDoesNotExist()
    }
}
