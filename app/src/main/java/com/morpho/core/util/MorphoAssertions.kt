package com.morpho.core.util

import android.util.Log
import android.view.View
import android.view.ViewGroup
import com.morpho.core.parser.LayoutNode
import com.morpho.core.parser.ViewBlueprint

object MorphoAssertions {
    private const val TAG = "MorphoAssertions"
    @Volatile var enabled = false

    fun enable() { enabled = true }
    fun disable() { enabled = false }
    fun isEnabled(): Boolean = enabled

    fun checkLayoutNode(node: LayoutNode): Boolean {
        if (!enabled) return true
        
        if (node.type.isEmpty()) {
            Log.w(TAG, "Empty type in LayoutNode")
            return false
        }
        
        val invalidIds = node.children?.filter { it.id?.startsWith(" ") == true }
        if (!invalidIds.isNullOrEmpty()) {
            Log.w(TAG, "Invalid IDs with leading space: $invalidIds")
            return false
        }
        
        return true
    }

    fun checkBlueprint(blueprint: ViewBlueprint): Boolean {
        if (!enabled) return true
        
        if (blueprint.type.isEmpty()) {
            Log.w(TAG, "Empty type in ViewBlueprint")
            return false
        }
        
        for (i in 0 until blueprint.attrs.size()) {
            val key = blueprint.attrs.keyAt(i)
            if (key <= 0) {
                Log.w(TAG, "Non-positive attr key: $key")
                return false
            }
        }
        
        return true
    }

    fun checkViewHierarchy(view: View): Boolean {
        if (!enabled) return true
        
        if (view.id == View.NO_ID && view is ViewGroup && view.childCount > 0) {
            Log.w(TAG, "ViewGroup without ID has children")
        }
        
        return true
    }

    fun assertCondition(condition: Boolean, message: String) {
        if (enabled && !condition) {
            Log.wtf(TAG, message)
        }
    }

    fun checkCondition(tag: String, block: () -> Boolean) {
        if (enabled && !block()) {
            Log.wtf(TAG, "Check failed: $tag")
        }
    }
}

object MorphoDebug {
    const val DEBUG = true
    
    fun logHierarchy(view: View, indent: String = "") {
        if (!MorphoAssertions.isEnabled()) return
        
        val id = if (view.id != View.NO_ID) {
            view.context.resources.getResourceEntryName(view.id)
        } else "NO_ID"
        
        Log.d(TAG, "$indent${view.javaClass.simpleName} [$id]")
        
        if (view is ViewGroup) {
            for (i in 0 until view.childCount) {
                logHierarchy(view.getChildAt(i), "$indent  ")
            }
        }
    }
    
    private const val TAG = "Morpho"
}