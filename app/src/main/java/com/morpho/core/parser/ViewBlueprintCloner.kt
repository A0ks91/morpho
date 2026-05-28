package com.morpho.core.parser

import android.util.SparseArray
import com.morpho.core.render.Attr

class ViewBlueprintCloner(
    private val template: ViewBlueprint,
    private val diffAttrs: SparseArray<Any?>
) {
    constructor(template: ViewBlueprint) : this(template, SparseArray())

    fun withAttr(keyId: Int, value: Any?): ViewBlueprintCloner {
        val cloned = ViewBlueprintCloner(template, SparseArray<Any?>().also { newAttrs ->
            for (i in 0 until diffAttrs.size()) {
                newAttrs.put(diffAttrs.keyAt(i), diffAttrs.valueAt(i))
            }
        })
        cloned.diffAttrs.put(keyId, value)
        return cloned
    }

    fun withAttrs(attrs: Map<Int, Any?>): ViewBlueprintCloner {
        val cloned = ViewBlueprintCloner(template, SparseArray<Any?>().also { newAttrs ->
            for (i in 0 until diffAttrs.size()) {
                newAttrs.put(diffAttrs.keyAt(i), diffAttrs.valueAt(i))
            }
        })
        attrs.forEach { (k, v) -> cloned.diffAttrs.put(k, v) }
        return cloned
    }

    fun build(): ViewBlueprint {
        val mergedAttrs = SparseArray<Any?>().also { newAttrs ->
            for (i in 0 until template.attrs.size()) {
                newAttrs.put(template.attrs.keyAt(i), template.attrs.valueAt(i))
            }
        }
        for (i in 0 until diffAttrs.size()) {
            val key = diffAttrs.keyAt(i)
            val value = diffAttrs.valueAt(i)
            if (value != null) {
                mergedAttrs.put(key, value)
            } else {
                val idx = mergedAttrs.indexOfKey(key)
                if (idx >= 0) mergedAttrs.removeAt(idx)
            }
        }
        return ViewBlueprint(
            type = template.type,
            id = template.id,
            persistence = template.persistence,
            attrs = mergedAttrs,
            packedAttrs = if (mergedAttrs.size() > 0) PackedAttributeArray.fromSparseArray(mergedAttrs) else null,
            interactKeys = template.interactKeys,
            interactActions = template.interactActions,
            accessKeys = template.accessKeys,
            accessValues = template.accessValues,
            layoutParams = template.layoutParams,
            children = template.children,
            flags = template.flags
        )
    }
}

object ViewTemplateCache {
    private val templates = hashMapOf<String, ViewBlueprint>()
    private const val MAX_SIZE = 16

    fun getTemplate(type: String): ViewBlueprint? = templates[type]

    fun registerTemplate(type: String, blueprint: ViewBlueprint) {
        if (templates.size >= MAX_SIZE) {
            templates.keys.firstOrNull()?.also { templates.remove(it) }
        }
        templates[type] = blueprint
    }

    fun clear() = templates.clear()
}

fun ViewBlueprint.cloneWith(vararg diffs: Pair<Int, Any?>): ViewBlueprint {
    val cloner = ViewBlueprintCloner(this)
    diffs.forEach { (key, value) -> cloner.withAttr(key, value) }
    return cloner.build()
}

fun ViewBlueprint.getDiff(other: ViewBlueprint): Map<Int, Any?> {
    val diffs = mutableMapOf<Int, Any?>()
    for (i in 0 until attrs.size()) {
        val key = attrs.keyAt(i)
        val thisValue = attrs.valueAt(i)
        val otherIdx = other.attrs.indexOfKey(key)
        val otherValue = if (otherIdx >= 0) other.attrs.valueAt(otherIdx) else null
        if (thisValue != otherValue) {
            diffs[key] = otherValue
        }
    }
    for (i in 0 until other.attrs.size()) {
        val key = other.attrs.keyAt(i)
        if (attrs.indexOfKey(key) < 0) {
            diffs[key] = other.attrs.valueAt(i)
        }
    }
    return diffs
}
