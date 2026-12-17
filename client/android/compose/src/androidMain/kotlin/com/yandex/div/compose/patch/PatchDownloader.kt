package com.yandex.div.compose.patch

import android.net.Uri
import com.yandex.div.compose.DivReporter
import com.yandex.div.compose.context.DivViewCoroutineScopeProvider
import com.yandex.div.compose.di.DivViewScope
import com.yandex.div.compose.di.Names
import com.yandex.div.core.json.JsonObject
import com.yandex.div.core.network.DivNetworkClient
import com.yandex.div.core.network.DivNetworkRequest
import com.yandex.div.core.network.readBytes
import com.yandex.div.model.DivPatch
import com.yandex.div.parser.json.DivKitJsonParser
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.Named
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@DivViewScope
@Inject
internal class PatchDownloader(
    private val coroutineScopeProvider: DivViewCoroutineScopeProvider,
    @param:Named(Names.IO_DISPATCHER)
    private val ioDispatcher: CoroutineDispatcher,
    private val networkClient: DivNetworkClient,
    private val patchCoordinator: DivPatchCoordinator,
    private val reporter: DivReporter,
) {

    @Suppress("TooGenericExceptionCaught")
    fun download(url: Uri, onSuccess: () -> Unit, onFail: () -> Unit) {
        coroutineScopeProvider.get()?.launch {
            val patch = try {
                downloadPatch(url)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                reporter.reportError(e)
                onFail()
                return@launch
            }
            patchCoordinator.applyPatch(patch, onSuccess)
        }
    }

    private suspend fun downloadPatch(url: Uri): DivPatch = withContext(ioDispatcher) {
        val request = DivNetworkRequest.Builder(url.toString()).build()
        networkClient.execute(request).use { response ->
            if (!response.isSuccessful) {
                error("Patch request failed: HTTP ${response.code}")
            }

            val body = response.body ?: error("Empty patch response")
            val json = JsonObject(body.readBytes().decodeToString())
            val parser = DivKitJsonParser.Builder().logger { reporter.reportError(it) }.build()
            json.optObject("templates")?.let(parser::retainTemplates)
            parser.deserializePatch(json.getObject("patch"))
        }
    }
}
