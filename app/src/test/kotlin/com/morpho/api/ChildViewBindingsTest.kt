package com.morpho.api

import android.view.View
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.TextView
import com.morpho.core.vm.MorphoViewModel
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment

/**
 * Bindings declared on child views must apply to those views, keyed by the
 * compiler's per-node key (view id or tree path) - never to the inflated root.
 * Regression: MorphoEngine bound every node's declarations to the root view,
 * so child text bindings no-oped and a child's visibility binding hid the
 * whole layout.
 */
@RunWith(RobolectricTestRunner::class)
class ChildViewBindingsTest {
    private val ctx get() = RuntimeEnvironment.getApplication()

    private fun engine(): MorphoEngine {
        com.morpho.core.view.ViewFactoryRegistry.clear()
        com.morpho.core.view.BuiltinAdapters.registerAll(ctx)
        return MorphoEngine()
    }

    private fun layout(children: String): String =
        """{"version":1,"root":{"type":"LinearLayout","attributes":{"orientation":"vertical"},"children":[$children]}}"""

    @Test fun childTextBindingAppliesToChildNotRoot() {
        val json = layout("""{"type":"TextView","id":"title","attributes":{"text":"@{greeting}"}}""")
        val vm = MorphoViewModel().apply { setValue("greeting", "hello") }
        val container = FrameLayout(ctx)
        val view = engine().inflateWithBindings(container, json.byteInputStream(), "child-k1", vm).getOrThrow()
        val child = view.findViewById<TextView>(com.morpho.core.inflate.ViewInflator.stableViewId("title"))!!
        assertEquals("hello", child.text.toString())
        vm.setValue("greeting", "world")
        org.robolectric.Shadows.shadowOf(android.os.Looper.getMainLooper()).idle()
        assertEquals("world", child.text.toString())
    }

    @Test fun childVisibilityBindingDoesNotTouchRoot() {
        val json = layout("""{"type":"TextView","attributes":{"text":"x","visibility":"@{showChild}"}}""")
        val vm = MorphoViewModel().apply { setValue("showChild", false) }
        val container = FrameLayout(ctx)
        val view = engine().inflateWithBindings(container, json.byteInputStream(), "child-k2", vm).getOrThrow()
        val child = (view as LinearLayout).getChildAt(0)
        assertEquals(View.VISIBLE, view.visibility)
        assertEquals(View.GONE, child.visibility)
        vm.setValue("showChild", true)
        org.robolectric.Shadows.shadowOf(android.os.Looper.getMainLooper()).idle()
        assertEquals(View.VISIBLE, child.visibility)
    }

    @Test fun siblingBindingsDoNotOverwriteEachOther() {
        val json = layout(
            """{"type":"TextView","attributes":{"text":"@{first}"}},""" +
            """{"type":"TextView","attributes":{"text":"@{second}"}}"""
        )
        val vm = MorphoViewModel().apply { setValue("first", "one"); setValue("second", "two") }
        val container = FrameLayout(ctx)
        val view = engine().inflateWithBindings(container, json.byteInputStream(), "child-k3", vm).getOrThrow() as LinearLayout
        assertEquals("one", (view.getChildAt(0) as TextView).text.toString())
        assertEquals("two", (view.getChildAt(1) as TextView).text.toString())
    }

    @Test fun twoWayBindingOnChildWritesBackFromChild() {
        val json = layout("""{"type":"EditText","id":"nameInput","attributes":{"text":"@={userName}"}}""")
        val vm = MorphoViewModel()
        val container = FrameLayout(ctx)
        val view = engine().inflateWithBindings(container, json.byteInputStream(), "child-k4", vm).getOrThrow()
        val edit = view.findViewById<EditText>(com.morpho.core.inflate.ViewInflator.stableViewId("nameInput"))!!
        edit.setText("omar")
        assertEquals("omar", vm.getValue("userName"))
    }
}
