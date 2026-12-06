package com.morpho.core.parser

import android.util.SparseArray
import androidx.core.util.size
import com.morpho.core.lifecycle.PersistenceMode

/**
 * The compiled plan as bytes: one record per node, in document order, with nothing that has to be rebuilt on the
 * way in. A node carries its type, id, persistence, every attribute exactly once, its interactions, its
 * accessibility values, its layout params and its children, and each of those sections is announced by a bit so a
 * node that does not have one pays a byte rather than a field.
 *
 * Reading a plan produces [ViewBlueprint]s directly: no tree, no compiler, no per-node lookup of a name.
 */
@com.morpho.annot.MorphoInternalApi
public object PlanCodec {
    /** The type is written as a string because the catalog does not know it. */
    private const val TYPE_LITERAL = 0

    // Layout params: a field mask, then only the fields it names.
    private const val P_WIDTH = 1
    private const val P_HEIGHT = 2
    private const val P_LEFT = 4
    private const val P_TOP = 8
    private const val P_RIGHT = 16
    private const val P_BOTTOM = 32
    private const val P_START = 64
    private const val P_END = 128
    private const val P_WEIGHT = 256
    private const val P_GRAVITY = 512

    // Node sections. One byte per node says which follow.
    private const val F_INTERACT = 8
    private const val F_ACCESS = 16
    private const val F_EXTRAS = 32
    private const val F_PRELOAD = 64
    private const val F_RARE = 128

    private val EMPTY_INTS = IntArray(0)
    private val EMPTY_ACTIONS: Array<ActionBinding> = emptyArray()
    private val EMPTY_STRINGS: Array<String?> = emptyArray()

    public fun encode(root: ViewBlueprint): ByteArray = encode(listOf(root))

    public fun encode(roots: List<ViewBlueprint>): ByteArray {
        val w = PlanWriter()
        w.varint(roots.size)
        for (r in roots) node(w, r)
        return w.toByteArray()
    }

    /** Reads the plan starting at [offset]; the caller has already read whatever comes before it. */
    public fun decode(
        bytes: ByteArray,
        offset: Int = 0,
    ): List<ViewBlueprint> {
        val r = PlanReader(bytes, offset)
        val count = r.varint()
        val out = ArrayList<ViewBlueprint>(count)
        for (i in 0 until count) out.add(node(r))
        return out
    }

    public fun decodeOne(
        bytes: ByteArray,
        offset: Int = 0,
    ): ViewBlueprint = decode(bytes, offset)[0]

    /**
     * The same document read into [PlanNode]s instead of blueprints: the read path's own node, with no legacy stores and
     * no compiled-path fields to leave empty. Same bytes, same values, fewer objects per node.
     */
    public fun decodeNodes(
        bytes: ByteArray,
        offset: Int = 0,
    ): List<PlanNode> {
        val r = PlanReader(bytes, offset)
        val count = r.varint()
        val out = ArrayList<PlanNode>(count)
        for (i in 0 until count) out.add(planNode(r))
        return out
    }

