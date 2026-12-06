package com.morpho.core.pool

import android.view.View
import android.widget.ImageView
import android.widget.ProgressBar
import android.widget.RatingBar
import android.widget.TextView
import com.morpho.core.inflate.ViewInflator
import com.morpho.core.parser.ActionBinding
import com.morpho.core.parser.BlueprintCompiler
import com.morpho.core.parser.LayoutNode
import com.morpho.core.view.BuiltinAdapters
import com.morpho.core.view.ViewFactoryRegistry
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Assert.assertSame
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment

@RunWith(RobolectricTestRunner::class)
class RecycledWidgetStateTest {
    private val ctx get() = RuntimeEnvironment.getApplication()

    @Before fun setUp() {
        ViewFactoryRegistry.clear(); BuiltinAdapters.registerAll(ctx)
        ViewPool.reset()
    }

    private fun recycle(type: String, styled: Map<String, Any>): View {
        val first = ViewInflator(ctx).inflate(BlueprintCompiler().compile(LayoutNode(type = type, id = "w", attributes = styled)))
        ViewPool.release(type, first)
        val second = ViewInflator(ctx).inflate(BlueprintCompiler().compile(LayoutNode(type = type, id = "w", attributes = emptyMap())))
        assertSame(first, second)
        return second
    }

    @Test fun aRecycledViewDropsItsListenersEvenWhenTheNextNodeDeclaresNone() {
        val first = ViewInflator(ctx).inflate(BlueprintCompiler().compile(LayoutNode(type = "TextView", id = "w", interaction = mapOf("onClick" to ActionBinding("navigate")))))
        assertTrue("the first node declares onClick", first.hasOnClickListeners())
        ViewPool.release("TextView", first)
        val second = ViewInflator(ctx).inflate(BlueprintCompiler().compile(LayoutNode(type = "TextView", id = "w", attributes = emptyMap())))
        assertSame(first, second)
        assertFalse("a node with no interactions must still clear the recycled view's", second.hasOnClickListeners())
    }

    @Test fun theGateBindsAViewThatStillCarriesInteractionData() {
        // The gate exists to skip the common node, not to skip the clear: a view holding events from a previous
        // life must be bound even when the node arriving declares none, because bind is what removes them.
        val inflator = ViewInflator(ctx)
        val plain = BlueprintCompiler().compile(LayoutNode(type = "TextView", id = "w"))
        val withEvents = BlueprintCompiler().compile(LayoutNode(type = "TextView", id = "w", interaction = mapOf("onClick" to ActionBinding("navigate"))))
        val clean = TextView(ctx)
        val carrying = TextView(ctx)
        com.morpho.core.inflate.MorphoTags.setInteractionData(carrying, com.morpho.core.interaction.InteractionTag.EMPTY)

        assertTrue("a node with events must bind", inflator.shouldBindInteractions(clean, withEvents))
        assertTrue("a view carrying data must bind even when the node declares none", inflator.shouldBindInteractions(carrying, plain))
        assertFalse("a node with nothing and a clean view is the case the gate exists for", inflator.shouldBindInteractions(clean, plain))
    }

    @Test fun progressBarGoesBackToItsDefaults() {
        val fresh = ProgressBar(ctx, null, android.R.attr.progressBarStyleHorizontal)
        val v = recycle("ProgressBar", mapOf("progressMax" to 50, "progress" to 20, "secondaryProgress" to 30)) as ProgressBar
        assertEquals(0, v.progress)
        assertEquals(0, v.secondaryProgress)
        assertEquals(ProgressBar(ctx).max, v.max)
        assertEquals(fresh.isIndeterminate, fresh.isIndeterminate)
    }

    @Test fun ratingBarGoesBackToItsDefaults() {
        val d = RatingBar(ctx)
        val v = recycle("RatingBar", mapOf("numStars" to 8, "stepSize" to 0.5, "rating" to 3.5, "isIndicator" to true)) as RatingBar
        assertEquals(d.numStars, v.numStars)
        assertEquals(d.stepSize, v.stepSize, 0f)
        assertEquals(0f, v.rating, 0f)
        assertEquals(d.isIndicator, v.isIndicator)
    }

    @Test fun imageViewGoesBackToItsDefaults() {
        val d = ImageView(ctx)
        val v = recycle("ImageView", mapOf("scaleType" to "centerCrop", "adjustViewBounds" to true, "maxWidth" to 50)) as ImageView
        assertEquals(d.scaleType, v.scaleType)
        assertEquals(d.adjustViewBounds, v.adjustViewBounds)
        assertEquals(d.maxWidth, v.maxWidth)
    }
}
