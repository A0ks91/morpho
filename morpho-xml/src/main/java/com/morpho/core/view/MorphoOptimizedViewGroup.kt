package com.morpho.core.view
import androidx.core.view.isVisible

import android.content.Context
import android.graphics.Canvas
import android.graphics.Rect
import android.os.Build
import android.view.View
import android.widget.FrameLayout
import com.morpho.core.util.isTrulyOpaque

/**
 * A FrameLayout that optimizes drawing by clipping regions of children
 * that are covered by opaque siblings on top of them.
 */
public class MorphoOptimizedViewGroup(
    context: Context,
) : FrameLayout(context) {
    private val clipRect = Rect()
    private val childRect = Rect()
    private val siblingRect = Rect()

    override fun drawChild(
        canvas: Canvas,
        child: View,
        drawingTime: Long,
    ): Boolean {
        val count = childCount
        val childIndex = indexOfChild(child)

        // If there are views on top of this one, check if they are opaque
        var clipped = false
        val saveCount =
            if (childIndex < count - 1) {
                var sc = -1
                for (i in childIndex + 1 until count) {
                    val sibling = getChildAt(i)
                    if (sibling.isVisible && sibling.isTrulyOpaque) {
                        // Sibling is opaque, get its bounds relative to us
                        siblingRect.set(sibling.left, sibling.top, sibling.right, sibling.bottom)
                        childRect.set(child.left, child.top, child.right, child.bottom)

                        if (Rect.intersects(siblingRect, childRect)) {
                            // clipOutRect needs API 26; minSdk is 24, and an
                            // unguarded call is a NoSuchMethodError on first draw
                            // (review round 1 #17). On older APIs skip the
                            // optimization - drawing stays correct without it.
                            if (Build.VERSION.SDK_INT >= 26) {
                                if (sc == -1) sc = canvas.save()
                                canvas.clipOutRect(siblingRect)
                                clipped = true
                            }
                        }
                    }
                }
                sc
            } else {
                -1
            }

        val result = super.drawChild(canvas, child, drawingTime)

        if (clipped && saveCount != -1) {
            canvas.restoreToCount(saveCount)
        }

        return result
    }
}
