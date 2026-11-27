package com.morpho.core.pool

import android.view.ContextThemeWrapper
import com.google.android.material.button.MaterialButton
import com.morpho.core.view.BuiltinAdapters
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertSame
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment

/** A reused MaterialButton keeps its Material look: reset must not leave it with no background. */
@RunWith(RobolectricTestRunner::class)
class ViewPoolMaterialBackgroundTest {
    private val ctx = ContextThemeWrapper(RuntimeEnvironment.getApplication(), com.google.android.material.R.style.Theme_Material3_DayNight)

    @Before fun setUp() {
        BuiltinAdapters.registerAll(ctx)
        ViewPool.reset()
    }

    @Test fun untouchedButtonKeepsItsBackground() {
        val b = ViewPool.acquire(ctx, "MaterialButton") as MaterialButton
        val original = b.background
        assertNotNull(original)
        ViewPool.release("MaterialButton", b)
        val again = ViewPool.acquire(ctx, "MaterialButton") as MaterialButton
        assertSame(b, again)
        assertSame(original, again.background)
    }

    @Test fun overwrittenBackgroundComesBackAsMaterialLook() {
        val b = ViewPool.acquire(ctx, "MaterialButton") as MaterialButton
        val tint = b.backgroundTintList
        b.setBackgroundColor(0xFFFF0000.toInt())
        b.backgroundTintList = android.content.res.ColorStateList.valueOf(0xFF00FF00.toInt())
        ViewPool.release("MaterialButton", b)
        val again = ViewPool.acquire(ctx, "MaterialButton") as MaterialButton
        assertNotNull(again.background)
        assertEquals(tint, again.backgroundTintList)
        again.isCheckable = true
        assertEquals(true, again.isCheckable)
        assertNotNull(again.background)
    }
}
