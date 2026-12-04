package com.morpho.core.state
import androidx.core.util.isEmpty
import androidx.core.util.size

import android.content.Context
import android.util.SparseArray
import android.view.View
import android.view.ViewGroup
import java.util.concurrent.ConcurrentHashMap

/**
 * Orchestrates per-activity state storage and synchronization.
 * Uses SparseArray for memory-efficient int-keyed state storage.
 *
 * State is keyed by view id: two views that share an id overwrite each other's state, and on
 * restore either one may receive the other's. This matches the platform's own hierarchy state
 * behaviour, and the rule for callers is the same as the platform's: give views whose state
 * matters distinct ids.
 */
public object StateManager {
    private val memoryStore = ConcurrentHashMap<String, SparseArray<ViewState>>()

    public fun saveState(
        context: Context,
        scope: String,
        root: View,
    ) {
        val scopeStore = memoryStore.getOrPut(scope) { SparseArray() }
        synchronized(scopeStore) {
            traverseAndSave(root, scopeStore)
        }
        // One map per call: retaining a reusable map per thread costs more memory than this
        // single allocation saves.
        val map = HashMap<String, ViewState>(scopeStore.size * 2)
        convertToMap(scopeStore, map)
        StateSyncEngine.flushToDisk(context, scope, map)
    }

    public fun restoreState(
        context: Context,
        scope: String,
        root: View,
    ) {
        val scopeStore = memoryStore.getOrPut(scope) { SparseArray() }
        synchronized(scopeStore) {
            if (scopeStore.isEmpty()) {
                StateSyncEngine.readFromDisk(context, scope)?.let { diskMap ->
                    diskMap.forEach { (idKey, state) ->
                        val idInt = idKey.toIntOrNull() ?: return@forEach
                        scopeStore.put(idInt, state)
                    }
                }
            }
            traverseAndRestore(root, scopeStore)
        }
    }

    private fun traverseAndSave(
        view: View,
        store: SparseArray<ViewState>,
    ) {
        val id = view.id
        if (id != View.NO_ID) {
            val serializer = ViewStateRegistry.getSerializer(view.javaClass)
            serializer?.serialize(view)?.let { state ->
                store.put(id, state)
            }
        }

        if (view is ViewGroup) {
            for (i in 0 until view.childCount) {
                traverseAndSave(view.getChildAt(i), store)
            }
        }
    }

    private fun traverseAndRestore(
        view: View,
        store: SparseArray<ViewState>,
    ) {
        val id = view.id
        if (id != View.NO_ID) {
            store.get(id)?.let { state ->
                val serializer = ViewStateRegistry.getSerializer(view.javaClass)
                serializer?.deserialize(view, state)
            }
        }

        if (view is ViewGroup) {
            for (i in 0 until view.childCount) {
                traverseAndRestore(view.getChildAt(i), store)
            }
        }
    }

    private fun convertToMap(
        store: SparseArray<ViewState>,
        reuse: HashMap<String, ViewState>,
    ) {
        reuse.clear()
        for (i in 0 until store.size) {
            reuse[store.keyAt(i).toString()] = store.valueAt(i)
        }
    }

    public fun clearState(scope: String) {
        memoryStore.remove(scope)
    }
}
