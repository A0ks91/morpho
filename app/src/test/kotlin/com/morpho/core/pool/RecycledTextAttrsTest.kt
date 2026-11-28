package com.morpho.core.pool

import android.widget.TextView
import com.morpho.core.inflate.ViewInflator
import com.morpho.core.parser.BlueprintCompiler
import com.morpho.core.parser.LayoutNode
import com.morpho.core.view.BuiltinAdapters
import com.morpho.core.view.ViewFactoryRegistry
import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment

@RunWith(RobolectricTestRunner::class)
class RecycledTextAttrsTest {
    @Test fun aRecycledTextViewDoesNotKeepTextAttrsOfItsPreviousLayout() {
        val ctx = RuntimeEnvironment.getApplication()
        ViewFactoryRegistry.clear(); BuiltinAdapters.registerAll(ctx)
        ViewPool.reset()
        val styled = BlueprintCompiler().compile(
            LayoutNode(type = "TextView", id = "t", attributes = mapOf(
                "text" to "a", "maxLines" to 1, "maxLength" to 3, "hint" to "h", "ellipsize" to "end",
                "textAllCaps" to true, "letterSpacing" to 0.5, "minLines" to 1)))
        val first = ViewInflator(ctx).inflate(styled) as TextView
        val defaultMax = TextView(ctx).maxLines
        val defaultSpacing = TextView(ctx).letterSpacing
        assertEquals(1, first.maxLines)
        ViewPool.release("TextView", first)
        val plain = BlueprintCompiler().compile(LayoutNode(type = "TextView", id = "t", attributes = mapOf("text" to "b")))
        val second = ViewInflator(ctx).inflate(plain) as TextView
        assertSame(first, second)
        assertEquals(defaultMax, second.maxLines)
        assertEquals(0, second.filters.size)
        assertEquals("", second.hint?.toString() ?: "")
        assertEquals(null, second.ellipsize)
        assertEquals(defaultSpacing, second.letterSpacing, 0f)
    }
}
