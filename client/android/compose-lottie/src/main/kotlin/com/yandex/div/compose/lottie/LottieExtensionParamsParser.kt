package com.yandex.div.compose.lottie

import android.net.Uri
import androidx.core.net.toUri
import com.yandex.div.core.json.JsonObject
import com.yandex.div.model.expression.Expression
import com.yandex.div.parser.json.ExtensionExpressionParser
import com.yandex.div.parser.json.context.DivParsingEnvironment
import com.yandex.div.runtime.expression.ExpressionResolver
import com.yandex.div.runtime.expression.evaluate

internal class LottieExtensionParamsParser(
    private val assetMapper: (String) -> String?,
    private val rawResMapper: (String) -> Int?,
    private val reportError: (String) -> Unit,
    private val urlFilter: (String) -> Boolean = { false },
) {
    private val parsingEnvironment = DivParsingEnvironment(
        logger = { e -> reportError(e.message ?: e.toString()) }
    )

    fun parse(
        json: JsonObject,
        expressionResolver: ExpressionResolver
    ): LottieExtensionParams? {
        val data = parseData(json, expressionResolver) ?: return null
        val hasEmptyUrl = data is LottieData.Url &&
            (data.url.isEmpty() || data.url == EMPTY_URL)
        val parser = ExtensionExpressionParser(parsingEnvironment, json)
        return LottieExtensionParams(
            data = data,
            isPlaying = parser.boolean("is_playing", IS_PLAYING_DEFAULT_VALUE)
                ?: IS_PLAYING_DEFAULT_VALUE,
            repeatCount = if (hasEmptyUrl) {
                REPEAT_COUNT_DEFAULT_VALUE
            } else {
                parser.repeatCount(expressionResolver)
            },
            repeatMode = if (hasEmptyUrl) {
                REPEAT_MODE_DEFAULT_VALUE
            } else {
                parser.repeatMode(expressionResolver)
            },
            repeats = getRepeats(json, expressionResolver),
            safeMode = parser.boolean("safe_mode")?.evaluate(expressionResolver) ?: false,
        )
    }

    private fun parseData(
        json: JsonObject,
        expressionResolver: ExpressionResolver
    ): LottieData? {
        val url = parseLottieUrl(json, expressionResolver, parsingEnvironment)
            ?: return json.optObject("lottie_json")?.let { LottieData.Json(it.toString()) }

        val urlString = url.toString()
        if (urlFilter(urlString)) {
            return LottieData.Url(urlString)
        }

        when (url.scheme) {
            "asset" -> {
                val assetFileName = assetMapper(urlString)
                if (assetFileName == null) {
                    reportError("Failed to resolve asset file name for: $urlString")
                    return null
                }
                return LottieData.Asset(assetFileName)
            }

            "divkit-asset" -> {
                var assetName = url.toString().removePrefix("divkit-asset://")
                if (!assetName.startsWith("divkit/")) {
                    assetName = "divkit/${assetName.removePrefix("/")}"
                }
                return LottieData.Asset(assetName)
            }

            "res" -> {
                val rawRes = rawResMapper(urlString)
                if (rawRes == null) {
                    reportError("Failed to resolve resource id for: $urlString")
                    return null
                }
                return LottieData.RawRes(id = rawRes, url = urlString)
            }
        }

        return LottieData.Url(urlString)
    }

    private fun getRepeats(
        json: JsonObject,
        expressionResolver: ExpressionResolver,
    ): List<LottieRepeat> {
        val array = json.optArray("repeats") ?: return emptyList()
        return (0 until array.length()).mapNotNull { index ->
            val item = array.optObject(index) ?: return@mapNotNull null
            val parser = ExtensionExpressionParser(parsingEnvironment, item)
            LottieRepeat(
                count = parser.repeatCount(expressionResolver),
                mode = parser.repeatMode(expressionResolver),
                minFrame = parser.long("min_frame")?.evaluate(expressionResolver)?.toInt(),
                maxFrame = parser.long("max_frame")?.evaluate(expressionResolver)?.toInt(),
            )
        }
    }

    private fun ExtensionExpressionParser.repeatCount(
        expressionResolver: ExpressionResolver
    ): Int {
        return long("repeat_count")?.evaluate(expressionResolver)?.toInt()
            ?: REPEAT_COUNT_DEFAULT_VALUE
    }

    private fun ExtensionExpressionParser.repeatMode(
        expressionResolver: ExpressionResolver
    ): LottieRepeatMode {
        val mode = string("repeat_mode")?.evaluate(expressionResolver)
        return if (mode == "reverse") {
            LottieRepeatMode.REVERSE
        } else {
            REPEAT_MODE_DEFAULT_VALUE
        }
    }
}

internal fun parseLottieUrl(
    json: JsonObject,
    expressionResolver: ExpressionResolver,
    reportError: (String) -> Unit,
): Uri? {
    val parsingEnvironment = DivParsingEnvironment(
        logger = { error -> reportError(error.message ?: error.toString()) }
    )
    return parseLottieUrl(json, expressionResolver, parsingEnvironment)
}

private fun parseLottieUrl(
    json: JsonObject,
    expressionResolver: ExpressionResolver,
    parsingEnvironment: DivParsingEnvironment,
): Uri? {
    return ExtensionExpressionParser(parsingEnvironment, json).url("lottie_url")
        ?.evaluate(expressionResolver)?.toString()?.toUri()
}

private const val EMPTY_URL = "empty://"
private const val REPEAT_COUNT_DEFAULT_VALUE = 1
private val REPEAT_MODE_DEFAULT_VALUE = LottieRepeatMode.RESTART
private val IS_PLAYING_DEFAULT_VALUE = Expression.constant(true)