    private fun planNode(r: PlanReader): PlanNode {
        val flags = r.varint()
        val typeId = r.varint()
        val type = if (typeId == TYPE_LITERAL) r.str()!! else MorphoCatalog.viewTypeName(typeId) ?: error("unknown view type id $typeId")
        val id = r.str()
        val persistence = PersistenceMode.entries[r.varint()]
        val bits = r.varint()

        val attrCount = r.varint()
        val attrs = AttributeStore.builder(attrCount)
        repeat(attrCount) { attrs.put(r.varint(), value(r)) }
        val store = attrs.build()

        val rare = if (bits and F_RARE != 0) r.ints() else null

        var interactKeys = EMPTY_INTS
        var actions: Array<ActionBinding> = EMPTY_ACTIONS
        if (bits and F_INTERACT != 0) {
            interactKeys = r.ints()
            actions = Array(r.varint()) { action(r) }
        }

        var accessKeys = EMPTY_INTS
        var accessValues: Array<String?> = EMPTY_STRINGS
        if (bits and F_ACCESS != 0) {
            accessKeys = r.ints()
            accessValues = arrayOfNulls(r.varint())
            for (i in accessValues.indices) accessValues[i] = r.str()
        }

        val params = params(r)

        val childCount = r.varint()
        val children: List<ViewFrame> =
            if (childCount == 0) {
                emptyList()
            } else {
                val kids = ArrayList<ViewFrame>(childCount)
                for (i in 0 until childCount) kids.add(planNode(r))
                kids
            }

        var extras: LinkedHashMap<String, Any>? = null
        if (bits and F_EXTRAS != 0) {
            val extraCount = r.varint()
            extras = LinkedHashMap<String, Any>(extraCount * 2)
            repeat(extraCount) {
                val k = r.str()!!
                extras!![k] = value(r)!!
            }
        }

        val preload = if (bits and F_PRELOAD != 0) r.ints() else null

        val node =
            PlanNode(
                type = type,
                id = id,
                persistence = persistence,
                store = store,
                flags = flags,
                interactKeys = interactKeys,
                interactActions = actions,
                accessKeys = accessKeys,
                accessValues = accessValues,
                layoutParams = if (extras == null) params else params.copy(extras = extras),
                children = children,
                preloadTargets = preload,
            )
        if (rare != null) node.seedRareAttrKeys(rare)
        return node
    }

    private fun node(
        w: PlanWriter,
        bp: ViewBlueprint,
    ) {
        val extras = bp.layoutParams.extras
        val preload = bp.preloadTargets
        val rare = bp.rareAttrKeys()
        var bits = 0
        if (bp.interactKeys.isNotEmpty()) bits = bits or F_INTERACT
        if (bp.accessKeys.isNotEmpty()) bits = bits or F_ACCESS
        if (!extras.isNullOrEmpty()) bits = bits or F_EXTRAS
        if (preload != null && preload.isNotEmpty()) bits = bits or F_PRELOAD
        if (rare.isNotEmpty()) bits = bits or F_RARE

        w.varint(bp.flags)
        val typeId = MorphoCatalog.viewTypeId(bp.type)
        if (typeId == TYPE_LITERAL) {
            w.varint(TYPE_LITERAL)
            w.str(bp.type)
        } else {
            w.varint(typeId)
        }
        w.str(bp.id)
        w.varint(bp.persistence.ordinal)
        w.varint(bits)

        // Every attribute exactly once. The blueprint keeps them in up to three parallel stores, so the union is
        // walked here and each value written as the type it is.
        val keys = bp.attrKeys()
        w.varint(keys.size)
        for (key in keys) {
            w.varint(key)
            value(w, bp.attrValue(key))
        }

        if (bits and F_RARE != 0) w.ints(rare)

        if (bits and F_INTERACT != 0) {
            w.ints(bp.interactKeys)
            w.varint(bp.interactActions.size)
            for (a in bp.interactActions) action(w, a)
        }

        if (bits and F_ACCESS != 0) {
            w.ints(bp.accessKeys)
            w.varint(bp.accessValues.size)
            for (v in bp.accessValues) w.str(v)
        }

        params(w, bp.layoutParams)

        w.varint(bp.children.size)
        for (c in bp.children) node(w, c)

        if (bits and F_EXTRAS != 0 && !extras.isNullOrEmpty()) {
            w.varint(extras.size)
            for ((k, v) in extras) {
                w.str(k)
                value(w, v)
            }
        }

        if (bits and F_PRELOAD != 0 && preload != null) w.ints(preload)
    }

