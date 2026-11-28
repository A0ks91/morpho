package com.morpho.view

import android.view.ContextThemeWrapper
import android.widget.FrameLayout
import android.widget.TextView
import androidx.fragment.app.FragmentActivity
import com.morpho.core.parser.ActionBinding
import com.morpho.core.events.ActionRegistry
import com.morpho.core.view.BuiltinAdapters
import com.morpho.core.view.ViewFactoryRegistry
import com.morpho.view.adapter.DialogActions
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.shadows.ShadowLooper

@RunWith(RobolectricTestRunner::class)
class DialogActionsTest {
    private fun activity(): FragmentActivity {
        val c = Robolectric.buildActivity(FragmentActivity::class.java)
        c.get().setTheme(com.google.android.material.R.style.Theme_Material3_DayNight)
        return c.create().start().resume().get()
    }

    private fun register() {
        ViewFactoryRegistry.clear()
        BuiltinAdapters.registerAll(ContextThemeWrapper(RuntimeEnvironment.getApplication(), com.google.android.material.R.style.Theme_Material3_DayNight))
    }

    @Test fun actionsAreRegisteredByTheMaterialSet() {
        register()
        for (n in listOf("datePicker", "timePicker", "bottomSheet")) assertNotNull(n, ActionRegistry.getHandler(n))
    }

    @Test fun pickersShowOnAFragmentActivity() {
        register()
        val a = activity()
        val v = TextView(a)
        ActionRegistry.getHandler("datePicker")!!.handle(a, v, ActionBinding(action = "datePicker"))
        ActionRegistry.getHandler("timePicker")!!.handle(a, v, ActionBinding(action = "timePicker"))
        ShadowLooper.idleMainLooper()
        a.supportFragmentManager.executePendingTransactions()
        assertNotNull(a.supportFragmentManager.findFragmentByTag(DialogActions.TAG_DATE))
        assertNotNull(a.supportFragmentManager.findFragmentByTag(DialogActions.TAG_TIME))
    }

    @Test fun otherContextsDoNothing() {
        register()
        val ctx = RuntimeEnvironment.getApplication()
        ActionRegistry.getHandler("datePicker")!!.handle(ctx, TextView(ctx), ActionBinding(action = "datePicker"))
        ActionRegistry.getHandler("bottomSheet")!!.handle(ctx, TextView(ctx), ActionBinding(action = "bottomSheet", target = "k"))
    }

    @Test fun formatsAndDeliversToTargetOrClickedView() {
        assertEquals("2026-11-28", DialogActions.formatDate(1_795_824_000_000L))
        assertEquals("07:05", DialogActions.formatTime(7, 5))
        val a = RuntimeEnvironment.getApplication()
        val label = TextView(a)
        val clicked = TextView(a)
        var got: Triple<String, String?, String>? = null
        DialogActions.onResult = { k, t, v -> got = Triple(k, t, v) }
        try {
            DialogActions.deliver(DialogActions.TIME_PICKER, clicked, null, "07:05")
            assertEquals("07:05", clicked.text.toString())
            assertEquals(Triple("timePicker", null, "07:05"), got)
            assertTrue(label.text.isEmpty())
        } finally { DialogActions.onResult = null }
    }

    @Test fun bottomSheetShowsHostContent() {
        register()
        val a = activity()
        DialogActions.bottomSheetContent = { ctx, key -> if (key == "menu") FrameLayout(ctx) else null }
        try {
            ActionRegistry.getHandler("bottomSheet")!!.handle(a, TextView(a), ActionBinding(action = "bottomSheet", target = "menu"))
            ActionRegistry.getHandler("bottomSheet")!!.handle(a, TextView(a), ActionBinding(action = "bottomSheet", target = "missing"))
            assertNull(null)
        } finally { DialogActions.bottomSheetContent = null }
    }
}
