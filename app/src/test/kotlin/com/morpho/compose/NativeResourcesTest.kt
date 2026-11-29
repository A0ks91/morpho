package com.morpho.compose

import com.morpho.compose.nativeui.NativeResourcesForTest
import com.morpho.core.parser.LayoutNode
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment

@RunWith(RobolectricTestRunner::class)
class NativeResourcesTest {
    private val ctx get() = RuntimeEnvironment.getApplication()

    @Test fun resolvesStringFromAnyPackageAndKeepsUntouchedNodes() {
        val kid = LayoutNode(type = "TextView", attributes = mapOf("text" to "plain"))
        val node =
            LayoutNode(
                type = "TextView",
                attributes = mapOf("text" to "@android:string/cancel", "hint" to "@string/missing_xyz"),
                children = listOf(kid),
            )
        val out = NativeResourcesForTest.resolve(ctx, node)
        assertEquals(ctx.getString(android.R.string.cancel), out.attributes!!["text"])
        assertEquals("@string/missing_xyz", out.attributes!!["hint"])
        assertSame(kid, out.children!![0])
        val same = LayoutNode(type = "Space", attributes = mapOf("a" to "b"))
        assertSame(same, NativeResourcesForTest.resolve(ctx, same))
    }
}
