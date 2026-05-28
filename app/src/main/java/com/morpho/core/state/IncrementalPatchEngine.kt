package com.morpho.core.state

import android.util.SparseArray
import android.view.View
import com.morpho.core.render.Attr
import com.morpho.core.parser.ViewBlueprint

object IncrementalPatchEngine {
    private val blueprintCache = SparseArray<ViewBlueprint>()
    private val lastAppliedHash = SparseArray<Int>()

    fun applyIncremental(view: View, newBlueprint: ViewBlueprint, oldBlueprint: ViewBlueprint?): PatchResult {
        if (oldBlueprint == null) {
            return PatchResult(applyFull(view, newBlueprint), 0, 0)
        }
        var applied = 0
        var skipped = 0
        for (i in 0 until newBlueprint.getAttrCount()) {
            val key = newBlueprint.packedAttrs?.keys?.get(i) ?: newBlueprint.attrs.keyAt(i)
            val newValue = newBlueprint.getAttr(key)
            val oldValue = oldBlueprint.getAttr(key)
            if (ChangeTracker.hasChanged(oldValue, newValue)) {
                applyAttribute(view, key, newValue)
                applied++
            } else skipped++
        }
        return PatchResult(applied, skipped, newBlueprint.getAttrCount())
    }

    private fun applyFull(view: View, blueprint: ViewBlueprint): Int {
        var applied = 0
        val count = blueprint.getAttrCount()
        for (i in 0 until count) {
            val key = blueprint.packedAttrs?.keys?.get(i) ?: blueprint.attrs.keyAt(i)
            val value = blueprint.getAttr(key)
            applyAttribute(view, key, value)
            applied++
        }
        return applied
    }

    private fun applyAttribute(view: View, key: Int, value: Any?) {
        when (key) {
            Attr.TEXT -> if (view is android.widget.TextView) {
                val str = value?.toString() ?: ""
                if (view.text != str) view.text = str
            }
            Attr.VISIBILITY -> {
                val s = value as? String
                val v = if (value is Int) value
                else if (s != null && s.equals("gone", ignoreCase = true)) View.GONE
                else if (s != null && s.equals("invisible", ignoreCase = true)) View.INVISIBLE
                else View.VISIBLE
                if (view.visibility != v) view.visibility = v
            }
            Attr.ALPHA -> {
                val a = (value as? Number)?.toFloat() ?: 1.0f
                if (view.alpha != a) view.alpha = a
            }
            Attr.BACKGROUND -> if (value is Int) view.setBackgroundColor(value)
        }
    }

    fun cacheBlueprint(viewId: Int, blueprint: ViewBlueprint) {
        blueprintCache.put(viewId, blueprint)
    }

    fun getCachedBlueprint(viewId: Int): ViewBlueprint? {
        return blueprintCache.get(viewId)
    }

    fun getLastHash(viewId: Int): Int = lastAppliedHash.get(viewId)

    fun setLastHash(viewId: Int, hash: Int) {
        lastAppliedHash.put(viewId, hash)
    }

    fun invalidate(viewId: Int) {
        blueprintCache.remove(viewId)
        lastAppliedHash.remove(viewId)
    }

    fun clearCache() {
        blueprintCache.clear()
        lastAppliedHash.clear()
    }

    fun getCacheSize(): Int = blueprintCache.size()
}

data class PatchResult(
    val applied: Int,
    val skipped: Int,
    val total: Int
)

object BlueprintVersionManager {
    private val versions = SparseArray<Long>()
    private val versionTimestamps = SparseArray<Long>()
    private var globalVersion = 0L

    fun getVersion(viewId: Int): Long = versions.get(viewId)

    fun setVersion(viewId: Int, version: Long) {
        versions.put(viewId, version)
    }

    fun incrementVersion(viewId: Int): Long {
        globalVersion++
        versions.put(viewId, globalVersion)
        versionTimestamps.put(viewId, System.currentTimeMillis())
        return globalVersion
    }

    fun shouldUpdate(viewId: Int, minVersion: Long): Boolean {
        val current = versions.get(viewId)
        return current > minVersion
    }

    fun getAge(viewId: Int): Long {
        return System.currentTimeMillis() - versionTimestamps.get(viewId)
    }

    fun clear() {
        versions.clear()
        versionTimestamps.clear()
    }
}