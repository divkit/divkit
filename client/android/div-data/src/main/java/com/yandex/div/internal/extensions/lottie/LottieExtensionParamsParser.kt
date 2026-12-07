package com.yandex.div.internal.extensions.lottie

import android.net.Uri
import com.yandex.div.core.annotations.InternalApi
import com.yandex.div.data.DivParsingEnvironment
import com.yandex.div.internal.parser.ANY_TO_BOOLEAN
import com.yandex.div.internal.parser.ANY_TO_URI
import com.yandex.div.internal.parser.JsonExpressionParser
import com.yandex.div.internal.parser.NUMBER_TO_INT
import com.yandex.div.internal.parser.TYPE_HELPER_BOOLEAN
import com.yandex.div.internal.parser.TYPE_HELPER_INT
import com.yandex.div.internal.parser.TYPE_HELPER_STRING
import com.yandex.div.internal.parser.TYPE_HELPER_URI
import com.yandex.div.internal.util.mapNotNull
import com.yandex.div.json.expressions.Expression
import com.yandex.div.json.expressions.ExpressionResolver
import org.json.JSONObject

@InternalApi
class LottieExtensionParamsParser(
    private val assetMapper: (String) -> String?,
    private val rawResMapper: (String) -> Int?,
    private val reportError: (String) -> Unit,
    private val urlFilter: (String) -> Boolean = { false },
) {
    private val parsingEnvironment = DivParsingEnvironment(
        logger = { e -> reportError(e.message ?: e.toString()) }
    )

    fun parse(
        json: JSONObject,
        expressionResolver: ExpressionResolver
    ): LottieExtensionParams? {
        val data = parseData(json, expressionResolver) ?: return null
        val hasEmptyUrl = data is LottieData.Url &&
            (data.url.isEmpty() || data.url == EMPTY_URL)
        val isPlaying = JsonExpressionParser.readOptionalExpression(
            parsingEnvironment,
            json,
            "is_playing",
            TYPE_HELPER_BOOLEAN,
            ANY_TO_BOOLEAN,
            IS_PLAYING_DEFAULT_VALUE
        ) ?: IS_PLAYING_DEFAULT_VALUE
        return LottieExtensionParams(
            data = data,
            isPlaying = isPlaying,
            repeatCount = if (hasEmptyUrl) REPEAT_COUNT_DEFAULT_VALUE else {
                getRepeatCount(json, expressionResolver)
            },
            repeatMode = if (hasEmptyUrl) REPEAT_MODE_DEFAULT_VALUE else {
                getRepeatMode(json, expressionResolver)
            },
            repeats = getRepeats(json, expressionResolver),
            safeMode = getSafeMode(json, expressionResolver)
        )
    }

    fun parseUrl(json: JSONObject, expressionResolver: ExpressionResolver): Uri? {
        return parseLottieUrl(json, expressionResolver, parsingEnvironment)
    }

    fun parseInlineJson(json: JSONObject): LottieData.Json? {
        return json.optJSONObject("lottie_json")?.let { LottieData.Json(it.toString()) }
    }

    private fun parseData(
        json: JSONObject,
        expressionResolver: ExpressionResolver
    ): LottieData? {
        val url = parseUrl(json, expressionResolver)
        if (url == null) {
            return parseInlineJson(json)
        }

        val urlString = url.toString()
        if (urlFilter(urlString)) return LottieData.Url(urlString)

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
        json: JSONObject,
        expressionResolver: ExpressionResolver,
    ): List<LottieRepeat> {
        return json.optJSONArray("repeats")
            ?.mapNotNull { it as? JSONObject }
            ?.map {
                LottieRepeat(
                    count = getRepeatCount(it, expressionResolver),
                    mode = getRepeatMode(it, expressionResolver),
                    minFrame = getMinFrame(it, expressionResolver),
                    maxFrame = getMaxFrame(it, expressionResolver)
                )
            }
            ?: emptyList()
    }

    private fun getRepeatCount(
        json: JSONObject,
        expressionResolver: ExpressionResolver
    ): Int {
        return JsonExpressionParser.readOptionalExpression(
            parsingEnvironment,
            json,
            "repeat_count",
            TYPE_HELPER_INT,
            NUMBER_TO_INT
        )?.evaluate(expressionResolver)?.toInt() ?: REPEAT_COUNT_DEFAULT_VALUE
    }

    private fun getRepeatMode(
        json: JSONObject,
        expressionResolver: ExpressionResolver
    ): LottieRepeatMode {
        val mode = JsonExpressionParser.readOptionalExpression(
            parsingEnvironment,
            json,
            "repeat_mode",
            TYPE_HELPER_STRING
        )?.evaluate(expressionResolver)
        return if (mode == "reverse") LottieRepeatMode.REVERSE else REPEAT_MODE_DEFAULT_VALUE
    }

    private fun getMinFrame(
        json: JSONObject,
        expressionResolver: ExpressionResolver
    ): Int? {
        return JsonExpressionParser.readOptionalExpression(
            parsingEnvironment,
            json,
            "min_frame",
            TYPE_HELPER_INT,
            NUMBER_TO_INT
        )?.evaluate(expressionResolver)?.toInt()
    }

    private fun getMaxFrame(
        json: JSONObject,
        expressionResolver: ExpressionResolver
    ): Int? {
        return JsonExpressionParser.readOptionalExpression(
            parsingEnvironment,
            json,
            "max_frame",
            TYPE_HELPER_INT,
            NUMBER_TO_INT
        )?.evaluate(expressionResolver)?.toInt()
    }

    private fun getSafeMode(
        json: JSONObject,
        expressionResolver: ExpressionResolver
    ): Boolean {
        return JsonExpressionParser.readOptionalExpression(
            parsingEnvironment,
            json,
            "safe_mode",
            TYPE_HELPER_BOOLEAN,
            ANY_TO_BOOLEAN
        )?.evaluate(expressionResolver) ?: false
    }
}

@InternalApi
fun parseLottieUrl(
    json: JSONObject,
    expressionResolver: ExpressionResolver,
    reportError: (String) -> Unit,
): Uri? {
    val parsingEnvironment = DivParsingEnvironment(
        logger = { error -> reportError(error.message ?: error.toString()) }
    )
    return parseLottieUrl(json, expressionResolver, parsingEnvironment)
}

private fun parseLottieUrl(
    json: JSONObject,
    expressionResolver: ExpressionResolver,
    parsingEnvironment: DivParsingEnvironment,
): Uri? {
    return JsonExpressionParser.readOptionalExpression(
        parsingEnvironment,
        json,
        "lottie_url",
        TYPE_HELPER_URI,
        ANY_TO_URI,
    )?.evaluate(expressionResolver)
}

private const val EMPTY_URL = "empty://"
private const val REPEAT_COUNT_DEFAULT_VALUE = 1
private val REPEAT_MODE_DEFAULT_VALUE = LottieRepeatMode.RESTART
private val IS_PLAYING_DEFAULT_VALUE = Expression.constant(true)
