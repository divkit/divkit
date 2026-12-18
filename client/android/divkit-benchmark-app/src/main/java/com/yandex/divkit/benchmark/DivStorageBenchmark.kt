package com.yandex.divkit.benchmark

import android.app.Activity
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.lifecycleScope
import com.yandex.div.core.Div2Context
import com.yandex.div.core.json.JsonObject
import com.yandex.div.core.json.asOrgJsonObject
import com.yandex.div.histogram.DivParsingHistogramReporter
import com.yandex.div.histogram.reporter.HistogramReporterDelegate
import com.yandex.div.storage.DivDataRepository
import com.yandex.div.storage.DivStorageComponent
import com.yandex.div.storage.RawDataAndMetadata
import com.yandex.divkit.regression.utils.AssetReader
import kotlinx.coroutines.DelicateCoroutinesApi
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
import kotlinx.coroutines.newSingleThreadContext
import kotlinx.coroutines.withContext

private const val CARD_ID = "card_id"

@OptIn(DelicateCoroutinesApi::class, ExperimentalCoroutinesApi::class)
internal class DivStorageBenchmark(
    divContext: Div2Context,
    private val activity: Activity,
    private val viewController: DivStorageBenchmarkViewController,
    prohibitedHistograms: Array<String>?,
) {
    private val assetReader = AssetReader(divContext)
    private val exceptionHandler = BenchmarkCoroutineExceptionHandler(viewController)
    private val mainContext = Dispatchers.Main + exceptionHandler
    private val backgroundContext = newSingleThreadContext("BenchmarkThread")
    private val histogramReporterDelegate = DivStorageBenchmarkReporterDelegate(
        Container.histogramReporterDelegate, prohibitedHistograms)

    fun run(assetNames: Array<String>) {
        (activity as LifecycleOwner).lifecycleScope.launch(mainContext) {
            val jsonFiles = readJsonFiles(assetNames)
            putAssetsToDivStorage(jsonFiles)
            loadAssetFromDivStorage("${CARD_ID}0")
            finish()
        }
    }

    private val createStorageComponent get() = DivStorageComponent.create(
        context = activity,
        errorLogger = { throw(it) },
        histogramReporter = histogramReporterDelegate,
        histogramNameProvider = BenchmarkHistogramNameProvider(),
        parsingHistogramReporter = { DivParsingHistogramReporter.DEFAULT },
    )

    private suspend fun putAssetsToDivStorage(jsonFiles: List<JsonObject>) {
        viewController.showMessage("Put cards to DivStorage…")
        val repository = createStorageComponent.repository
        return withContext(backgroundContext) {
            jsonFiles.forEachIndexed { index, json ->
                val card = json.getObject("card")
                val templates = json.getObject("templates")
                repository.put(
                    DivDataRepository.Payload(
                        divs = listOf(RawDataAndMetadata(CARD_ID + index, card.asOrgJsonObject())),
                        templates = templates.keys.associateWith { templates.getObject(it).asOrgJsonObject() }
                    )
                )
            }
        }
    }

    private suspend fun loadAssetFromDivStorage(cardId: String) {
        viewController.showMessage("Load card from DivStorage…")
        val repository = createStorageComponent.repository
        return withContext(backgroundContext) {
            repository.get(listOf(cardId))
        }
    }

    private suspend fun readJsonFiles(assetNames: Array<String>): List<JsonObject> {
        viewController.showMessage("Reading JSON files…")
        return withContext(backgroundContext) {
            assetNames.map(assetReader::readJsonObject)
        }
    }

    private fun finish() {
        viewController.showMessage("Finished")
    }
}

internal class DivStorageBenchmarkReporterDelegate(
    private val histogramReporter: HistogramReporterDelegate,
    prohibitedHistograms: Array<String>?,
): HistogramReporterDelegate {

    private val prohibitedHistogramsList = prohibitedHistograms?.asList()
    override fun reportDuration(histogramName: String, duration: Long, forceCallType: String?) {
        if (prohibitedHistogramsList == null || !prohibitedHistogramsList.contains(histogramName)) {
            histogramReporter.reportDuration(histogramName, duration, forceCallType)
        }
    }

    override fun reportSize(histogramName: String, size: Int) {
        if (prohibitedHistogramsList == null || !prohibitedHistogramsList.contains(histogramName)) {
            histogramReporter.reportSize(histogramName, size)
        }
    }
}
