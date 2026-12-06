package com.morpho.core.parser
import androidx.core.util.size

import android.util.SparseArray
import com.morpho.core.lifecycle.PersistenceMode

private val MISSING_SENTINEL = Any()

/**
 * The one empty attribute array every node without sparse attributes shares. It is never written: [ViewBlueprint.setAttr]
 * and [ViewBlueprint.removeAttr] replace it with a private array first, so a node read from a plan - which keeps all its
 * attributes in one store - carries no SparseArray of its own.
 */
private val EMPTY_ATTRS = SparseArray<Any?>()
private val EMPTY_INT_ARRAY = IntArray(0)
private val EMPTY_ACTIONS: Array<ActionBinding> = emptyArray()
private val EMPTY_STRINGS: Array<String?> = emptyArray()

public data class ViewBlueprint(
    override val type: String,
    override val id: String?,
    override val persistence: PersistenceMode = PersistenceMode.TRANSIENT,
    var attrs: SparseArray<Any?> = EMPTY_ATTRS,
    val typedAttrs: TypedAttributeArray? = null,
    val packedAttrs: PackedAttributeArray? = null,
    override val interactKeys: IntArray = EMPTY_INT_ARRAY,
    override val interactActions: Array<ActionBinding> = EMPTY_ACTIONS,
    override val accessKeys: IntArray = EMPTY_INT_ARRAY,
    override val accessValues: Array<String?> = EMPTY_STRINGS,
    override val layoutParams: LayoutParamsBlueprint = LayoutParamsBlueprint.DEFAULT,
    override val children: List<ViewBlueprint> = emptyList(),
    override val flags: Int = 0,
    val preloadTargets: IntArray? = null,
    /**
     * Every attribute in one store. A node read from a plan carries its attributes here and nowhere else; a node
     * the compiler built still uses the three stores below, which are the shape its writers produce. The getters
     * ask the store first, so a reader of either route sees the same values.
     */
    val store: AttributeStore = AttributeStore.EMPTY,
) : ViewFrame {
    public fun deepCopy(): ViewBlueprint {
        val newAttrs = if (attrs === EMPTY_ATTRS) attrs else attrs.clone()
        val copy =
            copy(
                attrs = newAttrs,
                typedAttrs = typedAttrs?.copy(),
                packedAttrs = packedAttrs?.copy(),
            )
        // The copy holds the same attributes, so what was worked out for them still applies.
        copy.rareKeys = rareKeys
        copy.rareVersion = rareVersion
        copy.handlerPlan = handlerPlan
        return copy
    }

    @Volatile
    private var rareKeys: IntArray? = null

    @Volatile
    private var rareVersion: Int = -1

    /**
     * The sorted, distinct attribute keys of this node that some view set handles as a rare attr (see [RareAttrIndex]).
     * The compiler asks once when it builds the node, so a first inflate does no scan; a node built before the
     * view sets registered, or after they grew, works it out on first use. Any attribute change drops it.
     */
    /**
     * Seeds the keys that were worked out when this node was written, so a node read from a plan does no scan.
     * Dropped like any other result when the view sets grow.
     */
    @com.morpho.annot.MorphoInternalApi
    public fun seedRareAttrKeys(keys: IntArray) {
        rareKeys = keys
        rareVersion = RareAttrIndex.version
    }

    @com.morpho.annot.MorphoInternalApi
    override fun rareAttrKeys(): IntArray {
        val v = RareAttrIndex.version
        val known = rareKeys
        if (known != null && rareVersion == v) return known
        val found = RareAttrIndex.filter(attrKeys())
        rareKeys = found
        rareVersion = v
        return found
    }

    /**
     * Handlers resolved for this node by a view set (see FamilyAttrs), kept so a blueprint inflated many times pays
     * the lookup once. Not part of equality or copies; any attribute change drops it.
     */
    @com.morpho.annot.MorphoInternalApi
    @Volatile
    override var handlerPlan: Any? = null

    /** Upper bound on [collectKeys] output: every store counted once. */
    override fun keyCapacity(): Int =
        store.size +
            (packedAttrs?.size ?: 0) + (typedAttrs?.let { it.intKeys.size + it.floatKeys.size + it.boolKeys.size + it.stringKeys.size } ?: 0) + attrs.size

    /**
     * Writes every distinct attribute key into [out] from [offset], unsorted, and returns how many.
     * The typed store covers every compiled key and the packed store a subset, so with a typed store
     * only a sparse key written after the stores were built can add to it; without one, the packed
     * and sparse stores are unioned. Does not allocate; [out] needs [keyCapacity] room.
     */
    override fun collectKeys(
        out: IntArray,
        offset: Int,
    ): Int {
        if (store.size > 0) {
            // A node read from a plan holds everything in the one store; there is nothing else to union with.
            return store.collectKeys(out, offset)
        }
        val packed = packedAttrs
        val typed = typedAttrs
        var n = offset
        if (typed != null) {
            for (k in typed.intKeys) out[n++] = k
            for (k in typed.floatKeys) out[n++] = k
            for (k in typed.boolKeys) out[n++] = k
            for (k in typed.stringKeys) out[n++] = k
            if (attrs.size > n - offset) {
                for (i in 0 until attrs.size) {
                    val k = attrs.keyAt(i)
                    if (!typed.hasKey(k)) out[n++] = k
                }
            }
        } else {
            if (packed != null) for (i in 0 until packed.size) out[n++] = packed.keyAt(i)
            for (i in 0 until attrs.size) {
                val k = attrs.keyAt(i)
                if (packed == null || !packed.hasKey(k)) out[n++] = k
            }
        }
        return n - offset
    }

    /** Every distinct attribute key this node holds, unsorted. Allocates; for one-time planning, not per-view work. */
    override fun attrKeys(): IntArray {
        val out = IntArray(keyCapacity())
        return out.copyOf(collectKeys(out, 0))
    }

    override fun isFocusable(): Boolean = (flags and 1) != 0

    override fun isClickable(): Boolean = (flags and 2) != 0

    public fun getVisibility(): Int = (flags shr 2) and 0x3

    public fun isOpaque(): Boolean = (flags and (1 shl 4)) != 0

    /**
     * The value this node holds for [keyId] as the type it really is, read out of whichever store holds it. One
     * place that answers this, so a writer of any format cannot read a value as the wrong type.
     */
    override fun attrValue(keyId: Int): Any? {
        if (store.size > 0) return store.get(keyId)
        val typed = typedAttrs
        if (typed != null) {
            val i = typed.intKeys.binarySearch(keyId)
            if (i >= 0) return typed.intValues[i]
            val f = typed.floatKeys.binarySearch(keyId)
            if (f >= 0) return typed.floatValues[f]
            val b = typed.boolKeys.binarySearch(keyId)
            if (b >= 0) return typed.boolValues[b]
            val s = typed.stringKeys.binarySearch(keyId)
            if (s >= 0) return typed.stringValues[s]
        }
        return getAttr(keyId)
    }

    override fun getAttr(keyId: Int): Any? {
        if (store.size > 0) return store.get(keyId)
        val value = attrs.get(keyId, MISSING_SENTINEL)
        return if (value === MISSING_SENTINEL) null else value
    }

    override fun getIntAttr(
        keyId: Int,
        default: Int,
    ): Int {
        if (store.size > 0) return store.getInt(keyId, default)
        packedAttrs?.let { return it.getInt(keyId, default) }
        typedAttrs?.let { return it.getInt(keyId, default) }
        val v = getAttr(keyId)
        return when (v) {
            is Number -> v.toInt()
            else -> default
        }
    }

    override fun getFloatAttr(
        keyId: Int,
        default: Float,
    ): Float {
        if (store.size > 0) return store.getFloat(keyId, default)
        packedAttrs?.let { return it.getFloat(keyId, default) }
        typedAttrs?.let { return it.getFloat(keyId, default) }
        val v = getAttr(keyId)
        return when (v) {
            is Number -> v.toFloat()
            else -> default
        }
    }

    override fun getBooleanAttr(
        keyId: Int,
        default: Boolean,
    ): Boolean {
        if (store.size > 0) return store.getBoolean(keyId, default)
        packedAttrs?.let { return it.getBoolean(keyId, default) }
        typedAttrs?.let { return it.getBoolean(keyId, default) }
        val v = getAttr(keyId)
        return when (v) {
            is Boolean -> v
            is Number -> v.toInt() != 0
            else -> default
        }
    }

    /** Typed store first (where string attributes live), then the sparse store. */
    override fun getStringAttr(keyId: Int): String? {
        if (store.size > 0) return store.getString(keyId)
        typedAttrs?.getString(keyId)?.let { return it }
        val v = getAttr(keyId)
        return v?.toString()
    }

    /**
     * Writes the sparse store only. On a blueprint compiled with typed and packed stores those keep the compiled
     * value, so this is for blueprints built without them (MorphoView.set builds a fresh one per call); a
     * compiled blueprint is replaced, not edited (see LayoutInflationService.withRememberedValues).
     */
    public fun setAttr(
        keyId: Int,
        value: Any?,
    ) {
        if (attrs === EMPTY_ATTRS) attrs = SparseArray()
        attrs.put(keyId, value)
        handlerPlan = null
        rareKeys = null
    }

    /** True when any store (packed, typed or sparse) holds [keyId]. */
    override fun hasAttr(keyId: Int): Boolean {
        if (store.size > 0) return store.hasKey(keyId)
        if (packedAttrs?.hasKey(keyId) == true) return true
        if (typedAttrs?.hasKey(keyId) == true) return true
        return attrs.indexOfKey(keyId) >= 0
    }

    public fun removeAttr(keyId: Int): Any? {
        if (attrs === EMPTY_ATTRS) return null
        val idx = attrs.indexOfKey(keyId)
        if (idx < 0) return null
        val value = attrs.valueAt(idx)
        attrs.removeAt(idx)
        handlerPlan = null
        rareKeys = null
        return value
    }

    /** Number of distinct attributes. The packed store holds only a subset, so it cannot be the count. */
    public fun getAttrCount(): Int = collectKeys(IntArray(keyCapacity()), 0)

    public fun getInteraction(eventId: Int): ActionBinding? {
        for (i in interactKeys.indices) {
            if (interactKeys[i] == eventId) return interactActions[i]
        }
        return null
    }

    override fun getAccess(keyId: Int): String? {
        for (i in accessKeys.indices) {
            if (accessKeys[i] == keyId) return accessValues[i]
        }
        return null
    }

    // Cache hashCode since blueprints are immutable after creation
    private var _hashCode: Int = 0

    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (javaClass != other?.javaClass) return false
        other as ViewBlueprint

        // Quick checks first
        if (type != other.type) return false
        if (id != other.id) return false
        if (flags != other.flags) return false
        if (persistence != other.persistence) return false
        if (layoutParams != other.layoutParams) return false
        if (children != other.children) return false

        // Compare attrs efficiently using packed/typed if available
        return hasSameAttrs(other)
    }

    /**
     * True when both nodes hold the same attribute values, whichever stores they use. The packed store holds
     * numbers only, so it can rule equality out but never establish it; the typed store and the sparse store
     * complete the check.
     */
    public fun hasSameAttrs(other: ViewBlueprint): Boolean {
        // The packed store holds numbers only, so it can rule equality out but never establish it: two nodes with
        // the same numbers and different strings used to compare equal here and an incremental reload skipped them.
        val packed = packedAttrs
        val otherPacked = other.packedAttrs
        if (packed != null && otherPacked != null && packed != otherPacked) return false
        // The typed store holds every compiled attribute of every type, so it can establish equality on its own.
        val typed = typedAttrs
        val otherTyped = other.typedAttrs
        if (typed != null && otherTyped != null && typed != otherTyped) return false
        // Fall back to SparseArray comparison
        val size = attrs.size
        if (size != other.attrs.size) return false
        for (i in 0 until size) {
            val key = attrs.keyAt(i)
            val value = attrs.valueAt(i)
            val idx = other.attrs.indexOfKey(key)
            val otherValue = if (idx >= 0) other.attrs.valueAt(idx) else null
            if (value != otherValue) return false
        }
        return true
    }

    override fun hashCode(): Int {
        val cached = _hashCode
        if (cached != 0) return cached
        var result = type.hashCode()
        result = 31 * result + (id?.hashCode() ?: 0)
        result = 31 * result + flags
        result = 31 * result + persistence.hashCode()
        result = 31 * result + layoutParams.hashCode()
        result = 31 * result + children.hashCode()

        // Every store that is present takes part, so blueprints that differ only in a string attribute hash apart.
        if (packedAttrs != null) {
            result = 31 * result + packedAttrs.hashCode()
        }
        if (typedAttrs != null) {
            result = 31 * result + typedAttrs.hashCode()
        } else {
            val size = attrs.size
            for (i in 0 until size) {
                result = 31 * result + attrs.keyAt(i)
                val value = attrs.valueAt(i)
                if (value != null) {
                    result = 31 * result + value.hashCode()
                }
            }
        }
        if (result == 0) result = 1
        _hashCode = result
        return result
    }

    override fun toString(): String = "ViewBlueprint(type='$type', id=$id, attrs=$attrs)"
}

