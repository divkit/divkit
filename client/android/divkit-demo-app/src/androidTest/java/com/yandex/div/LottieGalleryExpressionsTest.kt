package com.yandex.div

import android.view.ViewGroup.LayoutParams.MATCH_PARENT
import androidx.test.rule.ActivityTestRule
import com.yandex.div.core.DivErrorsReporter
import com.yandex.div.lottie.DivLottieExtensionHandler
import com.yandex.div.rule.uiTestRule
import com.yandex.div.steps.gallery
import com.yandex.divkit.demo.DummyActivity
import com.yandex.divkit.demo.div.divContext
import com.yandex.div2.DivData
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import java.util.concurrent.CopyOnWriteArrayList

class LottieGalleryExpressionsTest {

    private val activityRule = ActivityTestRule(DummyActivity::class.java)

    @get:Rule
    val rule = uiTestRule { activityRule }

    @Test
    fun scrollReusesItemsWithoutRepeatErrors() {
        val reportedProblems = CopyOnWriteArrayList<Throwable>()
        val errorsReporter = object : DivErrorsReporter {
            override fun onRuntimeError(
                divData: DivData?,
                divDataTag: DivDataTag,
                error: Throwable,
            ) {
                reportedProblems += error
            }

            override fun onWarning(divData: DivData?, divDataTag: DivDataTag, warning: Throwable) {
                reportedProblems += warning
            }
        }
        val context = divContext(activityRule.activity) {
            divErrorsReporter(errorsReporter)
                .extension(DivLottieExtensionHandler())
        }

        gallery {
            testAsset =
                "regression_test_data/animations/lottie/lottie_gallery_with_expressions.json"
            context.buildContainer(MATCH_PARENT, MATCH_PARENT)

            scrollTo(5)
            scrollTo(16)
            scrollTo(0)
        }

        val repeatParameterErrors = reportedProblems.filter { problem ->
            problem.messages().any { message ->
                message.contains("repeat_count") || message.contains("repeat_mode")
            }
        }
        assertTrue(
            "Unexpected Lottie repeat parameter errors: ${repeatParameterErrors.joinToString()}",
            repeatParameterErrors.isEmpty(),
        )
    }
}

private fun Throwable.messages(): Sequence<String> =
    generateSequence(this) { throwable -> throwable.cause }
        .mapNotNull { throwable -> throwable.message }
