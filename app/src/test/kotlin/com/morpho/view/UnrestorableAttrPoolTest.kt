package com.morpho.view

import android.content.Context
import android.view.View
import com.morpho.core.inflate.ViewInflator
import com.morpho.core.parser.BlueprintCompiler
import com.morpho.core.parser.LayoutNode
import com.morpho.core.pool.ViewPool
import com.morpho.core.view.BuiltinAdapters
import com.morpho.view.adapter.PostChildrenAttrs
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertNotSame
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment

/**
 * An attribute whose original value cannot be read back and that has no clear cannot be undone by a reset, so the
 * view that took it must not be pooled: otherwise the next screen reusing the view keeps that value.
 */
@RunWith(RobolectricTestRunner::class)
class UnrestorableAttrPoolTest {
    private lateinit var context: Context

    @Before fun setUp() {
        context = android.view.ContextThemeWrapper(RuntimeEnvironment.getApplication(), com.google.android.material.R.style.Theme_Material3_DayNight)
        BuiltinAdapters.registerAll(context)
        ViewPool.reset()
    }

    private fun inflate(node: LayoutNode): View = ViewInflator(context).inflate(BlueprintCompiler().compile(node))

    @Test fun aSpinnerPromptIsClearedOnResetSoTheViewIsReused() {
        val spinner = inflate(LayoutNode(type = "Spinner", attributes = mapOf("prompt" to "Choose one"))) as android.widget.Spinner
        assertFalse("a prompt can be cleared, so the view stays poolable", PostChildrenAttrs.isUnpoolable(spinner))
        ViewPool.release("Spinner", spinner)
        val next = ViewPool.acquire(context, "Spinner") as android.widget.Spinner
        assertSame("the same view comes back", spinner, next)
        assertNull("and the old prompt is gone", next.prompt)
    }

    @Test fun rowsWithAGetterFieldOrClearKeepTheViewPoolable() {
        val cases =
            listOf(
                "TabLayout" to mapOf("tabPadding" to 8, "tabMinWidth" to 40),
                "FloatingActionButton" to mapOf("maxImageSize" to 30),
                "MaterialToolbar" to mapOf("titleTextAppearance" to "@style/TextAppearance.Material3.BodyLarge"),
                "TextInputLayout" to mapOf("counterTextAppearance" to "@style/TextAppearance.Material3.BodyLarge"),
            )
        for ((type, attrs) in cases) {
            val v = inflate(LayoutNode(type = type, attributes = attrs))
            assertFalse("$type with $attrs", PostChildrenAttrs.isUnpoolable(v))
        }
    }

    @Test fun aFabSizeComesBackOnReset() {
        val fab = inflate(LayoutNode(type = "FloatingActionButton")) as com.google.android.material.floatingactionbutton.FloatingActionButton
        val field = com.google.android.material.floatingactionbutton.FloatingActionButton::class.java.getDeclaredField("maxImageSize").also { it.isAccessible = true }
        val original = field.getInt(fab)
        ViewPool.release("FloatingActionButton", fab)
        val used = inflate(LayoutNode(type = "FloatingActionButton", attributes = mapOf("maxImageSize" to 99))) as com.google.android.material.floatingactionbutton.FloatingActionButton
        assertEquals(99, field.getInt(used))
        ViewPool.release("FloatingActionButton", used)
        val next = ViewPool.acquire(context, "FloatingActionButton") as com.google.android.material.floatingactionbutton.FloatingActionButton
        assertEquals("reset puts the original size back", original, field.getInt(next))
    }

    @Test fun aRowWithNoWayToReadOrClearStillMakesTheViewUnpoolable() {
        // TextInputLayout has no getter for the hint text appearance, so a reset cannot undo it.
        val til = inflate(LayoutNode(type = "TextInputLayout", attributes = mapOf("hintTextAppearance" to "@style/TextAppearance.Material3.BodyLarge")))
        assertTrue(PostChildrenAttrs.isUnpoolable(til))
        ViewPool.release("TextInputLayout", til)
        assertNotSame(til, ViewPool.acquire(context, "TextInputLayout"))
    }

    @Test fun aSpinnerWithOnlyRestorableAttrsIsStillPooled() {
        val spinner = inflate(LayoutNode(type = "Spinner", attributes = mapOf("entries" to "a,b")))
        assertFalse(PostChildrenAttrs.isUnpoolable(spinner))
    }

    @Test fun anAttrWithAGetterAndClearStaysPoolable() {
        // tooltipText has both a getter and a clear, so a reset puts it back and the view can be reused.
        val text = inflate(LayoutNode(type = "TextView", attributes = mapOf("text" to "x", "tooltipText" to "tip")))
        assertFalse(PostChildrenAttrs.isUnpoolable(text))
    }
}
