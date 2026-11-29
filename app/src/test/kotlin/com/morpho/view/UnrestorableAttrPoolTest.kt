package com.morpho.view

import android.content.Context
import android.view.View
import com.morpho.core.inflate.ViewInflator
import com.morpho.core.parser.BlueprintCompiler
import com.morpho.core.parser.LayoutNode
import com.morpho.core.pool.ViewPool
import com.morpho.core.view.BuiltinAdapters
import com.morpho.view.adapter.PostChildrenAttrs
import org.junit.Assert.assertFalse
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
        context = RuntimeEnvironment.getApplication()
        BuiltinAdapters.registerAll(context)
        ViewPool.reset()
    }

    private fun inflate(node: LayoutNode): View = ViewInflator(context).inflate(BlueprintCompiler().compile(node))

    @Test fun aSpinnerPromptMakesTheViewUnpoolable() {
        val spinner = inflate(LayoutNode(type = "Spinner", attributes = mapOf("prompt" to "Choose one")))
        assertTrue("a prompt has no getter to reset it", PostChildrenAttrs.isUnpoolable(spinner))
        ViewPool.release("Spinner", spinner)
        val next = ViewPool.acquire(context, "Spinner")
        assertNotSame("a view that cannot be reset must not come back", spinner, next)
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
