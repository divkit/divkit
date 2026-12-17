package com.yandex.div.compose.lottie

import com.yandex.div.model.expression.Expression

internal data class LottieExtensionParams(
    val data: LottieData,
    val isPlaying: Expression<Boolean>,
    val repeatCount: Int,
    val repeatMode: LottieRepeatMode,
    val repeats: List<LottieRepeat>,
    val safeMode: Boolean
)

internal sealed class LottieData {
    abstract val description: String

    data class Asset(val assetName: String) : LottieData() {
        override val description = assetName
    }

    data class Json(val json: String) : LottieData() {
        override val description = "Embedded Lottie JSON"
    }

    data class RawRes(
        @androidx.annotation.RawRes val id: Int,
        val url: String
    ) : LottieData() {
        override val description = url
    }

    data class Url(val url: String) : LottieData() {
        override val description = url
    }
}

internal data class LottieRepeat(
    val count: Int,
    val mode: LottieRepeatMode,
    val minFrame: Int?,
    val maxFrame: Int?
)

internal enum class LottieRepeatMode {
    RESTART,
    REVERSE
}
