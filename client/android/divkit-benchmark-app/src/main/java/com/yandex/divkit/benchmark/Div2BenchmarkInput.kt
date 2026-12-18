package com.yandex.divkit.benchmark

import com.yandex.div.core.json.JsonObject
import com.yandex.div.core.json.asOrgJsonObject
import com.yandex.div.data.DivParsingEnvironment
import com.yandex.div.json.ParsingEnvironment
import com.yandex.div2.DivData
import com.yandex.divkit.regression.utils.AssetReader

internal class Div2BenchmarkInput(json: JsonObject) {
    // Adapt once for the View parser, outside the measured parsing stages.
    private val templates = json.optObject("templates")?.asOrgJsonObject()
    private val card = json.getObject("card").asOrgJsonObject()

    val hasTemplates: Boolean get() = templates != null && templates.length() > 0

    fun parseTemplates(environment: DivParsingEnvironment) {
        val templates = templates ?: return
        Container.parsingHistogramReporter.measureTemplatesParsing(templates, null) {
            environment.parseTemplates(templates)
        }
    }

    fun parseDivData(environment: ParsingEnvironment): DivData {
        return Container.parsingHistogramReporter.measureDataParsing(card, null) {
            DivData(environment, card)
        }
    }
}

internal fun AssetReader.readDiv2InputWithMetrics(assetName: String): BlockMetrics<Div2BenchmarkInput> {
    val source = readString(assetName)
    val metrics = profile { JsonObject(source) }
    Container.histogramReporterDelegate.reportDuration("Div.Parsing.JSON", metrics.wallTime)
    return BlockMetrics(Div2BenchmarkInput(metrics.result), metrics.wallTime)
}
