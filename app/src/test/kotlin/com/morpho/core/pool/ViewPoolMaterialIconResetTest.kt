package com.morpho.core.pool

import android.graphics.drawable.ColorDrawable
import android.view.ContextThemeWrapper
import com.google.android.material.button.MaterialButton
import com.google.android.material.chip.Chip
import com.morpho.core.view.BuiltinAdapters
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment

/** Icons and shape values set by the Chip and MaterialButton adapters must not leak to the next screen. */
@RunWith(RobolectricTestRunner::class)
class ViewPoolMaterialIconResetTest {
    private val ctx = ContextThemeWrapper(RuntimeEnvironment.getApplication(), com.google.android.material.R.style.Theme_Material3_DayNight)

    @Before fun setUp() {
        BuiltinAdapters.registerAll(ctx)
        ViewPool.reset()
    }

    @Test fun buttonIconAndShapeAreCleared() {
        val b = ViewPool.acquire(ctx, "MaterialButton") as MaterialButton
        b.icon = ColorDrawable(1)
        b.strokeWidth = 9
        ViewPool.release("MaterialButton", b)
        val again = ViewPool.acquire(ctx, "MaterialButton") as MaterialButton
        assertSame(b, again)
        assertNull(again.icon)
        assertEquals(0, again.strokeWidth)
    }

    @Test fun chipIconsAreCleared() {
        val c = ViewPool.acquire(ctx, "Chip") as Chip
        c.chipIcon = ColorDrawable(1)
        c.closeIcon = ColorDrawable(2)
        c.checkedIcon = ColorDrawable(3)
        ViewPool.release("Chip", c)
        val again = ViewPool.acquire(ctx, "Chip") as Chip
        assertSame(c, again)
        assertNull(again.chipIcon)
        assertNull(again.closeIcon)
        assertNull(again.checkedIcon)
    }
}
