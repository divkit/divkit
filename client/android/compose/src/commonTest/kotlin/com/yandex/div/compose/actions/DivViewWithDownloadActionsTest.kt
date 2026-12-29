package com.yandex.div.compose.actions

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.v2.runComposeUiTest
import com.yandex.div.compose.ComposeTestBase
import com.yandex.div.compose.DivView
import com.yandex.div.compose.LocalDivContext
import com.yandex.div.compose.TestExternalActionHandler
import com.yandex.div.compose.TestReporter
import com.yandex.div.compose.actionData
import com.yandex.div.compose.createDivContext
import com.yandex.div.compose.divConfiguration
import com.yandex.div.compose.internal.DivDebugConfiguration
import com.yandex.div.compose.utils.TestNetworkClient
import com.yandex.div.model.DivData
import com.yandex.div.test.model.action
import com.yandex.div.test.model.container
import com.yandex.div.test.model.data
import com.yandex.div.test.model.downloadAction
import com.yandex.div.test.model.text
import com.yandex.div.test.model.trigger
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runCurrent
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

@OptIn(ExperimentalTestApi::class, ExperimentalCoroutinesApi::class)
class DivViewWithDownloadActionsTest : ComposeTestBase() {
    private val actionHandler = TestExternalActionHandler()
    private val isVisible = mutableStateOf(true)
    private val networkClient = TestNetworkClient()
    private val testScope = TestScope()

    private val divContext = createDivContext(
        configuration = divConfiguration {
            actionHandler = this@DivViewWithDownloadActionsTest.actionHandler
            networkClient = this@DivViewWithDownloadActionsTest.networkClient
            reporter = TestReporter()
        },
        debugConfiguration = DivDebugConfiguration(
            coroutineScope = testScope,
            ioDispatcher = StandardTestDispatcher(testScope.testScheduler),
        ),
    )

    private val downloadAction = action(
        typed = downloadAction(
            url = "https://example.test/patch",
            onSuccessActions = listOf(action(id = "success")),
            onFailActions = listOf(action(id = "failure")),
        )
    )

    private val card = data(
        container(
            items = listOf(
                text(id = "target", text = "Before"),
                text(id = "download", text = "Download", action = downloadAction),
            )
        )
    )

    @Test
    fun `leaving composition cancels download without applying patch or invoking callbacks`() = runComposeUiTest {
        setCardContent(card)

        startDownload()
        hideCard()
        completeDownload()
        showCard()

        onNodeWithTag("target").assertTextEquals("Before")
        assertTrue(actionHandler.handledActions.isEmpty())
    }

    @Test
    fun `download works after the same card returns to composition`() = runComposeUiTest {
        setCardContent(card)

        startDownload()
        hideCard()
        showCard()
        startDownload()

        assertEquals(2, networkClient.requests.size)

        completeDownload()

        assertPatchApplied()
    }

    @Test
    fun `initially true trigger downloads and applies patch`() = runComposeUiTest {
        setCardContent(
            data(
                text(id = "target", text = "Before"),
                triggers = listOf(trigger(action = downloadAction, condition = "@{true}")),
            )
        )
        testScope.runCurrent()

        assertEquals(1, networkClient.requests.size)

        completeDownload()

        assertPatchApplied()
    }

    private fun ComposeUiTest.assertPatchApplied() {
        assertEquals(
            listOf(actionData(id = "success", source = DivActionSource.PATCH)),
            actionHandler.handledActions
        )

        onNodeWithTag("target").assertTextEquals("After")
    }

    private fun ComposeUiTest.setCardContent(data: DivData) {
        setContent {
            CompositionLocalProvider(LocalDivContext provides divContext) {
                if (isVisible.value) {
                    DivView(data)
                }
            }
        }
    }

    private fun ComposeUiTest.hideCard() {
        runOnIdle { isVisible.value = false }
        waitForIdle()
    }

    private fun ComposeUiTest.showCard() {
        runOnIdle { isVisible.value = true }
        waitForIdle()
    }

    private fun ComposeUiTest.startDownload() {
        onNodeWithTag("download").performClick()
        testScope.runCurrent()
    }

    private fun ComposeUiTest.completeDownload() {
        networkClient.completeResponse(
            body = """
            {
              "patch": {
                "changes": [
                  {
                    "id": "target",
                    "items": [{"type": "text", "id": "target", "text": "After"}]
                  }
                ]
              }
            }
            """
        )
        testScope.runCurrent()
        waitForIdle()
    }
}
