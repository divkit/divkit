package com.yandex.divkit.perftests

import com.yandex.perftests.runner.PerfTest
import com.yandex.perftests.runner.PerfTestParameter
import org.junit.Test

@PerfTest(
    packageName = PACKAGE_NAME,
    description = "DivKit Compose performance test",
    owners = ["pkurchatov"],
    defaultRepeat = 50,
    timeoutSeconds = 3000
)
class ComposePerformanceTest : BaseComposePerformanceTest("with_templates.json", "") {

    @PerfTestParameter(
        importantMetrics = [
            "DivCompose.Render.Prepare.Cold",
            "DivCompose.Render.Prepare.Warm",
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
    fun recomposition() {
        runTest(Mode.RECOMPOSITION)
    }

    @PerfTestParameter(
        importantMetrics = [
            "DivCompose.Render.Prepare.Cold",
            "DivCompose.Render.Prepare.Warm",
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
    fun resetContent() {
        runTest(Mode.RESET_CONTENT)
    }
}
