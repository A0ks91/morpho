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
            "TabLayout#1994",
            "Toolbar#1895",
            "Toolbar#1856",
            "Toolbar#1857",
            "LinearProgressIndicator#1860",
            "Slider#1782",
            "Slider#1795",
            "Slider#1796",
            "RangeSlider#1782",
            "RangeSlider#1795",
            "RangeSlider#1796",
            "FloatingActionButton#1992",
            "FloatingActionButton#1993",
            "FloatingActionButton#1663",
            "Chip#1992",
            "Chip#1993",
            "View#1310",
            "View#1769",
            "MaterialToolbar#1709",
            "TextInputLayout#1731",
            "TextInputLayout#1737",
            "TextInputLayout#1743",
            "TextInputLayout#1746",
            "TextInputLayout#1748",
            "TextInputLayout#1751",
            "SearchBar#104",
            "SearchView#104",
        )

    private fun fresh(type: Class<*>): View? =
        runCatching { type.getDeclaredConstructor(Context::class.java).newInstance(ctx) as View }.getOrNull()

    @Test fun everyDeclaredRowCanUndoItself() {
        val rows = MaterialAttrRows.rows + MaterialAttrRows.buttonGroupRows()
        val cannot = ArrayList<String>()
        var checked = 0
        for (row in rows) {
            val view = fresh(row.type) ?: continue
            checked++
            if (!row.undoes(view)) cannot += row.type.simpleName + "#" + row.attrId
        }
        assertEquals(
            "rows that would make their view unpoolable, checked $checked of ${rows.size}: $cannot",
            cannotUndo,
            cannot.toSet(),
        )
    }
}
