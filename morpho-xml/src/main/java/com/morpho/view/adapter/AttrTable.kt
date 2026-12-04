package com.morpho.view.adapter

import android.view.View
import com.morpho.core.parser.ViewBlueprint

/**
 * One attribute row in a view type's table: applies its attribute to [view], reading the value
 * from the blueprint. The row IS the handler - applying an attribute is one index into the type's
 * table followed by this call. No attribute name is ever resolved here: names became integer ids
 * at parse time and only ids travel into apply.
 */
@com.morpho.annot.MorphoInternalApi public fun interface AttrRow {
    public fun apply(view: View, bp: ViewBlueprint)
}

/** A view type whose attributes apply through a direct-indexed table (see [AttrTable]). */
@com.morpho.annot.MorphoInternalApi public interface TableDrivenAdapter {
    /** The sorted attribute ids the table holds, for the generated coverage doc. */
    public fun attrTableIds(): IntArray
}

/**
 * Per-view-type attribute tables. Each type's table covers the whole attribute id space, so both
 * the applicability check (`table[id] != null`) and value application are a single array index.
 * Tables are built on first use of the type and cached behind a volatile read: a type the app
 * never uses is never built, and the build adds no branch to the hot path beyond that one read.
 * A racing second build writes the same content, so there is no lock.
 */
@com.morpho.annot.MorphoInternalApi public object AttrTable {
    /** One past the highest attribute id, so the table indexes directly. */
    public const val SIZE: Int = 2048

    /** Assembles a table from (attribute id, row) pairs; the rows are the renderer's own handlers. */
    public fun build(vararg rows: Pair<Int, AttrRow>): Array<AttrRow?> {
        val startedAt = if (com.morpho.core.startup.MorphoStartup.enabled) android.os.SystemClock.uptimeMillis() else 0L
        val table = arrayOfNulls<AttrRow>(SIZE)
        for ((id, row) in rows) table[id] = row
        if (startedAt != 0L) {
            val took = android.os.SystemClock.uptimeMillis() - startedAt
            totalBuildMillis += took
            tablesBuilt++
            com.morpho.core.startup.MorphoStartup.value("attr-table-build-#$tablesBuilt", took)
        }
        return table
    }

    /** Milliseconds spent building tables so far, and how many were built; startup diagnostics only. */
    @Volatile
    public var totalBuildMillis: Long = 0L
        private set

    @Volatile
    public var tablesBuilt: Int = 0
        private set

    /** The sorted ids a built table holds. */
    public fun idsOf(table: Array<AttrRow?>): IntArray {
        var n = 0
        for (r in table) if (r != null) n++
        val ids = IntArray(n)
        var i = 0
        for (id in table.indices) if (table[id] != null) ids[i++] = id
        return ids
    }

    /**
     * Applies every attribute [bp] holds that the type accepts: iterate the node's own keys, one
     * index each. Present attributes drive the work, so a node with two attributes set costs two
     * indexes, no matter how many the type supports.
     *
     * The compiler fills the typed and sparse stores with every attribute and the packed store
     * with the packable subset, so iterating all three fired each row once per store. The typed
     * store alone covers every key it holds; the sparse scan after it exists only for a key
     * written after the stores were built, which lands in the sparse store alone. The packed
     * store holds nothing the other two do not, so it is never iterated. Rows that must run in a
     * fixed order relative to another store apply their prerequisite themselves (see
     * ImageViewAdapter's scaleType row).
     */
    public fun apply(
        table: Array<AttrRow?>,
        view: View,
        bp: ViewBlueprint,
    ) {
        val typed = bp.typedAttrs
        val sparse = bp.attrs
        if (typed != null) {
            for (k in typed.intKeys) if (k < SIZE) table[k]?.apply(view, bp)
            for (k in typed.floatKeys) if (k < SIZE) table[k]?.apply(view, bp)
            for (k in typed.boolKeys) if (k < SIZE) table[k]?.apply(view, bp)
            for (k in typed.stringKeys) if (k < SIZE) table[k]?.apply(view, bp)
            val typedCount = typed.intKeys.size + typed.floatKeys.size + typed.boolKeys.size + typed.stringKeys.size
            // Equal counts mean the stores hold the same keys, the common case: one comparison,
            // no scan. Only a sparse store with extra keys pays the membership checks.
            if (sparse.size() > typedCount) {
                for (i in 0 until sparse.size()) {
                    val k = sparse.keyAt(i)
                    if (k < SIZE && !hasKey(typed, k)) table[k]?.apply(view, bp)
                }
            }
        } else {
            for (i in 0 until sparse.size()) {
                val k = sparse.keyAt(i)
                if (k < SIZE) table[k]?.apply(view, bp)
            }
        }
    }

    private fun hasKey(
        typed: com.morpho.core.parser.TypedAttributeArray,
        k: Int,
    ): Boolean =
        typed.intKeys.binarySearch(k) >= 0 ||
            typed.floatKeys.binarySearch(k) >= 0 ||
            typed.boolKeys.binarySearch(k) >= 0 ||
            typed.stringKeys.binarySearch(k) >= 0
}
