package com.yandex.div.compose.extensions.shimmer

import com.yandex.div.core.json.JsonObject
import com.yandex.div.core.type.Color
import com.yandex.div.model.DivCornersRadius
import com.yandex.div.model.expression.ConstantExpressionList
import com.yandex.div.model.expression.Expression
import com.yandex.div.model.expression.ExpressionList
import com.yandex.div.parser.json.ExtensionExpressionParser
import com.yandex.div.parser.json.context.DivParsingEnvironment
import com.yandex.div.parser.json.logger.ParsingErrorLogger

private const val SHIMMER_PARAM_COLORS = "colors"
private const val SHIMMER_PARAM_LOCATIONS = "locations"
private const val SHIMMER_PARAM_ANGLE = "angle"
private const val SHIMMER_PARAM_DURATION = "duration"
private const val SHIMMER_PARAM_CORNER_RADIUS = "corner_radius"
private const val FROM_COLOR: Int = 0xFF7F7F7F.toInt()
private const val TO_COLOR: Int = 0xFFAAAAAA.toInt()

private val DEFAULT_ANGLE = Expression.constant(0.0)
private val DEFAULT_DURATION = Expression.constant(1.6)
private val DEFAULT_LOCATIONS = ConstantExpressionList(listOf(0.3, 0.5, 0.7))
private val DEFAULT_COLORS = ConstantExpressionList(listOf(FROM_COLOR, TO_COLOR, FROM_COLOR).map(Color::create))

/**
 * Class that holds shimmer extension params.
 */
internal class ShimmerExtensionParams(
    val angle: Expression<Double> = DEFAULT_ANGLE,
    val duration: Expression<Double> = DEFAULT_DURATION,
    val colors: ExpressionList<Color> = DEFAULT_COLORS,
    val locations: ExpressionList<Double> = DEFAULT_LOCATIONS,
    val cornerRadius: DivCornersRadius? = null,
) {
    companion object {
        fun fromJson(params: JsonObject?): ShimmerExtensionParams {
            val parser = ExtensionExpressionParser(
                DivParsingEnvironment(ParsingErrorLogger.LOG),
                params ?: return ShimmerExtensionParams(),
            )
            return ShimmerExtensionParams(
                angle = parser.double(SHIMMER_PARAM_ANGLE) ?: DEFAULT_ANGLE,
                duration = parser.double(SHIMMER_PARAM_DURATION) { it > 0 } ?: DEFAULT_DURATION,
                colors = parser.colors(SHIMMER_PARAM_COLORS) ?: DEFAULT_COLORS,
                locations = parser.doubles(SHIMMER_PARAM_LOCATIONS) ?: DEFAULT_LOCATIONS,
                cornerRadius = parser.cornersRadius(SHIMMER_PARAM_CORNER_RADIUS),
            )
        }
    }
}
