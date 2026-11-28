package com.morpho.view.adapter

import android.content.Context
import androidx.recyclerview.widget.RecyclerView
import java.util.concurrent.ConcurrentHashMap

/** Builds a layout manager for a list; [orientation] is RecyclerView.VERTICAL or HORIZONTAL. */
public fun interface ListManagerFactory {
    public fun create(
        context: Context,
        orientation: Int,
        reverse: Boolean,
        spans: Int,
    ): RecyclerView.LayoutManager
}

/**
 * Extra layout manager kinds a layout can name in `layoutManager`, beyond linear, grid and staggered. A module adds its
 * own (Material registers the carousel kinds), so xml itself never links to it.
 */
public object ListLayoutManagers {
    private class Entry(
        val type: Class<out RecyclerView.LayoutManager>,
        val orientationOf: (RecyclerView.LayoutManager) -> Int,
        val factory: ListManagerFactory,
    )

    private val entries = ConcurrentHashMap<String, Entry>()

    private fun key(name: String?): String? = name?.lowercase()?.replace("_", "")?.replace("-", "")?.takeIf { it.isNotEmpty() }

    /**
     * [type] is the class the factory returns and [orientationOf] reads its orientation; a list that already has a
     * manager of that kind and orientation keeps it, so scroll state survives a patch.
     */
    public fun register(
        name: String,
        type: Class<out RecyclerView.LayoutManager>,
        orientationOf: (RecyclerView.LayoutManager) -> Int,
        factory: ListManagerFactory,
    ) {
        entries[key(name)!!] = Entry(type, orientationOf, factory)
    }

    public fun isRegistered(name: String?): Boolean = key(name)?.let { entries.containsKey(it) } ?: false

    /** The manager for a registered [name]: [current] when it already fits, else a new one. Null for an unknown name. */
    public fun resolve(
        name: String?,
        context: Context,
        orientation: Int,
        reverse: Boolean,
        spans: Int,
        current: RecyclerView.LayoutManager?,
    ): RecyclerView.LayoutManager? {
        val e = key(name)?.let { entries[it] } ?: return null
        if (current != null && current.javaClass == e.type && e.orientationOf(current) == orientation) return current
        return e.factory.create(context, orientation, reverse, spans)
    }
}