    private fun node(r: PlanReader): ViewBlueprint {
        val flags = r.varint()
        val typeId = r.varint()
        val type = if (typeId == TYPE_LITERAL) r.str()!! else MorphoCatalog.viewTypeName(typeId) ?: error("unknown view type id $typeId")
        val id = r.str()
        val persistence = PersistenceMode.entries[r.varint()]
        val bits = r.varint()

        // One list in the file and one store in the node: no split into typed, packed and sparse on the way in,
        // and no reader left to guess which of the three holds a key.
        val attrCount = r.varint()
        val attrs = AttributeStore.builder(attrCount)
        repeat(attrCount) { attrs.put(r.varint(), value(r)) }
        val store = attrs.build()

        val rare = if (bits and F_RARE != 0) r.ints() else null

        var interactKeys = EMPTY_INTS
        var actions: Array<ActionBinding> = EMPTY_ACTIONS
        if (bits and F_INTERACT != 0) {
            interactKeys = r.ints()
            actions = Array(r.varint()) { action(r) }
        }

        var accessKeys = EMPTY_INTS
        var accessValues: Array<String?> = EMPTY_STRINGS
        if (bits and F_ACCESS != 0) {
            accessKeys = r.ints()
            accessValues = arrayOfNulls(r.varint())
            for (i in accessValues.indices) accessValues[i] = r.str()
        }

        val params = params(r)

        // A leaf is the common node and needs no list at all: an empty ArrayList per leaf was one allocation per node
        // for nothing.
        val childCount = r.varint()
        val children: List<ViewBlueprint> =
            if (childCount == 0) {
                emptyList()
            } else {
                val kids = ArrayList<ViewBlueprint>(childCount)
                for (i in 0 until childCount) kids.add(node(r))
                kids
            }

        var extras: LinkedHashMap<String, Any>? = null
        if (bits and F_EXTRAS != 0) {
            val extraCount = r.varint()
            extras = LinkedHashMap<String, Any>(extraCount * 2)
            repeat(extraCount) {
                val k = r.str()!!
                extras!![k] = value(r)!!
            }
        }

        val preload = if (bits and F_PRELOAD != 0) r.ints() else null

        val bp =
            ViewBlueprint(
                type = type,
                id = id,
                persistence = persistence,
                typedAttrs = null,
                packedAttrs = null,
                store = store,
                interactKeys = interactKeys,
                interactActions = actions,
                accessKeys = accessKeys,
                accessValues = accessValues,
                // Only a node with extras needs its own layout params; the decoded params are otherwise shared as-is.
                layoutParams = if (extras == null) params else params.copy(extras = extras),
                children = children,
                flags = flags,
                preloadTargets = preload,
            )
        if (rare != null) bp.seedRareAttrKeys(rare)
        return bp
    }

    /** Layout params as a field mask and only the fields it names; the sentinels cost one byte, not five. */
    private fun params(
        w: PlanWriter,
        lp: LayoutParamsBlueprint,
    ) {
        var mask = 0
        if (lp.width != 0) mask = mask or P_WIDTH
        if (lp.height != 0) mask = mask or P_HEIGHT
        if (lp.margins.left != 0) mask = mask or P_LEFT
        if (lp.margins.top != 0) mask = mask or P_TOP
        if (lp.margins.right != 0) mask = mask or P_RIGHT
        if (lp.margins.bottom != 0) mask = mask or P_BOTTOM
        if (lp.margins.start != Int.MIN_VALUE) mask = mask or P_START
        if (lp.margins.end != Int.MIN_VALUE) mask = mask or P_END
        if (lp.weight != 0f) mask = mask or P_WEIGHT
        if (lp.gravity != 0) mask = mask or P_GRAVITY
        w.varint(mask)
        if (mask and P_WIDTH != 0) w.zigzag(lp.width)
        if (mask and P_HEIGHT != 0) w.zigzag(lp.height)
        if (mask and P_LEFT != 0) w.zigzag(lp.margins.left)
        if (mask and P_TOP != 0) w.zigzag(lp.margins.top)
        if (mask and P_RIGHT != 0) w.zigzag(lp.margins.right)
        if (mask and P_BOTTOM != 0) w.zigzag(lp.margins.bottom)
        if (mask and P_START != 0) w.zigzag(lp.margins.start)
        if (mask and P_END != 0) w.zigzag(lp.margins.end)
        if (mask and P_WEIGHT != 0) w.zigzag(java.lang.Float.floatToRawIntBits(lp.weight))
        if (mask and P_GRAVITY != 0) w.zigzag(lp.gravity)
    }

