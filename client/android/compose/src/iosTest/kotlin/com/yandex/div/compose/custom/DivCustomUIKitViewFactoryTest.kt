package com.yandex.div.compose.custom

import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Density
import kotlinx.cinterop.CValue
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.readValue
import kotlinx.cinterop.useContents
import platform.CoreGraphics.CGRectZero
import platform.CoreGraphics.CGSize
import platform.CoreGraphics.CGSizeMake
import platform.UIKit.NSLayoutConstraint
import platform.UIKit.UIView
import kotlin.test.Test
import kotlin.test.assertEquals

/**
 * Covers the size of a `wrap_content` view only. The factory itself is not composed here:
 * `UIKitView` needs the interop container of a UIKit host, which a test scene does not provide.
 */
@OptIn(ExperimentalForeignApi::class)
class DivCustomUIKitViewFactoryTest {

    @Test
    fun `constraints of view with Auto Layout size are kept`() {
        val view = IntrinsicSizeView(width = 70.0, height = 30.0)
        val constraints = Constraints(maxWidth = 1080, maxHeight = 2184)

        val resolved = resolveConstraints(view, constraints)

        assertEquals(constraints, resolved)
    }

    @Test
    fun `view without Auto Layout size takes sizeThatFits`() {
        val view = FrameBasedView { CGSizeMake(90.0, 40.0) }
        val constraints = Constraints(maxWidth = 1080, maxHeight = 2184)

        val resolved = resolveConstraints(view, constraints)

        assertEquals(Constraints.fixed(width = 270, height = 120), resolved)
    }

    @Test
    fun `height of view without Auto Layout size depends on fixed width`() {
        val view = FrameBasedView { available ->
            available.useContents { CGSizeMake(width, width / 2) }
        }
        val constraints = Constraints(minWidth = 300, maxWidth = 300, maxHeight = 2184)

        val resolved = resolveConstraints(view, constraints)

        assertEquals(Constraints.fixed(width = 300, height = 150), resolved)
    }

    @Test
    fun `view that takes all available space gets no size in unbounded axis`() {
        val view = FrameBasedView { it }
        val constraints = Constraints(minWidth = 30, maxWidth = 600)

        val resolved = resolveConstraints(view, constraints)

        assertEquals(Constraints.fixed(width = 600, height = 0), resolved)
    }

    @Test
    fun `size that constraints cannot hold is limited`() {
        val view = FrameBasedView { CGSizeMake(100.0, 100_000.0) }

        val resolved = resolveConstraints(view, Constraints())

        assertEquals(Constraints.fixed(width = 300, height = MAX_CONSTRAINTS_SIZE), resolved)
    }

    /**
     * Resolves the constraints of the view in the state `UIKitView` measures it in:
     * pinned with Auto Layout to the edges of a host view.
     */
    private fun resolveConstraints(view: UIView, constraints: Constraints): Constraints {
        val host = UIView(frame = CGRectZero.readValue())
        host.addSubview(view)
        view.translatesAutoresizingMaskIntoConstraints = false
        NSLayoutConstraint.activateConstraints(
            listOf(
                view.leftAnchor.constraintEqualToAnchor(host.leftAnchor),
                view.rightAnchor.constraintEqualToAnchor(host.rightAnchor),
                view.topAnchor.constraintEqualToAnchor(host.topAnchor),
                view.bottomAnchor.constraintEqualToAnchor(host.bottomAnchor),
            )
        )
        return Density(3f).resolveConstraints(view, constraints)
    }

    private companion object {
        /**
         * The largest size of one axis that `Constraints` can hold.
         */
        const val MAX_CONSTRAINTS_SIZE = 262142
    }
}

/**
 * A view sized by Auto Layout, like `UILabel`.
 */
@OptIn(ExperimentalForeignApi::class)
private class IntrinsicSizeView(
    private val width: Double,
    private val height: Double,
) : UIView(frame = CGRectZero.readValue()) {

    override fun intrinsicContentSize(): CValue<CGSize> = CGSizeMake(width, height)
}

/**
 * A view with manual layout: it has no intrinsic size and no constraints.
 */
@OptIn(ExperimentalForeignApi::class)
private class FrameBasedView(
    private val fittingSize: (available: CValue<CGSize>) -> CValue<CGSize>,
) : UIView(frame = CGRectZero.readValue()) {

    override fun sizeThatFits(size: CValue<CGSize>): CValue<CGSize> = fittingSize(size)
}
