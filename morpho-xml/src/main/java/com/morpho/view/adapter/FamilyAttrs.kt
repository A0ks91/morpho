package com.morpho.view.adapter

import android.content.Context
import android.content.res.ColorStateList
import android.graphics.PorterDuff
import android.view.View
import android.widget.ImageView
import android.widget.TextView
import com.morpho.core.parser.ViewBlueprint
import java.util.concurrent.ConcurrentHashMap

/**
 * Rare AppCompat and Material attributes, one table. Each row names the attr, the view class it applies to, how to parse
 * the value, and the view's own getter and setter. The getter lets a pooled view go back to its original value on reset,
 * so nothing leaks between screens. A bad value or a setter that throws is skipped, never thrown.
 */
@com.morpho.annot.MorphoInternalApi public class FamilyAttr<V : View, T : Any>(
    public val attrId: Int,
    public val type: Class<V>,
    private val parse: (ViewBlueprint, Int) -> T?,
    private val get: (V) -> T?,
    private val set: (V, T) -> Unit,
    private val clear: ((V) -> Unit)? = null,
    /** For a row whose original is not a [T] (a drawable behind a resource name, a style id): reads what the view holds now. */
    private val snapshot: ((V) -> Any?)? = null,
    /** Puts back what [snapshot] read. Needed with [snapshot]; null means the original was nothing. */
    private val revert: ((V, Any?) -> Unit)? = null,
    /**
     * True when [revert] can put back a null original (a drawable slot that was empty). False when revert needs a
     * real value (a style id), so a null original means the reset cannot undo the set and the view must not be reused.
     */
    private val restoresNull: Boolean = false,
) {
    /** Rows apply in ascending priority. A row that must run after a subclass row (a tint after useMaterialThemeColors) gets a higher one. */
    public var priority: Int = 0

    /**
     * Set when the view library on the class path lacks a member this row calls (an older Material: `NoSuchMethodError`
     * and friends). The row is then skipped for good instead of failing the whole view, so an old version loses that
     * one attribute and nothing else.
     */
    @Volatile private var missingMember: Boolean = false

    @Suppress("UNCHECKED_CAST")
    public fun applyTo(
        view: View,
        bp: ViewBlueprint,
        originals: HashMap<Int, Any?>,
    ) {
        if (missingMember) return
        val v = view as V
        val value = parse(bp, attrId) ?: return
        try {
            if (!originals.containsKey(attrId)) {
                val original = if (snapshot != null) snapshot.invoke(v) else get(v)
                originals[attrId] = original
                // An original the row can neither restore (no revert, or revert needs a real value) nor clear
                // cannot be undone by a reset, so the view must not be reused.
                if (original == null && clear == null && (revert == null || !restoresNull)) PostChildrenAttrs.markUnpoolable(view)
            }
            set(v, value)
        } catch (e: LinkageError) {
            missingMember = true
            originals.remove(attrId)
        }
    }

    /**
     * True when this row can put back what it overwrote: it clears the slot, it reverts a null original, or it reads
     * the value it replaces. A row that can do none of these marks its view unpoolable the first time it is applied,
     * so every declared row is expected to answer true unless the widget has no getter for that property.
     */
    @Suppress("UNCHECKED_CAST")
    public fun undoes(view: View): Boolean {
        if (missingMember) return true
        if (clear != null) return true
        if (revert != null && restoresNull) return true
        val v = view as V
        return try {
            (if (snapshot != null) snapshot.invoke(v) else get(v)) != null
        } catch (e: LinkageError) {
            true
        }
    }

    @Suppress("UNCHECKED_CAST")
    public fun restore(
        view: View,
        original: Any?,
    ) {
        if (missingMember) return
        try {
            if (revert != null) {
                revert.invoke(view as V, original)
            } else if (original != null) {
                set(view as V, original as T)
            } else {
                clear?.invoke(view as V)
            }
        } catch (e: LinkageError) {
            missingMember = true
        }
    }
}