    private fun params(r: PlanReader): LayoutParamsBlueprint {
        val mask = r.varint()
        val width = if (mask and P_WIDTH != 0) r.zigzag() else 0
        val height = if (mask and P_HEIGHT != 0) r.zigzag() else 0
        val left = if (mask and P_LEFT != 0) r.zigzag() else 0
        val top = if (mask and P_TOP != 0) r.zigzag() else 0
        val right = if (mask and P_RIGHT != 0) r.zigzag() else 0
        val bottom = if (mask and P_BOTTOM != 0) r.zigzag() else 0
        val start = if (mask and P_START != 0) r.zigzag() else Int.MIN_VALUE
        val end = if (mask and P_END != 0) r.zigzag() else Int.MIN_VALUE
        val weight = if (mask and P_WEIGHT != 0) java.lang.Float.intBitsToFloat(r.zigzag()) else 0f
        val gravity = if (mask and P_GRAVITY != 0) r.zigzag() else 0
        return LayoutParamsBlueprint(width, height, Margins(left, top, right, bottom, start, end), weight, gravity, null)
    }

    private fun action(
        w: PlanWriter,
        a: ActionBinding,
    ) {
        w.str(a.action)
        w.str(a.target)
        w.varint(if (a.debounceMs == null) 0 else a.debounceMs + 1)
        w.varint(
            when (a.preventDoubleTap) {
                null -> 0
                true -> 2
                false -> 1
            },
        )
        w.varint(if (a.doubleTapWindowMs == null) 0 else a.doubleTapWindowMs + 1)
        w.str(a.validator)
    }

    private fun action(r: PlanReader): ActionBinding {
        val action = r.str()!!
        val target = r.str()
        val debounce = r.varint().let { if (it == 0) null else it - 1 }
        val prevent =
            when (r.varint()) {
                2 -> true
                1 -> false
                else -> null
            }
        val window = r.varint().let { if (it == 0) null else it - 1 }
        val validator = r.str()
        return ActionBinding(action, target, debounce, prevent, window, validator)
    }

    private fun value(
        w: PlanWriter,
        v: Any?,
    ) {
        when (v) {
            is Int -> {
                w.varint(MorphoBinary.T_INT)
                w.zigzag(v)
            }
            is Float -> {
                w.varint(MorphoBinary.T_FLOAT)
                w.zigzag(v.toRawBits())
            }
            is Boolean -> w.varint(if (v) MorphoBinary.T_TRUE else MorphoBinary.T_FALSE)
            is String -> {
                w.varint(MorphoBinary.T_STRING)
                w.str(v)
            }
            is Long -> {
                w.varint(MorphoBinary.T_LONG)
                w.zigzag((v ushr 32).toInt())
                w.zigzag(v.toInt())
            }
            is Double -> {
                val bits = v.toRawBits()
                w.varint(MorphoBinary.T_DOUBLE)
                w.zigzag((bits ushr 32).toInt())
                w.zigzag(bits.toInt())
            }
            else -> throw IllegalArgumentException("a plan cannot carry a ${v?.javaClass?.name}")
        }
    }

    private fun value(r: PlanReader): Any? =
        when (val t = r.varint()) {
            MorphoBinary.T_INT -> r.zigzag()
            MorphoBinary.T_FLOAT -> java.lang.Float.intBitsToFloat(r.zigzag())
            MorphoBinary.T_FALSE -> false
            MorphoBinary.T_TRUE -> true
            MorphoBinary.T_STRING -> r.str()
            MorphoBinary.T_LONG -> (r.zigzag().toLong() shl 32) or (r.zigzag().toLong() and 0xFFFFFFFFL)
            MorphoBinary.T_DOUBLE -> java.lang.Double.longBitsToDouble((r.zigzag().toLong() shl 32) or (r.zigzag().toLong() and 0xFFFFFFFFL))
            else -> throw IllegalArgumentException("a plan cannot carry value type $t")
        }
}
