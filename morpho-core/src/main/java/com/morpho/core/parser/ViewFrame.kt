package com.morpho.core.parser

import com.morpho.annot.MorphoInternalApi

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

    public val accessKeys: IntArray

    public val accessValues: Array<String?>

    /** The node's children, for the view sets that build their own content from them (a TabLayout's tabs). */
    public val children: List<ViewFrame>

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

    /** Writes every distinct key into [out] from [offset] and returns how many. Needs [attrKeys] capacity. */
    public fun collectKeys(
        out: IntArray,
        offset: Int,
    ): Int
}