@com.morpho.annot.MorphoInternalApi public fun mode(
    bp: ViewBlueprint,
    id: Int,
): PorterDuff.Mode? =
    when (
        bp
            .string(id)
            ?.trim()
            ?.lowercase()
            ?.replace("_", "")
    ) {
        "srcover" -> PorterDuff.Mode.SRC_OVER
        "srcin" -> PorterDuff.Mode.SRC_IN
        "srcatop" -> PorterDuff.Mode.SRC_ATOP
        "multiply" -> PorterDuff.Mode.MULTIPLY
        "screen" -> PorterDuff.Mode.SCREEN
        "add" -> PorterDuff.Mode.ADD
        else -> null
    }

/** An int attr that also takes a name from [names] (case and underscores ignored). */
@com.morpho.annot.MorphoInternalApi public fun named(names: Map<String, Int>): (ViewBlueprint, Int) -> Int? =
    { bp, id ->
        val raw = bp.string(id)?.trim()
        raw?.lowercase()?.replace("_", "")?.let { names[it] } ?: raw?.toIntOrNull()
    }

/** A flag attr: names joined with `|` are OR-ed (`beginning|end`), a plain number is taken as is, unknown names make the attr skipped. */
@com.morpho.annot.MorphoInternalApi public fun flags(names: Map<String, Int>): (ViewBlueprint, Int) -> Int? =
    { bp, id ->
        val raw = bp.string(id)?.trim()
        raw?.toIntOrNull() ?: raw?.split('|')?.map { names[it.trim().lowercase().replace("_", "")] }?.takeIf { l -> l.isNotEmpty() && l.all { it != null } }?.fold(0) { acc, f -> acc or f!! }
    }

/** A BCP 47 language tag such as `ar-EG`, parsed to a Locale. */
@com.morpho.annot.MorphoInternalApi public val locale: (ViewBlueprint, Int) -> java.util.Locale? = { bp, id ->
    bp.string(id)?.trim()?.takeIf { it.isNotEmpty() }?.let { java.util.Locale.forLanguageTag(it.replace('_', '-')) }
}

/** A resource reference kept as text, resolved with the view's own context when it is applied (drawables and styles). */
@com.morpho.annot.MorphoInternalApi public val ref: (ViewBlueprint, Int) -> String? = { bp, id -> bp.string(id) }

@com.morpho.annot.MorphoInternalApi public val text: (ViewBlueprint, Int) -> CharSequence? = { bp, id -> bp.string(id) }

@com.morpho.annot.MorphoInternalApi public val scaleTypes: Map<String, ImageView.ScaleType> =
    mapOf(
        "fitxy" to ImageView.ScaleType.FIT_XY,
        "fitstart" to ImageView.ScaleType.FIT_START,
        "fitcenter" to ImageView.ScaleType.FIT_CENTER,
        "fitend" to ImageView.ScaleType.FIT_END,
        "center" to ImageView.ScaleType.CENTER,
        "centercrop" to ImageView.ScaleType.CENTER_CROP,
        "centerinside" to ImageView.ScaleType.CENTER_INSIDE,
        "matrix" to ImageView.ScaleType.MATRIX,
    )

@com.morpho.annot.MorphoInternalApi public val scaleType: (
    ViewBlueprint,
    Int,
) -> ImageView.ScaleType? = { bp, id ->
    bp
        .string(id)
        ?.trim()
        ?.lowercase()
        ?.replace("_", "")
        ?.let { scaleTypes[it] }
}

@com.morpho.annot.MorphoInternalApi public val entries: (
    ViewBlueprint,
    Int,
) -> List<String>? = { bp, id ->
    bp
        .string(id)
        ?.split(',')
        ?.map { it.trim() }
        ?.filter { it.isNotEmpty() }
        ?.takeIf { it.isNotEmpty() }
}

