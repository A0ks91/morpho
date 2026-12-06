package com.morpho.core.parser

import com.morpho.annot.MorphoInternalApi
import com.morpho.core.lifecycle.PersistenceMode

/**
 * One node read out of a plan document, without a blueprint: it carries only what a node actually has - its type, id,
 * flags, one attribute store, its layout params and its children - where [ViewBlueprint] carries a dozen fields a
 * decoded node never uses (three legacy attribute stores it leaves empty, and the compiled-path bookkeeping).
 *
 * It is the read path's node, so the read path can stop producing blueprints: an adapter sees exactly [ViewFrame].
 */
@MorphoInternalApi
public class PlanNode(
    override val type: String,
    override val id: String?,
    override val persistence: PersistenceMode,
    public val store: AttributeStore,
    override val flags: Int,
    override val interactKeys: IntArray,
    override val interactActions: Array<ActionBinding>,
    override val accessKeys: IntArray,
    override val accessValues: Array<String?>,
    override val layoutParams: LayoutParamsBlueprint,
    override val children: List<ViewFrame>,
    public val preloadTargets: IntArray?,
) : ViewFrame {
    override var handlerPlan: Any? = null

    @Volatile
    private var rareKeys: IntArray? = null

    @Volatile
    private var rareVersion: Int = -1

    override fun attrValue(keyId: Int): Any? = store.get(keyId)

    override fun getAttr(keyId: Int): Any? = store.get(keyId)

    override fun getIntAttr(
        keyId: Int,
        default: Int,
    ): Int = store.getInt(keyId, default)

    override fun getFloatAttr(
        keyId: Int,
        default: Float,
    ): Float = store.getFloat(keyId, default)

    override fun getBooleanAttr(
        keyId: Int,
        default: Boolean,
    ): Boolean = store.getBoolean(keyId, default)

    override fun getStringAttr(keyId: Int): String? = store.getString(keyId)

    override fun hasAttr(keyId: Int): Boolean = store.hasKey(keyId)

    override fun keyCapacity(): Int = store.size

    override fun collectKeys(
        out: IntArray,
        offset: Int,
    ): Int = store.collectKeys(out, offset)

    override fun attrKeys(): IntArray {
        val out = IntArray(store.size)
        return out.copyOf(store.collectKeys(out, 0))
    }

    /** Worked out once, kept while the view-set registry generation holds, exactly as a compiled node does it. */
    override fun rareAttrKeys(): IntArray {
        val v = RareAttrIndex.version
        val known = rareKeys
        if (known != null && rareVersion == v) return known
        val found = RareAttrIndex.filter(attrKeys())
        rareKeys = found
        rareVersion = v
        return found
    }

    /** Seeds the keys the plan already carried, so a node read from a document does no scan on first use. */
    public fun seedRareAttrKeys(keys: IntArray) {
        rareKeys = keys
        rareVersion = RareAttrIndex.version
    }
}
