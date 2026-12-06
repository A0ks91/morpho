package com.morpho.core.parser

import com.morpho.annot.MorphoInternalApi
import com.morpho.core.lifecycle.PersistenceMode

/**
 * What an adapter is allowed to read from a node: its type, its attribute values by id, and the few flags and
 * access fields the framework works out for it. Nothing here exposes a store, so an adapter cannot come to depend
 * on which of the three stores a value happens to live in - the reason the three stores are going away.
 *
 * ViewBlueprint implements this, so a blueprint can be passed where a frame is expected while the adapters are
 * migrated one set at a time. Once the read path stops producing blueprints, this is all an adapter will see.
 */
@MorphoInternalApi
public interface ViewFrame {
    public val type: String

    public val id: String?

    public val flags: Int

    public val interactKeys: IntArray

    /** The action each key in [interactKeys] runs, index for index. */
    public val interactActions: Array<ActionBinding>

    /** Whether the view is kept across screens, which is what the pool needs to know before it constructs one. */
    public val persistence: PersistenceMode

    /** Width, height, margins, weight and gravity, which a parent applies to this node's view when it adds it. */
    public val layoutParams: LayoutParamsBlueprint

    public val accessKeys: IntArray

    public val accessValues: Array<String?>

    /** The node's children, for the view sets that build their own content from them (a TabLayout's tabs). */
    public val children: List<ViewFrame>

    /**
     * A slot for something worked out from this node and worth keeping while it lives - the handler plan a view set
     * resolves for it. Not part of equality: two nodes with the same attributes are the same node whether or not
     * one of them has been through a view set.
     */
    public var handlerPlan: Any?

    /** The access value for [keyId] - a content description or a focus target - or null. */
    public fun getAccess(keyId: Int): String? {
        for (i in accessKeys.indices) {
            if (accessKeys[i] == keyId) return accessValues[i]
        }
        return null
    }

    public fun isFocusable(): Boolean = (flags and 1) != 0

    public fun isClickable(): Boolean = (flags and 2) != 0

    /** The value held for [keyId] as the type it really is, or null when the node does not hold it. */
    public fun attrValue(keyId: Int): Any?

    public fun getAttr(keyId: Int): Any?

    public fun getIntAttr(
        keyId: Int,
        default: Int = 0,
    ): Int

    public fun getFloatAttr(
        keyId: Int,
        default: Float = 0f,
    ): Float

    public fun getBooleanAttr(
        keyId: Int,
        default: Boolean = false,
    ): Boolean

    public fun getStringAttr(keyId: Int): String?

    public fun hasAttr(keyId: Int): Boolean

    /** Every distinct attribute key this node holds, unsorted. Allocates; for one-time planning, not per-view work. */
    public fun attrKeys(): IntArray

    /**
     * The keys a view set handles through its per-class rows. A compiled node works them out once at compile time;
     * the apply path asks for them before handing a node to a view set.
     */
    public fun rareAttrKeys(): IntArray

    /** Upper bound on what [collectKeys] can write: every store counted once, no allocation. */
    public fun keyCapacity(): Int

    /** Writes every distinct key into [out] from [offset] and returns how many. Needs [attrKeys] capacity. */
    public fun collectKeys(
        out: IntArray,
        offset: Int,
    ): Int
}
