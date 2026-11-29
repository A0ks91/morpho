package com.morpho.view

import android.view.View
import android.widget.LinearLayout
import android.widget.TextView
import com.morpho.core.parser.BlueprintCompiler
import com.morpho.core.parser.LayoutNode
import com.morpho.core.inflate.ViewInflator
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment

/** The debug manifest sets supportsRtl, so these assert real mirrored geometry, not a stored flag. */
@RunWith(RobolectricTestRunner::class)
class RtlViewTest {
    private val ctx = RuntimeEnvironment.getApplication()

    // Do not depend on an earlier test class having registered the adapters in this JVM.
    @org.junit.Before fun registerAdapters() {
        com.morpho.core.view.ViewFactoryRegistry.clear()
        com.morpho.core.view.BuiltinAdapters.registerAll(ctx)
    }

    private fun inflate(node: LayoutNode) = ViewInflator(ctx).inflate(BlueprintCompiler().compile(node))
    private fun layout(v: View, w: Int = 400) {
        v.measure(View.MeasureSpec.makeMeasureSpec(w, View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(200, View.MeasureSpec.AT_MOST))
        v.layout(0, 0, v.measuredWidth, v.measuredHeight)
    }
    private fun t(text: String, attrs: Map<String, Any> = emptyMap(), lp: Map<String, Any>? = null) =
        LayoutNode(type = "TextView", attributes = mapOf<String, Any>("text" to text) + attrs, layoutParams = lp)
    private fun row(dir: String, vararg kids: LayoutNode) = LayoutNode(type = "LinearLayout",
        attributes = mapOf("orientation" to "horizontal", "layoutDirection" to dir),
        layoutParams = mapOf("width" to "match_parent"), children = kids.toList())

    @Test fun rowIsMirroredInRtl() {
        val ltr = inflate(row("ltr", t("a"), t("b"))) as LinearLayout; layout(ltr)
        val rtl = inflate(row("rtl", t("a"), t("b"))) as LinearLayout; layout(rtl)
        assertTrue(ltr.getChildAt(0).left < ltr.getChildAt(1).left)
        assertEquals(View.LAYOUT_DIRECTION_RTL, rtl.layoutDirection)
        assertTrue("first child must be on the right in RTL", rtl.getChildAt(0).left > rtl.getChildAt(1).left)
        assertEquals(400, rtl.getChildAt(0).right)
    }

    @Test fun marginStartFlips() {
        fun x(dir: String): Int {
            val r = inflate(row(dir, t("a", lp = mapOf("marginStart" to "30px")))) as LinearLayout; layout(r)
            return r.getChildAt(0).let { if (dir == "rtl") 400 - it.right else it.left }
        }
        assertEquals(30, x("ltr")); assertEquals(30, x("rtl"))
    }

    @Test fun layoutMarginStartAttributeFlips() {
        fun x(dir: String): Int {
            val r = inflate(row(dir, t("a", attrs = mapOf<String, Any>("layoutMarginStart" to "30px")))) as LinearLayout
            layout(r)
            return r.getChildAt(0).let { if (dir == "rtl") 400 - it.right else it.left }
        }
        assertEquals(30, x("ltr"))
        assertEquals(30, x("rtl"))
    }

    @Test fun paddingStartFlips() {
        val r = inflate(LayoutNode(type = "FrameLayout", attributes = mapOf("layoutDirection" to "rtl", "paddingStart" to "20px"),
            layoutParams = mapOf("width" to "match_parent"), children = listOf(t("a", lp = mapOf("width" to "match_parent"), attrs = emptyMap())))) 
        layout(r)
        assertEquals(20, r.paddingRight); assertEquals(0, r.paddingLeft)
    }

    private fun tv(dir: String, attrs: Map<String, Any>) =
        inflate(LayoutNode(type = "TextView", attributes = mapOf<String, Any>("text" to "x", "layoutDirection" to dir) + attrs)) as TextView

    @Test fun drawableStartIsRightInRtlAndLeftInLtr() {
        val a = mapOf<String, Any>("drawableStart" to "@android:drawable/ic_menu_add", "drawablePadding" to "6px")
        val ltr = tv("ltr", a); val rtl = tv("rtl", a)
        assertNotNull(ltr.compoundDrawables[0]); assertNull(ltr.compoundDrawables[2])
        assertNotNull(rtl.compoundDrawables[2]); assertNull(rtl.compoundDrawables[0])
        assertNotNull(rtl.compoundDrawablesRelative[0])
    }

    @Test fun drawableLeftStaysLeftInRtl() {
        val rtl = tv("rtl", mapOf("drawableLeft" to "@android:drawable/ic_menu_add"))
        assertNotNull(rtl.compoundDrawables[0]); assertNull(rtl.compoundDrawables[2])
    }

    @Test fun drawablePaddingApplies() {
        assertEquals(6, tv("ltr", mapOf("drawableEnd" to "@android:drawable/ic_menu_add", "drawablePadding" to "6px")).compoundDrawablePadding)
    }
}