@com.morpho.annot.MorphoInternalApi public val flag: (ViewBlueprint, Int) -> Boolean? = { bp, id -> bp.flag(id) }

@com.morpho.annot.MorphoInternalApi public val int: (
    ViewBlueprint,
    Int,
) -> Int? = { bp, id -> bp.floatOrNull(id)?.takeIf { it.isFinite() }?.toInt() }

@com.morpho.annot.MorphoInternalApi public val flt: (
    ViewBlueprint,
    Int,
) -> Float? = { bp, id -> bp.floatOrNull(id)?.takeIf { it.isFinite() } }

@com.morpho.annot.MorphoInternalApi public val csl: (ViewBlueprint, Int) -> ColorStateList? = { bp, id -> bp.colorStateList(id) }

@com.morpho.annot.MorphoInternalApi public val tintMode: (ViewBlueprint, Int) -> PorterDuff.Mode? = { bp, id -> mode(bp, id) }

@com.morpho.annot.MorphoInternalApi public val color: (ViewBlueprint, Int) -> Int? = { bp, id -> bp.colorStateList(id)?.defaultColor }

@com.morpho.annot.MorphoInternalApi public fun styleId(
    ctx: Context,
    ref: String,
): Int =
    com.morpho.core.render.MorphoResources
        .idOf(ctx, ref, "style")

@com.morpho.annot.MorphoInternalApi public val textStyle: (ViewBlueprint, Int) -> ((TextView) -> Unit)? = { bp, id ->
    bp.string(id)?.let { ref ->
        val apply: (TextView) -> Unit = { v -> styleId(v.context, ref).takeIf { it != 0 }?.let { v.setTextAppearance(it) } }
        apply
    }
}

@com.morpho.annot.MorphoInternalApi public val textSnapshot: (TextView) -> ((TextView) -> Unit)? = { v ->
    val size = v.textSize
    val colors = v.textColors
    val face = v.typeface
    val spacing = v.letterSpacing
    val link = v.linkTextColors
    val shadow = floatArrayOf(v.shadowRadius, v.shadowDx, v.shadowDy)
    val shadowColor = v.shadowColor
    val caps = if (android.os.Build.VERSION.SDK_INT >= 28) v.isAllCaps else null
    { t: TextView ->
        t.setTextSize(android.util.TypedValue.COMPLEX_UNIT_PX, size)
        t.setTextColor(colors)
        t.typeface = face
        t.letterSpacing = spacing
        t.setLinkTextColor(link)
        t.setShadowLayer(shadow[0], shadow[1], shadow[2], shadowColor)
        if (caps != null) t.isAllCaps = caps
    }
}

@com.morpho.annot.MorphoInternalApi public inline fun <reified V : View, T : Any> row(
    id: Int,
    noinline parse: (ViewBlueprint, Int) -> T?,
    noinline get: (V) -> T?,
    noinline set: (V, T) -> Unit,
    noinline clear: (
        (V) -> Unit
    )? = null,
    noinline snapshot: ((V) -> Any?)? = null,
    noinline revert: ((V, Any?) -> Unit)? = null,
    restoresNull: Boolean = false,
): FamilyAttr<V, T> = FamilyAttr(id, V::class.java, parse, get, set, clear, snapshot, revert, restoresNull)

