package com.yandex.div.test.crossplatform

import android.graphics.PointF
import com.yandex.div.core.json.JsonObject

public class InteractiveScreenshotTestData(
    public val steps: List<Step>
) {
    public sealed class Step {
        public class Action(public val action: JsonObject) : Step()

        public class Tap(public val target: Target, public val point: PointF?) : Step()

        public class DoubleTap(public val target: Target, public val point: PointF?) : Step()

        public class LongTap(public val target: Target, public val point: PointF?) : Step()

        public class Swipe(
            public val target: Target,
            public val from: PointF,
            public val to: PointF,
            public val holdDurationMs: Long,
        ) : Step()

        public class EditText(
            public val target: Target,
            public val mode: Mode,
            public val text: String,
        ) : Step() {
            /**
             * Texts entered one by one: graphemes of [text], or an empty text that deletes the
             * selection.
             */
            public val inputs: List<String> = when {
                mode == Mode.REPLACE && text.isEmpty() -> listOf("")
                else -> Regex("\\X").findAll(text).map { it.value }.toList()
            }

            public enum class Mode { REPLACE, APPEND }
        }

        public class Wait(public val delay: Long) : Step()

        public class ScrollTo(
            public val container: Target,
            public val destination: Target,
            public val direction: String,
            public val from: PointF,
            public val to: PointF,
        ) : Step() {
            public companion object {
                public const val MAX_SWIPES: Int = 10

                /** A slow swipe keeps the inertia short, so it does not skip over items. */
                public const val SWIPE_DURATION_MS: Long = 1500L
            }
        }

        public class VerifySnapshot(
            public val name: String,
            public val target: Target? = null,
        ) : Step()

        public class VerifyText(public val target: Target, public val text: String) : Step()

        public class VerifyFocus(public val target: Target, public val focused: Boolean) : Step()

        public class VerifyLog(public val id: String, public val count: Int?) : Step()
    }

    public sealed class Target {
        public class DivId(public val id: String) : Target() {
            override fun toString(): String = "div '$id'"
        }

        public class Text(public val text: String) : Target() {
            override fun toString(): String = "text '$text'"
        }
    }

    public companion object {

        public fun parse(json: JsonObject): InteractiveScreenshotTestData {
            return InteractiveScreenshotTestData(
                json.optArray("steps")?.let { steps ->
                    List(steps.length()) { parseStep(steps.getObject(it)) }
                }.orEmpty()
            )
        }

        private fun parseStep(step: JsonObject): Step {
            return when (val type = step.getString("type")) {
                "div_action" -> {
                    Step.Action(
                        step.getObject("action")
                    )
                }

                "tap" -> Step.Tap(parseTarget(step), parseTapPoint(step))

                "double_tap" -> Step.DoubleTap(parseTarget(step), parseTapPoint(step))

                "long_tap" -> Step.LongTap(parseTarget(step), parseTapPoint(step))

                "swipe" -> parseSwipe(step)

                "edit_text" -> Step.EditText(
                    parseTarget(step),
                    parseEditMode(step),
                    step.getString("text"),
                )

                "wait" -> {
                    val delay = step.getLong("duration_ms")
                    if (delay <= 0) {
                        throw IllegalArgumentException("wait duration_ms must be positive, got: $delay")
                    }
                    Step.Wait(delay)
                }

                "scroll_to" -> parseScrollTo(step)

                "verify_snapshot" -> {
                    val name = step.getString("name")
                    if (name.isEmpty()) {
                        throw IllegalArgumentException("verify_snapshot name must not be empty")
                    }
                    Step.VerifySnapshot(name, if (step.has("target")) parseTarget(step) else null)
                }

                "verify_text" -> Step.VerifyText(parseTarget(step), step.getString("text"))

                "verify_focus" -> Step.VerifyFocus(parseTarget(step), step.getBoolean("focused"))

                "verify_log" -> parseVerifyLog(step)

                else -> throw IllegalArgumentException("Unknown interactive step type: $type")
            }
        }

        private fun parseTarget(step: JsonObject, key: String = "target"): Target {
            val target = step.getObject(key)
            return when (val targetType = target.getString("type")) {
                "div_id" -> Target.DivId(target.getNonBlankString("id"))
                "text" -> Target.Text(target.getNonBlankString("text"))
                else -> throw IllegalArgumentException("Unsupported ${step.getString("type")} target type: $targetType")
            }
        }

        private fun JsonObject.getNonBlankString(name: String): String {
            val value = getString(name)
            if (value.isBlank()) {
                throw IllegalArgumentException("target $name must not be empty")
            }
            return value
        }

        private const val TAP_POINT = "point"

        private fun parseEditMode(step: JsonObject): Step.EditText.Mode {
            return when (val mode = step.getString("mode")) {
                "replace" -> Step.EditText.Mode.REPLACE
                "append" -> Step.EditText.Mode.APPEND
                else -> throw IllegalArgumentException("Unsupported edit_text mode: $mode")
            }
        }

        private fun parseVerifyLog(step: JsonObject): Step.VerifyLog {
            val id = step.getString("id")
            if (id.isEmpty()) {
                throw IllegalArgumentException("verify_log id must not be empty")
            }
            val count = if (step.has("count")) step.getInt("count") else null
            if (count != null && count < 0) {
                throw IllegalArgumentException("verify_log count must be nonnegative, got: $count")
            }
            return Step.VerifyLog(id, count)
        }

        private const val SWIPE_DIRECTION = "direction"
        private const val SWIPE_FROM = "from"
        private const val SWIPE_TO = "to"
        private const val SWIPE_HOLD_DURATION_MS = "hold_duration_ms"
        private const val DEFAULT_SWIPE_HOLD_DURATION_MS = 0L

        private fun parseSwipe(step: JsonObject): Step.Swipe {
            val target = parseTarget(step)
            val holdDurationMs = parseHoldDurationMs(step)
            return if (step.has(SWIPE_DIRECTION)) {
                if (step.has(SWIPE_FROM) || step.has(SWIPE_TO)) {
                    throw IllegalArgumentException(
                        "Swipe must specify either direction or from/to coordinates, not both"
                    )
                }
                val from = when (val value = step.getString(SWIPE_DIRECTION)) {
                    "left" -> PointF(0.9f, 0.5f)
                    "right" -> PointF(0.1f, 0.5f)
                    "up" -> PointF(0.5f, 0.9f)
                    "down" -> PointF(0.5f, 0.1f)
                    else -> throw IllegalArgumentException("Unsupported swipe direction: $value")
                }
                val to = PointF(1f - from.x, 1f - from.y)
                Step.Swipe(target, from, to, holdDurationMs)
            } else {
                val from = parsePoint(step.getObject(SWIPE_FROM), "Swipe")
                val to = parsePoint(step.getObject(SWIPE_TO), "Swipe")
                Step.Swipe(target, from, to, holdDurationMs)
            }
        }

        private fun parseHoldDurationMs(step: JsonObject): Long {
            val holdDurationMs = step.optLong(SWIPE_HOLD_DURATION_MS, DEFAULT_SWIPE_HOLD_DURATION_MS)
            if (holdDurationMs < 0) {
                throw IllegalArgumentException("swipe hold_duration_ms must not be negative, got: $holdDurationMs")
            }
            return holdDurationMs
        }

        private fun parseTapPoint(step: JsonObject): PointF? {
            return if (step.opt(TAP_POINT) == null) {
                null
            } else {
                parsePoint(step.getObject(TAP_POINT), "${step.getString("type")} point")
            }
        }

        private fun parsePoint(point: JsonObject, name: String): PointF {
            val x = point.getDouble("x").toFloat()
            val y = point.getDouble("y").toFloat()
            if (x !in 0f..1f || y !in 0f..1f) {
                throw IllegalArgumentException("$name coordinates must be between 0 and 1, got: ($x, $y)")
            }
            return PointF(x, y)
        }

        private fun parseScrollTo(step: JsonObject): Step.ScrollTo {
            val direction = step.getString("scroll_direction")
            // scroll_direction is where the destination is, so the finger moves the opposite way.
            // iOS drags a quarter of the container from its center, but a paging gallery in
            // Compose snaps such a short swipe back to the same item, so drag as swipe does.
            val from = when (direction) {
                "up" -> PointF(0.5f, 0.1f)
                "down" -> PointF(0.5f, 0.9f)
                "left" -> PointF(0.1f, 0.5f)
                "right" -> PointF(0.9f, 0.5f)
                else -> throw IllegalArgumentException("Unsupported scroll_to scroll_direction: $direction")
            }
            return Step.ScrollTo(
                container = parseTarget(step, "container"),
                destination = parseTarget(step, "destination"),
                direction = direction,
                from = from,
                to = PointF(1f - from.x, 1f - from.y),
            )
        }
    }
}
