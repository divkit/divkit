package com.yandex.divkit.demo.div.editor

import android.content.Context
import android.graphics.Bitmap
import android.util.Base64
import androidx.annotation.AnyThread
import androidx.annotation.WorkerThread
import androidx.core.graphics.scale
import androidx.core.net.toUri
import com.neovisionaries.ws.client.WebSocketException
import com.yandex.div.core.json.JsonObject
import com.yandex.divkit.demo.R
import com.yandex.divkit.demo.div.Div2MetadataBottomSheet
import com.yandex.divkit.demo.div.editor.DivEditorMessageUtils.addExceptions
import com.yandex.divkit.demo.div.editor.DivEditorMessageUtils.addMetadata
import com.yandex.divkit.demo.div.parseDocumentVariables
import com.yandex.divkit.demo.div.parseToDiv2List
import com.yandex.divkit.demo.utils.loadText
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import java.io.ByteArrayOutputStream
import java.io.IOException
import java.net.UnknownHostException
import kotlin.math.roundToInt

private const val TARGET_DENSITY = 1.5f
private const val JPG_COMPRESS_QUALITY = 80
private const val JSON_PARAM = "json"
private const val ERROR_TEXT_PARAM = "text"
private const val WEB_EDITOR_URL = "divview"
const val DEMO_ACTIVITY_COMPONENT_NAME = "com.yandex.divkit.demo.div.Div2ScenarioActivity"

const val DIV_RENDER_TOTAL = "Div.Render.Total"
const val DIV_PARSING_DATA = "Div.Parsing.Data"
const val DIV_PARSING_TEMPLATES = "Div.Parsing.Templates"

