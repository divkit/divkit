package com.yandex.divkit.perftests

import com.yandex.perftests.runner.PerfTest
import com.yandex.perftests.runner.PerfTestParameter
import org.junit.Test

@PerfTest(
    packageName = PACKAGE_NAME,
    description = "DivKit Compose gallery performance test",
    owners = ["pkurchatov"],
    defaultRepeat = 50,
    timeoutSeconds = 3000
)
class GalleryComposePerformanceTest : BaseComposePerformanceTest("gallery.json", "gallery") {

    @PerfTestParameter(
        importantMetrics = [
            "DivCompose.Render.Composition.Cold",
            "DivCompose.Render.Composition.Warm",
            "DivCompose.Render.ApplyChanges.Cold",
            "DivCompose.Render.ApplyChanges.Warm",
            "DivCompose.Render.Effects.Cold",
            "DivCompose.Render.Effects.Warm",
            "DivCompose.Render.Total.Cold",
            "DivCompose.Render.Total.Warm",
        ]
    )
    @Test
    fun gallery_recomposition() {
        runTest(Mode.RECOMPOSITION)
    }

    @PerfTestParameter(
        importantMetrics = [
            "DivCompose.Render.Composition.Cold",
            "DivCompose.Render.Composition.Warm",
            "DivCompose.Render.ApplyChanges.Cold",
            "DivCompose.Render.ApplyChanges.Warm",
            "DivCompose.Render.Effects.Cold",
            "DivCompose.Render.Effects.Warm",
            "DivCompose.Render.Total.Cold",
            "DivCompose.Render.Total.Warm",
        ]
    )
    @Test
    fun gallery_resetContent() {
        runTest(Mode.RESET_CONTENT)
    }

    @PerfTestParameter(
        importantMetrics = [
            "DivCompose.Scroll.FrameTime.P50",
            "DivCompose.Scroll.FrameTime.P95",
            "DivCompose.Scroll.FrameTime.P99",
        ]
    )
    @Test
    fun gallery_scroll() {
        runTest(Mode.SCROLL)
    }
}
