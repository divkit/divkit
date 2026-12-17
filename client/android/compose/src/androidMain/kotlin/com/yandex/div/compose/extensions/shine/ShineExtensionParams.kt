// Copyright 2024 Yandex LLC. All rights reserved.

package com.yandex.div.compose.extensions.shine

import com.yandex.div.core.json.JsonObject
import com.yandex.div.core.type.Color
import com.yandex.div.model.DivAction
import com.yandex.div.model.expression.ConstantExpressionList
import com.yandex.div.model.expression.Expression
import com.yandex.div.model.expression.ExpressionList
import com.yandex.div.parser.json.ExtensionExpressionParser
import com.yandex.div.parser.json.context.DivParsingEnvironment
import com.yandex.div.parser.json.logger.ParsingErrorLogger

private const val SHINE_PARAM_IS_ENABLED = "is_enabled"
private const val SHINE_PARAM_COLORS = "colors"
private const val SHINE_PARAM_LOCATIONS = "locations"
private const val SHINE_PARAM_ANGLE = "angle"
private const val SHINE_PARAM_DURATION = "duration"
private const val SHINE_PARAM_CYCLE_COUNT = "cycle_count"
private const val SHINE_PARAM_REPEAT_DELAY = "interval"
private const val SHINE_PARAM_START_DELAY = "delay"
private const val SHINE_PARAM_ON_CYCLE_ACTIONS = "on_cycle_start_actions"
private const val FROM_COLOR: Int = 0xFF5EDB82.toInt()
private const val TO_COLOR: Int = 0x00000000.toInt()

private val DEFAULT_ENABLED = Expression.constant(true)
private val DEFAULT_ANGLE = Expression.constant(45.0)
private val DEFAULT_DURATION = Expression.constant(1600L)
private val DEFAULT_REPEAT_DELAY = Expression.constant(0L)
private val DEFAULT_START_DELAY = Expression.constant(0L)
private val DEFAULT_LOCATIONS = ConstantExpressionList(listOf(0.3, 0.5, 0.7))
private val DEFAULT_COLORS = ConstantExpressionList(listOf(FROM_COLOR, TO_COLOR, FROM_COLOR).map(Color::create))
private val DEFAULT_CYCLE_COUNT = Expression.constant(0L)
private val DEFAULT_ON_CYCLE_ACTIONS = (emptyList<DivAction>())

/**
 * Class that holds shine extension params.
 */
internal class ShineExtensionParams(
    val isEnabled: Expression<Boolean> = DEFAULT_ENABLED,
    val angle: Expression<Double> = DEFAULT_ANGLE,
    val duration: Expression<Long> = DEFAULT_DURATION,
    val colors: ExpressionList<Color> = DEFAULT_COLORS,
    val locations: ExpressionList<Double> = DEFAULT_LOCATIONS,
    val maxViews: Expression<Long> = DEFAULT_CYCLE_COUNT,
    val repeatDelay: Expression<Long> = DEFAULT_REPEAT_DELAY,
    val startDelay: Expression<Long> = DEFAULT_START_DELAY,
    val onCycleStartActions: List<DivAction> = DEFAULT_ON_CYCLE_ACTIONS,
) {
    companion object {
        fun fromJson(
            parsingErrorLogger: ParsingErrorLogger,
            params: JsonObject?,
        ): ShineExtensionParams {
            val parser = ExtensionExpressionParser(
                DivParsingEnvironment(parsingErrorLogger),
                params ?: return ShineExtensionParams(),
            )
            return ShineExtensionParams(
                isEnabled = parser.boolean(SHINE_PARAM_IS_ENABLED) ?: DEFAULT_ENABLED,
                angle = parser.double(SHINE_PARAM_ANGLE) ?: DEFAULT_ANGLE,
                duration = parser.long(SHINE_PARAM_DURATION) { it >= 0 } ?: DEFAULT_DURATION,
                colors = parser.colors(SHINE_PARAM_COLORS) ?: DEFAULT_COLORS,
                locations = parser.doubles(SHINE_PARAM_LOCATIONS) ?: DEFAULT_LOCATIONS,
                maxViews = parser.long(SHINE_PARAM_CYCLE_COUNT) { it >= 0 } ?: DEFAULT_CYCLE_COUNT,
                repeatDelay = parser.long(SHINE_PARAM_REPEAT_DELAY) { it >= 0 } ?: DEFAULT_REPEAT_DELAY,
                startDelay = parser.long(SHINE_PARAM_START_DELAY) { it >= 0 } ?: DEFAULT_START_DELAY,
                onCycleStartActions = parser.actions(SHINE_PARAM_ON_CYCLE_ACTIONS).orEmpty(),
            )
        }
    }
}
