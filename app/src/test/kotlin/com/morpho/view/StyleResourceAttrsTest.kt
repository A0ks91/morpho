package com.morpho.view

import android.view.ContextThemeWrapper
import android.view.View
import android.widget.TextView
import com.google.android.material.card.MaterialCardView
import com.morpho.core.inflate.ViewInflator
import com.morpho.core.parser.BlueprintCompiler
import com.morpho.core.parser.MoshiStreamingParser
import com.morpho.core.view.BuiltinAdapters
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment

@RunWith(RobolectricTestRunner::class)
class StyleResourceAttrsTest {
    private val ctx = ContextThemeWrapper(RuntimeEnvironment.getApplication(), com.google.android.material.R.style.Theme_Material3_DayNight)
    init { BuiltinAdapters.registerAll(ctx) }

    private fun inflate(type: String, attrs: String): View {
        val json = """{"version":1,"root":{"type":"$type","attributes":{$attrs},"layoutParams":{"width":"match_parent","height":"wrap_content"}}}"""
        return ViewInflator(ctx).inflate(BlueprintCompiler().compile(MoshiStreamingParser().parse(json.byteInputStream())))
    }

    @Test fun textAppearanceAppliesTheStyle() {
        val plain = inflate("TextView", "\"text\":\"a\"") as TextView
        val styled = inflate("TextView", "\"text\":\"a\",\"textAppearance\":\"@style/TextAppearance.Material3.HeadlineLarge\"") as TextView
        assertNotEquals(plain.textSize, styled.textSize)
    }

    @Test fun badStyleReferenceIsIgnored() {
        val tv = inflate("TextView", "\"text\":\"a\",\"textAppearance\":\"@style/NoSuchStyle\"") as TextView
        assertEquals("a", tv.text.toString())
    }

    @Test fun shapeAppearanceAndOverlayApply() {
        val card = inflate("MaterialCardView", "\"shapeAppearance\":\"@style/ShapeAppearance.Material3.Corner.ExtraLarge\"") as MaterialCardView
        val base = inflate("MaterialCardView", "\"shapeAppearanceOverlay\":\"@style/ShapeAppearance.Material3.Corner.None\"") as MaterialCardView
        assertNotEquals(card.shapeAppearanceModel.topLeftCornerSize.getCornerSize(android.graphics.RectF(0f, 0f, 1000f, 1000f)), base.shapeAppearanceModel.topLeftCornerSize.getCornerSize(android.graphics.RectF(0f, 0f, 1000f, 1000f)))
    }

    @Test fun poolResetRestoresOriginalTextAndShape() {
        com.morpho.core.pool.ViewPool.reset()
        val tv = com.morpho.core.pool.ViewPool.acquire(ctx, "TextView") as TextView
        val orig = tv.textSize
        val ad = com.morpho.core.view.ViewFactoryRegistry.getAdapterOrFallback("TextView")!!
        @Suppress("UNCHECKED_CAST") val a = ad as com.morpho.view.adapter.ViewAdapter<View>
        val bp = BlueprintCompiler().compile(MoshiStreamingParser().parse("""{"version":1,"root":{"type":"TextView","attributes":{"textAppearance":"@style/TextAppearance.Material3.HeadlineLarge"},"layoutParams":{"width":"wrap_content","height":"wrap_content"}}}""".byteInputStream()))
        a.applyAttributes(tv, bp)
        assertNotEquals(orig, tv.textSize)
        com.morpho.core.pool.ViewPool.release("TextView", tv)
        val again = com.morpho.core.pool.ViewPool.acquire(ctx, "TextView") as TextView
        assertEquals(orig, again.textSize, 0.01f)
    }

    @Test fun navigationViewItemShapeAppearanceBuildsItemBackground() {
        val plain = inflate("NavigationView", "\"menuItems\":\"A,B\"") as com.google.android.material.navigation.NavigationView
        val shaped = inflate("NavigationView", "\"itemShapeAppearance\":\"@style/ShapeAppearance.Material3.Corner.Large\"") as com.google.android.material.navigation.NavigationView
        assertNotEquals(plain.itemBackground, shaped.itemBackground)
        assertEquals(true, shaped.itemBackground != null)
    }
}
