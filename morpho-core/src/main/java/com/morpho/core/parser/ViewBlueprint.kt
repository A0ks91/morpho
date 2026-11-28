package com.morpho.core.parser

import android.util.SparseArray
import com.morpho.core.lifecycle.PersistenceMode

private val MISSING_SENTINEL = Any()
private val EMPTY_INT_ARRAY = IntArray(0)
private val EMPTY_ACTIONS: Array<ActionBinding> = emptyArray()
private val EMPTY_STRINGS: Array<String?> = emptyArray()

public data class ViewBlueprint(
    val type: String,
    val id: String?,
    val persistence: PersistenceMode = PersistenceMode.TRANSIENT,
    val attrs: SparseArray<Any?> = SparseArray(),
    val typedAttrs: TypedAttributeArray? = null,
    val packedAttrs: PackedAttributeArray? = null,
    val interactKeys: IntArray = EMPTY_INT_ARRAY,
    val interactActions: Array<ActionBinding> = EMPTY_ACTIONS,
    val accessKeys: IntArray = EMPTY_INT_ARRAY,
    val accessValues: Array<String?> = EMPTY_STRINGS,
    val layoutParams: LayoutParamsBlueprint = LayoutParamsBlueprint.DEFAULT,
    val children: List<ViewBlueprint> = emptyList(),
    val flags: Int = 0,
    val preloadTargets: IntArray? = null,
) {
    public fun deepCopy(): ViewBlueprint {
        val newAttrs = attrs.clone()
        return copy(
            attrs = newAttrs,
            typedAttrs = typedAttrs?.copy(),
            packedAttrs = packedAttrs?.copy(),
        )
    }

    /**
     * Handlers resolved for this node by a view set (see FamilyAttrs), kept so a blueprint inflated many times pays
     * the lookup once. Not part of equality or copies; any attribute change drops it.
     */
    @com.morpho.annot.MorphoInternalApi
    @Volatile
    public var handlerPlan: Any? = null

    /** Every attribute key this node holds, from all three stores, unsorted and possibly repeated across stores. Allocates; for one-time planning, not per-view work. */
    public fun attrKeys(): IntArray {
        val packed = packedAttrs
        val typed = typedAttrs
        val sparse = attrs.size()
        val out =
            IntArray(
                (packed?.size ?: 0) + (typed?.let { it.intKeys.size + it.floatKeys.size + it.boolKeys.size + it.stringKeys.size } ?: 0) + sparse,
            )
        var n = 0
        if (packed != null) for (i in 0 until packed.size) out[n++] = packed.keyAt(i)
        if (typed != null) {
            for (k in typed.intKeys) out[n++] = k
            for (k in typed.floatKeys) out[n++] = k
            for (k in typed.boolKeys) out[n++] = k
            for (k in typed.stringKeys) out[n++] = k
        }
        for (i in 0 until sparse) out[n++] = attrs.keyAt(i)
        return out
    }

    public fun isFocusable(): Boolean = (flags and 1) != 0

    public fun isClickable(): Boolean = (flags and 2) != 0

    public fun getVisibility(): Int = (flags shr 2) and 0x3

    public fun isOpaque(): Boolean = (flags and (1 shl 4)) != 0

    public fun getAttr(keyId: Int): Any? {
        val value = attrs.get(keyId, MISSING_SENTINEL)
        return if (value === MISSING_SENTINEL) null else value
    }

    public fun getIntAttr(
        keyId: Int,
        default: Int = 0,
    ): Int {
        packedAttrs?.let { return it.getInt(keyId, default) }
        typedAttrs?.let { return it.getInt(keyId, default) }
        val v = getAttr(keyId)
        return when (v) {
            is Number -> v.toInt()
            else -> default
        }
    }

    public fun getFloatAttr(
        keyId: Int,
        default: Float = 0f,
    ): Float {
        packedAttrs?.let { return it.getFloat(keyId, default) }
        typedAttrs?.let { return it.getFloat(keyId, default) }
        val v = getAttr(keyId)
        return when (v) {
            is Number -> v.toFloat()
            else -> default
        }
    }

    public fun getBooleanAttr(
        keyId: Int,
        default: Boolean = false,
    ): Boolean {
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
    public fun getStringAttr(keyId: Int): String? {
        typedAttrs?.getString(keyId)?.let { return it }
        val v = getAttr(keyId)
        return v?.toString()
    }

    public fun setAttr(
        keyId: Int,
        value: Any?,
    ) {
        attrs.put(keyId, value)
        handlerPlan = null
    }

    /** True when any store (packed, typed or sparse) holds [keyId]. */
    public fun hasAttr(keyId: Int): Boolean {
        if (packedAttrs?.hasKey(keyId) == true) return true
        typedAttrs?.let {
            if (it.intKeys.binarySearch(keyId) >= 0 ||
                it.floatKeys.binarySearch(keyId) >= 0 ||
                it.boolKeys.binarySearch(keyId) >= 0 ||
                it.stringKeys.binarySearch(keyId) >= 0
            ) {
                return true
            }
        }
        return attrs.indexOfKey(keyId) >= 0
    }

    public fun removeAttr(keyId: Int): Any? {
        val idx = attrs.indexOfKey(keyId)
        if (idx < 0) return null
        val value = attrs.valueAt(idx)
        attrs.removeAt(idx)
        handlerPlan = null
        return value
    }

    public fun getAttrCount(): Int =
        packedAttrs?.size
            ?: typedAttrs?.let { it.intKeys.size + it.floatKeys.size + it.boolKeys.size + it.stringKeys.size }
            ?: attrs.size()

    public fun getInteraction(eventId: Int): ActionBinding? {
        for (i in interactKeys.indices) {
            if (interactKeys[i] == eventId) return interactActions[i]
        }
        return null
    }

    public fun getAccess(keyId: Int): String? {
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
        return attrsAreEqual(other)
    }

    private fun attrsAreEqual(other: ViewBlueprint): Boolean {
        // If both have packedAttrs, compare those (sorted, O(n))
        if (packedAttrs != null && other.packedAttrs != null) {
            return packedAttrs == other.packedAttrs
        }
        // If both have typedAttrs, compare those
        if (typedAttrs != null && other.typedAttrs != null) {
            return typedAttrs == other.typedAttrs
        }
        // Fall back to SparseArray comparison
        val size = attrs.size()
        if (size != other.attrs.size()) return false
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

        // Use packed/typed attrs for hash if available (more efficient)
        if (packedAttrs != null) {
            result = 31 * result + packedAttrs.hashCode()
        } else if (typedAttrs != null) {
            result = 31 * result + typedAttrs.hashCode()
        } else {
            val size = attrs.size()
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