/** Engine behind the attr rows. Each view set registers its own rows; rows resolve once per view class. */
@com.morpho.annot.MorphoInternalApi public object FamilyAttrs {
    private const val TAG_KEY = 0x7A0B1C31
    private val table = java.util.concurrent.CopyOnWriteArrayList<FamilyAttr<*, *>>()
    private val byClass = ConcurrentHashMap<Class<*>, ClassRows>()

    /** The rows that fit one view class, in apply order, plus an index from attr id to the positions of its rows. */
    private class ClassRows(
        val rows: Array<FamilyAttr<*, *>>,
        val ids: IntArray,
        val positions: Array<IntArray>,
    )

    /** The rows one node needs for one view class, in apply order. */
    private class Plan(
        val cls: Class<*>,
        val version: Int,
        var rows: Array<FamilyAttr<*, *>>,
    ) {
        /**
         * True once the rows have been through one guarded pass. A row that throws is dropped there, so the
         * loop that runs for every later view of this blueprint needs no exception table around it.
         */
        var checked: Boolean = false
    }

    /** Bumped when rows are registered, so a plan built earlier is rebuilt. */
    @Volatile private var version = 0

    /** Adds [rows] (once per list instance) and drops the per-class cache. */
    @Synchronized
    public fun register(rows: List<FamilyAttr<*, *>>) {
        if (table.any { it === rows.firstOrNull() }) return
        table.addAll(rows)
        com.morpho.core.parser.RareAttrIndex.add(IntArray(rows.size) { rows[it].attrId })
        byClass.clear()
        version++
    }

    /** A family of rows that is built only when a node carries one of its attr [ids]. */
    private class Pending(
        val ids: IntArray,
        val provider: () -> List<FamilyAttr<*, *>>,
    )

    private val pending = java.util.concurrent.CopyOnWriteArrayList<Pending>()

    /**
     * Registers a family of rows without building them. [ids] (sorted or not) are the attr ids its rows handle; they go
     * into the rare-attr index now, so blueprints still pick those keys out, and [provider] runs the first time a node
     * holds one of them (or when the table is read as a whole). A test pins each id table to the rows it describes.
     */
    @Synchronized
    public fun registerLazy(
        ids: IntArray,
        provider: () -> List<FamilyAttr<*, *>>,
    ) {
        pending.add(Pending(ids.sortedArray(), provider))
        com.morpho.core.parser.RareAttrIndex.add(ids)
    }

    /** Builds every family a node with [keys] needs. Cheap when nothing is pending. */
    private fun loadFor(keys: IntArray) {
        if (pending.isEmpty()) return
        for (p in pending) {
            if (keys.any { java.util.Arrays.binarySearch(p.ids, it) >= 0 }) load(p)
        }
    }

    @Synchronized
    private fun load(p: Pending) {
        if (!pending.remove(p)) return
        val rows =
            try {
                p.provider()
            } catch (e: LinkageError) {
                android.util.Log.w("Morpho", "a family of attrs is not available in this library version and is skipped", e)
                return
            }
        register(rows)
    }

    /** Builds every pending family. For callers that read the whole table. */
    public fun loadAll() {
        for (p in pending.toList()) load(p)
    }

    private fun classRows(cls: Class<*>): ClassRows =
        byClass.getOrPut(cls) {
            val rows = table.filter { it.type.isAssignableFrom(cls) }.sortedBy { it.priority }.toTypedArray()
            val byId = java.util.TreeMap<Int, MutableList<Int>>()
            rows.forEachIndexed { i, r -> byId.getOrPut(r.attrId) { ArrayList() }.add(i) }
            ClassRows(rows, byId.keys.toIntArray(), byId.values.map { it.toIntArray() }.toTypedArray())
        }

    /** Attr ids the table can apply to [cls], sorted. Used by the generated coverage table. */
    public fun attrIdsFor(cls: Class<*>): IntArray {
        loadAll()
        return classRows(cls).ids.copyOf()
    }
    private fun rowsFor(cls: Class<*>): Array<FamilyAttr<*, *>> = classRows(cls).rows

    /** Only the attrs the node holds are looked up (one binary search each over the class's row ids), never every row. */
    private fun plan(
        cls: Class<*>,
        bp: ViewBlueprint,
    ): Plan {
        // The blueprint already holds only its rare keys (worked out when it was compiled).
        val keys = bp.rareAttrKeys()
        // Build any family this node needs before the class's rows are taken, once per blueprint.
        loadFor(keys)
        val cr = classRows(cls)
        var hit = IntArray(8)
        var n = 0
        for (k in keys) {
            val at = java.util.Arrays.binarySearch(cr.ids, k)
            if (at < 0) continue
            for (pos in cr.positions[at]) {
                if (n == hit.size) hit = hit.copyOf(n * 2)
                hit[n++] = pos
            }
        }
        java.util.Arrays.sort(hit, 0, n)
        var unique = 0
        for (i in 0 until n) if (i == 0 || hit[i] != hit[i - 1]) hit[unique++] = hit[i]
        // An attr whose method is missing in the installed library never reaches the loop at all.
        val rows = Array(unique) { cr.rows[hit[it]] }
        val usable = if (unavailable.isEmpty()) rows else rows.filter { it.attrId !in unavailable }.toTypedArray()
        return Plan(cls, version, usable)
    }

    /** Applies every table attr the blueprint carries that fits [view]. A class with no rows returns at once; the blueprint remembers its rows. */
    public fun apply(
        view: View,
        bp: ViewBlueprint,
    ) {
        // A node with no rare attrs gets no plan at all: nothing to hold and nothing to allocate.
        if (bp.rareAttrKeys().isEmpty()) return
        val cls = view.javaClass
        var plan = bp.handlerPlan as? Plan
        // The blueprint carries only its rare keys, and the plan holds this class's rows for them, so the
        // per-view work is a field read and one loop. The class lookup and the family load happen once.
        if (plan == null || plan.cls !== cls || plan.version != version) {
            plan = plan(cls, bp)
            bp.handlerPlan = plan
        }
        val rows = plan.rows
        if (rows.isEmpty()) return
        @Suppress("UNCHECKED_CAST")
        var originals = view.getTag(TAG_KEY) as? HashMap<Int, Any?>
        if (originals == null) {
            originals = HashMap()
            view.setTag(TAG_KEY, originals)
        }
        if (!plan.checked) {
            // One guarded pass per blueprint: a row that throws is dropped here instead of on every view.
            val kept = ArrayList<FamilyAttr<*, *>>(rows.size)
            for (r in rows) {
                try {
                    r.applyTo(view, bp, originals)
                    kept.add(r)
                } catch (e: RuntimeException) {
                    android.util.Log.w("Morpho", "attr ${r.attrId} skipped on ${cls.simpleName}", e)
                } catch (e: LinkageError) {
                    markUnavailable(r.attrId, view, e)
                }
            }
            plan.rows = kept.toTypedArray()
            plan.checked = true
            return
        }
        for (i in rows.indices) rows[i].applyTo(view, bp, originals)
    }

    // Attrs whose Android or Material method is missing or not accessible in the installed library version (NoSuchMethodError,
    // IllegalAccessError). They are logged once and skipped from then on; the try block costs nothing when no call fails.
    private val unavailable: MutableSet<Int> = java.util.concurrent.ConcurrentHashMap.newKeySet()

    private fun markUnavailable(
        attrId: Int,
        view: View,
        e: LinkageError,
    ) {
        if (unavailable.add(attrId)) {
            android.util.Log.w("Morpho", "attr $attrId is not available in this library version (${view.javaClass.simpleName}); skipped from now on", e)
            // Every plan drops it on the next build, so no later loop has to test for it.
            version++
        }
    }

    /** Puts back what [apply] changed, for a view returning to the pool. */
    public fun restore(view: View) {
        @Suppress("UNCHECKED_CAST")
        val originals = view.getTag(TAG_KEY) as? HashMap<Int, Any?> ?: return
        view.setTag(TAG_KEY, null)
        for (r in rowsFor(view.javaClass)) {
            if (originals.containsKey(r.attrId)) {
                try {
                    r.restore(view, originals[r.attrId])
                } catch (
                    e: RuntimeException,
                ) {
                    android.util.Log.w("Morpho", "restore ${r.attrId} failed", e)
                } catch (
                    e: LinkageError,
                ) {
                    markUnavailable(r.attrId, view, e)
                }
            }
        }
    }
}
