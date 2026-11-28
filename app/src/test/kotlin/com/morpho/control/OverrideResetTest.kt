package com.morpho.control

import android.widget.TextView
import com.morpho.core.inflate.ViewInflator
import com.morpho.core.parser.BlueprintCompiler
import com.morpho.core.parser.LayoutNode
import com.morpho.core.pool.ViewPool
import com.morpho.core.view.BuiltinAdapters
import com.morpho.core.view.ViewFactoryRegistry
import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment

@RunWith(RobolectricTestRunner::class)
class OverrideResetTest {
    @Test fun aRecycledViewDoesNotKeepValuesSetOnItsPreviousScreen() {
        val ctx = RuntimeEnvironment.getApplication()
        ViewFactoryRegistry.clear(); BuiltinAdapters.registerAll(ctx)
        ViewPool.reset()
        val bp = BlueprintCompiler().compile(LayoutNode(type = "TextView", id = "t", attributes = mapOf("text" to "a")))
        val first = ViewInflator(ctx).inflate(bp) as TextView
        MorphoView.set(first, "text", "b")
        ViewPool.release("TextView", first)
        val second = ViewInflator(ctx).inflate(bp) as TextView
        assertSame("the pool should hand the same view back", first, second)
        assertEquals("a", MorphoView.get(second, "text"))
        ViewPool.reset()
    }
}
