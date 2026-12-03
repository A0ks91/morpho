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

    private val style = "@style/TextAppearance.Material3.BodyLarge"

    @Test fun textAppearancesWithNoGetterAreRestoredFromTheDefaultStyle() {
        val cases =
            listOf(
                "TextInputLayout" to mapOf("hintTextAppearance" to style, "errorTextAppearance" to style, "helperTextTextAppearance" to style, "prefixTextAppearance" to style, "suffixTextAppearance" to style),
                "CollapsingToolbarLayout" to mapOf("collapsedTitleTextAppearance" to style, "expandedTitleTextAppearance" to style, "collapsedSubtitleTextAppearance" to style, "expandedSubtitleTextAppearance" to style),
                "NavigationView" to mapOf("itemTextAppearance" to style),
                "BottomNavigationView" to mapOf("labelFontScalingEnabled" to false),
            )
        for ((type, attrs) in cases) {
            val v = inflate(LayoutNode(type = type, attributes = attrs))
            assertFalse("$type with $attrs", PostChildrenAttrs.isUnpoolable(v))
        }
    }

    @Test fun anErrorAppearanceComesBackOnReset() {
        val field = Class.forName("com.google.android.material.textfield.IndicatorViewController").getDeclaredField("errorTextAppearance").also { it.isAccessible = true }
        val ctl = com.google.android.material.textfield.TextInputLayout::class.java.getDeclaredField("indicatorViewController").also { it.isAccessible = true }
        fun read(v: View) = field.getInt(ctl.get(v))
        val first = inflate(LayoutNode(type = "TextInputLayout"))
        val original = read(first)
        ViewPool.release("TextInputLayout", first)
        val used = inflate(LayoutNode(type = "TextInputLayout", attributes = mapOf("errorTextAppearance" to style)))
        assertTrue(read(used) != original)
        ViewPool.release("TextInputLayout", used)
        val next = ViewPool.acquire(context, "TextInputLayout")!!
        assertEquals(original, read(next))
    }

    @Test fun aBottomBarLabelScalingComesBackOnReset() {
        val first = inflate(LayoutNode(type = "BottomNavigationView")) as com.google.android.material.navigation.NavigationBarView
        val original = first.scaleLabelTextWithFont
        ViewPool.release("BottomNavigationView", first)
        val used = inflate(LayoutNode(type = "BottomNavigationView", attributes = mapOf("labelFontScalingEnabled" to !original))) as com.google.android.material.navigation.NavigationBarView
        assertEquals(!original, used.scaleLabelTextWithFont)
        ViewPool.release("BottomNavigationView", used)
        val next = ViewPool.acquire(context, "BottomNavigationView") as com.google.android.material.navigation.NavigationBarView
        assertEquals(original, next.scaleLabelTextWithFont)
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

    @Test fun anActiveBoldDefaultComesBackOnReset() {
        fun bold(v: View): Boolean {
            val menu = (v as com.google.android.material.navigation.NavigationBarView).menuView
            var c: Class<*>? = menu.javaClass
            while (c != null) {
                val f = runCatching { c.getDeclaredField("itemTextAppearanceActiveBoldEnabled") }.getOrNull()
                if (f != null) {
                    f.isAccessible = true
                    return f.getBoolean(menu)
                }
                c = c.superclass
            }
            error("itemTextAppearanceActiveBoldEnabled not found on ${menu.javaClass.name}")
        }
        val first = inflate(LayoutNode(type = "BottomNavigationView"))
        val original = bold(first)
        ViewPool.release("BottomNavigationView", first)
        val used = inflate(LayoutNode(type = "BottomNavigationView", attributes = mapOf("itemTextAppearanceActiveBoldEnabled" to !original)))
        assertEquals(!original, bold(used))
        ViewPool.release("BottomNavigationView", used)
        assertEquals("the theme default, not a hard-coded false", original, bold(ViewPool.acquire(context, "BottomNavigationView")!!))
    }
}