public data class LayoutParamsBlueprint(
    val width: Int,
    val height: Int,
    val margins: Margins = Margins.ZERO,
    val weight: Float = 0f,
    val gravity: Int = -1,
    /** Parent-specific values (constraints, relative rules, grid cells), see LayoutParamsFactory. */
    val extras: Map<String, Any>? = null,
) {
    public companion object {
        public const val MATCH_PARENT: Int = -1
        public const val WRAP_CONTENT: Int = -2

        public val DEFAULT: LayoutParamsBlueprint = LayoutParamsBlueprint(WRAP_CONTENT, WRAP_CONTENT, Margins.ZERO, 0f, -1)
    }

    public fun isDefault(): Boolean = this === DEFAULT
}

public data class Margins(
    val left: Int = 0,
    val top: Int = 0,
    val right: Int = 0,
    val bottom: Int = 0,
    /** Relative start/end margins; Int.MIN_VALUE means not set. */
    val start: Int = Int.MIN_VALUE,
    val end: Int = Int.MIN_VALUE,
) {
    public companion object {
        /** Shared all-zero margins; immutable, safe to reuse. */
        public val ZERO: Margins = Margins()
    }
}

/** The attribute ids that view sets handle through per-class rows. View sets add theirs when they register. */
@com.morpho.annot.MorphoInternalApi
public object RareAttrIndex {
    @Volatile
    private var ids: IntArray = IntArray(0)

    /** Bumped whenever ids are added, so per-node results computed earlier are redone. */
    @Volatile
    public var version: Int = 0
        private set

    @Synchronized
    public fun add(newIds: IntArray) {
        val merged = (ids.asList() + newIds.asList()).distinct().sorted().toIntArray()
        if (merged.size == ids.size) return
        ids = merged
        version++
    }

    /** [keys] reduced to the ones in the index, sorted and without repeats. */
    public fun filter(keys: IntArray): IntArray {
        val index = ids
        var out = IntArray(4)
        var n = 0
        for (k in keys) {
            if (java.util.Arrays.binarySearch(index, k) < 0) continue
            if (n == out.size) out = out.copyOf(n * 2)
            out[n++] = k
        }
        java.util.Arrays.sort(out, 0, n)
        var unique = 0
        for (i in 0 until n) if (i == 0 || out[i] != out[i - 1]) out[unique++] = out[i]
        return out.copyOf(unique)
    }
}
