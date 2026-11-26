package com.morpho.view.adapter

import android.view.ViewGroup
import com.morpho.core.inflate.ViewInflator
import com.morpho.core.parser.BlueprintCompiler
import com.morpho.core.parser.LayoutNode
import com.morpho.core.view.BuiltinAdapters
import com.morpho.core.view.ViewFactoryRegistry
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment

@RunWith(RobolectricTestRunner::class)
class AnimateLayoutChangesTest {
    private fun inflate(type: String, attrs: Map<String, Any>): ViewGroup {
        val ctx = RuntimeEnvironment.getApplication()
        ViewFactoryRegistry.clear(); BuiltinAdapters.registerAll(ctx)
        return ViewInflator(ctx).inflate(BlueprintCompiler().compile(LayoutNode(type = type, attributes = attrs))) as ViewGroup
    }

    @Test fun onAndOff() {
        assertNotNull(inflate("LinearLayout", mapOf("animateLayoutChanges" to true)).layoutTransition)
        assertNull(inflate("FrameLayout", mapOf("animateLayoutChanges" to false)).layoutTransition)
        assertNull(inflate("LinearLayout", emptyMap()).layoutTransition)
    }
}
