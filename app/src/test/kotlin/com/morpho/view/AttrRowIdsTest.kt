package com.morpho.view

import com.morpho.view.adapter.AppCompatAttrRowIds
import com.morpho.view.adapter.AppCompatAttrRows
import com.morpho.view.adapter.CoreAttrRowIds
import com.morpho.view.adapter.CoreAttrRows
import com.morpho.view.adapter.FamilyAttr
import com.morpho.view.adapter.MaterialAttrRowIds
import com.morpho.view.adapter.MaterialAttrRows
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.io.File

/** The lazy registration trusts these id tables, so each must list exactly the attr ids its rows handle. */
@RunWith(RobolectricTestRunner::class)
class AttrRowIdsTest {
    private fun ids(rows: List<FamilyAttr<*, *>>) = rows.map { it.attrId }.distinct().sorted().toIntArray()

    private fun body(vararg named: Pair<String, IntArray>) = named.joinToString("\n") { (n, a) -> "    public val $n: IntArray = intArrayOf(${a.joinToString(", ")})" }

    private fun check(path: String, obj: String, rowsDoc: String, vararg named: Pair<String, IntArray>) {
        val f = File(path)
        if (System.getenv("UPDATE_ATTR_IDS") == "1") {
            f.writeText("package com.morpho.view.adapter\n\n/** Attr ids the rows in $rowsDoc handle, so they can stay unbuilt until a layout uses one. Pinned by AttrRowIdsTest; regenerate with UPDATE_ATTR_IDS=1. */\n@com.morpho.annot.MorphoInternalApi public object $obj {\n${body(*named)}\n}\n")
        }
    }

    @Test fun coreIdsMatchRows() {
        check("../morpho-xml/src/main/java/com/morpho/view/adapter/CoreAttrRowIds.kt", "CoreAttrRowIds", "CoreAttrRows", "ids" to ids(CoreAttrRows.rows))
        assertEquals(ids(CoreAttrRows.rows).toList(), CoreAttrRowIds.ids.sorted())
    }

    @Test fun materialIdsMatchRows() {
        check(
            "../morpho-material/src/main/java/com/morpho/view/adapter/MaterialAttrRowIds.kt", "MaterialAttrRowIds", "MaterialAttrRows",
            "ids" to ids(MaterialAttrRows.rows), "buttonGroupIds" to ids(MaterialAttrRows.buttonGroupRows()),
        )
        assertEquals(ids(MaterialAttrRows.rows).toList(), MaterialAttrRowIds.ids.sorted())
        assertEquals(ids(MaterialAttrRows.buttonGroupRows()).toList(), MaterialAttrRowIds.buttonGroupIds.sorted())
    }

    @Test fun appCompatIdsMatchRows() {
        check("../morpho-appcompat/src/main/java/com/morpho/view/adapter/AppCompatAttrRowIds.kt", "AppCompatAttrRowIds", "AppCompatAttrRows", "ids" to ids(AppCompatAttrRows.rows))
        assertEquals(ids(AppCompatAttrRows.rows).toList(), AppCompatAttrRowIds.ids.sorted())
    }
}