class DivEditorPresenter(
    private val context: Context,
    private val coroutineScope: CoroutineScope,
    private val stateKeeper: DivEditorActivityStateKeeper,
    private val divEditorUi: DivEditorUi,
    private val webController: DivEditorWebController,
    private val httpClient: OkHttpClient,
    private val errorLogger: DivEditorParsingErrorLogger,
    private val logger: DivEditorLogger,
    private val deviceKey: String?,
    private val metadataHost: Div2MetadataBottomSheet.MetadataHost,
) {

    init {
        divEditorUi.onDiv2ViewDrawnListener = this::sendUiState
        updateState(stateKeeper.state)
        webController.addMessageListener(MessageType.JSON_MESSAGE, this::receiveDivMessage)
        webController.addMessageListener(MessageType.ERROR, this::receiveErrorMessage)
    }

    /**
     * @return false if not gonna handle [userInput].
     */
    fun subscribe(userInput: String?): Boolean {
        if (userInput.isNullOrBlank() || !userInput.contains(WEB_EDITOR_URL)) {
            return false
        }

        updateState(DivEditorState.LoadingState)
        coroutineScope.launch {
            withContext(Dispatchers.IO) {
                try {
                    webController.connect(userInput)
                    val uuid: String = userInput.toUri().getQueryParameter("uuid")
                        ?: throw IllegalArgumentException("failed to retrieve uuid from $userInput")
                    val listenPayload = JsonObject {
                        put("uuid", uuid)
                        addMetadata(context)
                    }
                    webController.sendMessage(MessageType.LISTEN_MESSAGE, listenPayload)
                } catch (e: IllegalArgumentException) {
                    updateFailedState("Uri $userInput violates RFC 2396.", e)
                } catch (e: IOException) {
                    updateFailedState("Failed to create a socket for uri: $userInput", e)
                } catch (e: WebSocketException) {
                    updateFailedState("Failed to create a socket for uri: $userInput", e)
                } catch (e: UnknownHostException) {
                    val message = "Failed to load data for uri: $userInput\n" +
                        context.getString(R.string.unknown_host_error)
                    updateFailedState(message, e)
                } catch (e: Exception) {
                    updateFailedState("Failed to connect to $userInput", e)
                }
            }
        }
        return true
    }

    fun load(userInput: String): Boolean {
        if (userInput.isBlank()) {
            return false
        }

        val uri = userInput.toUri()
        if (uri.scheme != "http" && uri.scheme != "https") {
            return false
        }

        updateState(DivEditorState.LoadingState)
        coroutineScope.launch {
            withContext(Dispatchers.IO) {
                try {
                    val data = httpClient.loadText(uri.toString())!!
                    parseDivDataList(data)
                } catch (e: UnknownHostException) {
                    val message = "Failed to load data for uri: $userInput\n" +
                        context.getString(R.string.unknown_host_error)
                    updateFailedState(message, e)
                } catch (e: Exception) {
                    updateFailedState("Failed to load data for uri: $userInput", e)
                }
            }
        }
        return true
    }

    fun readAsset(userInput: String): Boolean {
        if (userInput.isBlank()) {
            return false
        }

        val uri = userInput.toUri()
        if (uri.scheme != "asset") {
            return false
        }
        val assetPath = uri.path ?: return false

        updateState(DivEditorState.LoadingState)
        coroutineScope.launch {
            withContext(Dispatchers.IO) {
                try {
                    val stream = context.assets.open(assetPath.trimStart('/'))
                    val data = stream.use {
                        stream.bufferedReader().readText()
                    }
                    parseDivDataList(data)
                } catch (e: Exception) {
                    updateFailedState("Failed to read asset for uri: $userInput", e)
                }
            }
        }
        return true
    }

    @WorkerThread
    private fun receiveDivMessage(message: JsonObject) {
        val json = message.optObject(JSON_PARAM)
        if (json == null) {
            updateFailedState("there's no \"$JSON_PARAM\" field in received message")
            return
        }
        errorLogger.reset()
        parseDivDataList(json)
    }

    @WorkerThread
    fun parseDivDataList(source: String) {
        val json = try {
            JsonObject(source)
        } catch (e: IllegalArgumentException) {
            updateFailedState("Parsing failed, reason: ${e.message}", e)
            return
        }
        parseDivDataList(json)
    }

    @WorkerThread
    private fun parseDivDataList(json: JsonObject) {
        val state = try {
            DivEditorState.DivReceivedState(
                divDataList = json.parseToDiv2List(errorLogger, DEMO_ACTIVITY_COMPONENT_NAME),
                rawDiv = json,
                variables = json.parseDocumentVariables(),
            )
        } catch (e: Exception) {
            errorLogger.logError(e)
            updateFailedState("Parsing failed, reason: ${e.message}")
            return
        }
        updateState(state)
        logger.log("Successfully parsed")
    }

    private fun receiveErrorMessage(message: JsonObject) {
        val errorText = message.optString(
            ERROR_TEXT_PARAM,
            "there's no \"$ERROR_TEXT_PARAM\" field in received error message"
        )
        updateFailedState(errorText)
    }

    private fun sendUiState(bitmap: Bitmap?) {
        if (!webController.isConnected()) {
            return
        }
        coroutineScope.launch {
            withContext(Dispatchers.IO) {
                val encodedImage: String = try {
                    bitmap.toBase64(context)
                } catch (e: Exception) {
                    logger.logError("failed to encode screenshot to base 64", e)
                    ""
                }
                try {
                    val times = metadataHost.renderingTimeMessages
                    val message = JsonObject {
                        addMetadata(context)
                        addExceptions(errorLogger.parsingExceptions())
                        put("device_key", deviceKey)
                        put("screenshot", encodedImage)
                        put("rendering_time", JsonObject {
                            put("div_render_total", times[DIV_RENDER_TOTAL]?.toJsonObject())
                            put("div_parsing_data", times[DIV_PARSING_DATA]?.toJsonObject())
                            put("div_parsing_templates", times[DIV_PARSING_TEMPLATES]?.toJsonObject())
                        })
                    }
                    webController.sendMessage(MessageType.UI_STATE, message)
                } catch (e: Exception) {
                    logger.logError("failed send uiState", e)
                }
            }
        }
    }

    @AnyThread
    private fun updateState(newState: DivEditorState) {
        coroutineScope.launch {
            withContext(Dispatchers.Main) {
                stateKeeper.state = newState
                divEditorUi.updateState(newState)
            }
        }
    }

    @AnyThread
    private fun updateFailedState(message: String, throwable: Throwable? = null) {
        throwable?.printStackTrace()
        val errorMessage = message + (throwable?.let { "\nStacktrace is in logcat" } ?: "")
        val failedState = DivEditorState.FailedState(errorMessage)
        logger.logError(message, throwable)
        updateState(failedState)
    }
}

private fun Bitmap?.toBase64(context: Context): String {
    if (this == null) {
        return ""
    }
    val byteArrayOutputStream = ByteArrayOutputStream()
    val compressed = scaleDown(context)
    compressed.compress(Bitmap.CompressFormat.JPEG, JPG_COMPRESS_QUALITY, byteArrayOutputStream)
    val byteArray: ByteArray = byteArrayOutputStream.toByteArray()
    return Base64.encodeToString(byteArray, Base64.NO_WRAP)
}

fun Bitmap.scaleDown(context: Context): Bitmap {
    val density = context.resources.displayMetrics.density

    val scale = density / TARGET_DENSITY

    return if (scale <= 1f) {
        this
    } else {
        val width = (width / scale).roundToInt()
        val height = (height / scale).roundToInt()
        scale(width, height, filter = true)
    }
}
