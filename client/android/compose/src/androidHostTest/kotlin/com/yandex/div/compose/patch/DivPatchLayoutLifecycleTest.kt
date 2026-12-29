package com.yandex.div.compose.patch

import android.view.View
import android.widget.FrameLayout
import androidx.activity.ComponentActivity
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.ViewCompositionStrategy
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.yandex.div.compose.DivContext
import com.yandex.div.compose.divConfiguration
import com.yandex.div.test.model.data
import com.yandex.div.test.model.text
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.shadows.ShadowLooper
import kotlin.test.Test
import kotlin.test.assertEquals

@RunWith(AndroidJUnit4::class)
class DivPatchLayoutLifecycleTest {
    private val card = data(text(id = "target", text = "Before"))
    private val patch = replaceTarget(text(text = "After"))

    @Test
    fun `a pending callback runs only after a disposed card is laid out again`() {
        withAttachedComposeView { parent, view ->
            val divContext = DivContext(view.context, divConfiguration {})
            val coordinator = divContext.patchCoordinator(card)
            val positionedAtCompletion = mutableListOf<Boolean>()
            var replacementPositioned = false

            coordinator.applyPatch(patch) { positionedAtCompletion.add(replacementPositioned) }
            view.setCardContent(divContext)
            parent.layoutFrame()

            view.setContent {}
            view.disposeComposition()
            ShadowLooper.idleMainLooper()
            assertEquals(emptyList(), positionedAtCompletion)

            parent.removeView(view)
            val replacement = ComposeView(view.context).also(parent::addView)
            replacement.setCardContent(
                divContext,
                Modifier.onGloballyPositioned { replacementPositioned = true },
            )
            parent.layoutFrame()
            ShadowLooper.idleMainLooper()

            assertEquals(listOf(true), positionedAtCompletion)
        }
    }

    @Test
    fun `a retained composition completes only after a fresh layout when reattached`() {
        withAttachedComposeView { parent, view ->
            view.setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnViewTreeLifecycleDestroyed)
            val divContext = DivContext(view.context, divConfiguration {})
            val coordinator = divContext.patchCoordinator(card)
            val positionedAtCompletion = mutableListOf<Boolean>()
            var positioned = false

            coordinator.applyPatch(patch) { positionedAtCompletion.add(positioned) }
            view.setCardContent(divContext, Modifier.onGloballyPositioned { positioned = true })

            parent.removeView(view)
            view.visibility = View.GONE
            parent.addView(view)
            parent.layoutFrame()
            ShadowLooper.idleMainLooper()

            assertEquals(emptyList(), positionedAtCompletion)

            view.visibility = View.VISIBLE
            parent.layoutFrame()
            ShadowLooper.idleMainLooper()
            parent.layoutFrame()
            ShadowLooper.idleMainLooper()

            assertEquals(listOf(true), positionedAtCompletion)
        }
    }

    private fun ComposeView.setCardContent(
        divContext: DivContext,
        modifier: Modifier = Modifier,
    ) = setContent {
        CardContent(divContext, card, modifier)
    }

    private fun FrameLayout.layoutFrame() {
        val size = 200
        val measureSpec = View.MeasureSpec.makeMeasureSpec(size, View.MeasureSpec.EXACTLY)
        measure(measureSpec, measureSpec)
        layout(0, 0, size, size)
        viewTreeObserver.dispatchOnPreDraw()
    }

    private fun withAttachedComposeView(test: (FrameLayout, ComposeView) -> Unit) {
        Robolectric.buildActivity(ComponentActivity::class.java).setup().use { controller ->
            val activity = controller.get()
            val parent = FrameLayout(activity)
            activity.setContentView(parent)
            val view = ComposeView(activity).also(parent::addView)
            test(parent, view)
        }
    }
}
