package com.morpho.view

import androidx.viewpager2.widget.ViewPager2
import com.morpho.core.inflate.ViewInflator
import com.morpho.core.parser.BlueprintCompiler
import com.morpho.core.parser.LayoutNode
import com.morpho.core.view.BuiltinAdapters
import com.morpho.core.view.ViewFactoryRegistry
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment

@RunWith(RobolectricTestRunner::class)
class ViewPager2AttrsTest {
    private fun pager(attrs: Map<String, Any>): ViewPager2 {
        val ctx = RuntimeEnvironment.getApplication()
        ViewFactoryRegistry.clear()
        BuiltinAdapters.registerAll(ctx)
        return ViewInflator(ctx).inflate(BlueprintCompiler().compile(LayoutNode(type = "ViewPager2", attributes = attrs))) as ViewPager2
    }

    @Test fun userInputEnabledTurnsSwipingOffAndDefaultsOn() {
        assertTrue(pager(emptyMap()).isUserInputEnabled)
        assertFalse(pager(mapOf("userInputEnabled" to false)).isUserInputEnabled)
        assertTrue(pager(mapOf("userInputEnabled" to true)).isUserInputEnabled)
    }
}
