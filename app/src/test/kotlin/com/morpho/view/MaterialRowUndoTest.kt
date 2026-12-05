package com.morpho.view

import android.content.Context
import android.view.ContextThemeWrapper
import android.view.View
import com.morpho.core.view.BuiltinAdapters
import com.morpho.view.adapter.MaterialAttrRows
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment

/**
 * Every declared material row has to be able to put back what it overwrote. A row that reads the value it replaces,
 * clears the slot, or reverts a null original keeps its view poolable; a row that can do none of those makes every
 * view that names it unpoolable the first time it is applied. The rows that cannot undo themselves are listed here
 * by name, each because the widget has no getter for that property and no way to clear it.
 */
@RunWith(RobolectricTestRunner::class)
class MaterialRowUndoTest {
    private val ctx: Context =
        ContextThemeWrapper(RuntimeEnvironment.getApplication(), com.google.android.material.R.style.Theme_Material3_DayNight)

    init { BuiltinAdapters.registerAll(ctx) }

    /**
     * The rows still to fix, each one a property Material gives no getter for: the view that takes one is not reused.
     * The list is checked exactly, so a new row that cannot undo itself fails this test instead of quietly costing
     * reuse. Ids are Attr constants; the name is in the failure message of the run that produced this list.
     */
    private val cannotUndo =
        setOf(
            "TabLayout.S8_TAB_MAX_WIDTH",
            "LinearProgressIndicator.S4_TRACK_STOP_INDICATOR_PADDING",
            "Toolbar.S3_LOGO_DESCRIPTION",
            "Toolbar.S3_COLLAPSE_CONTENT_DESCRIPTION",
            "Slider.SW_THUMB_STROKE_COLOR",
            "Slider.SW_TRACK_ICON_ACTIVE_COLOR",
            "Slider.SW_TRACK_ICON_INACTIVE_COLOR",
            "RangeSlider.SW_THUMB_STROKE_COLOR",
            "RangeSlider.SW_TRACK_ICON_ACTIVE_COLOR",
            "RangeSlider.SW_TRACK_ICON_INACTIVE_COLOR",
            "FloatingActionButton.S8_SHOW_MOTION_SPEC",
            "FloatingActionButton.S8_HIDE_MOTION_SPEC",
            "Chip.S8_SHOW_MOTION_SPEC",
            "Chip.S8_HIDE_MOTION_SPEC",
            "View.SHAPE_APPEARANCE",
            "View.SHAPE_APPEARANCE_OVERLAY",
            "FloatingActionButton.BACKGROUND_TINT_MODE",
            "MaterialToolbar.LOGO_SCALE_TYPE",
            "TextInputLayout.TIL_ERROR_CONTENT_DESC",
            "TextInputLayout.TIL_CURSOR_COLOR",
            "TextInputLayout.TIL_START_ICON_DESC",
            "TextInputLayout.TIL_START_ICON_SCALE_TYPE",
            "TextInputLayout.TIL_END_ICON_DESC",
            "TextInputLayout.TIL_END_ICON_SCALE_TYPE",
            "SearchBar.HINT",
            "SearchView.HINT",
        )

    /** Attr id to constant name, so the failure message says which attribute, not which number. */
    private val names: Map<Int, String> =
        com.morpho.core.render.Attr::class.java.fields
            .filter { java.lang.reflect.Modifier.isStatic(it.modifiers) && it.type == Int::class.javaPrimitiveType }
            .mapNotNull { f -> runCatching { f.getInt(null) to f.name }.getOrNull() }
            .toMap()

    private fun fresh(type: Class<*>): View? =
        runCatching { type.getDeclaredConstructor(Context::class.java).newInstance(ctx) as View }.getOrNull()

    @Test fun everyDeclaredRowCanUndoItself() {
        val rows = MaterialAttrRows.rows + MaterialAttrRows.buttonGroupRows()
        val cannot = ArrayList<String>()
        var checked = 0
        for (row in rows) {
            val view = fresh(row.type) ?: continue
            checked++
            if (!row.undoes(view)) cannot += row.type.simpleName + "." + (names[row.attrId] ?: row.attrId.toString())
        }
        assertEquals(
            "rows that would make their view unpoolable, checked $checked of ${rows.size}: $cannot",
            cannotUndo,
            cannot.toSet(),
        )
    }
}
