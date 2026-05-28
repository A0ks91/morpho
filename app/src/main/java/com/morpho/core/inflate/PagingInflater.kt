package com.morpho.core.inflate

import android.content.Context
import android.view.View
import android.view.ViewGroup
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.morpho.core.parser.BlueprintCompiler
import com.morpho.core.parser.MoshiStreamingParser
import com.morpho.core.parser.ViewBlueprint
import com.morpho.core.view.ViewFactoryRegistry
import com.morpho.view.adapter.ViewAdapter
import java.io.ByteArrayInputStream
import java.util.concurrent.ConcurrentHashMap

class PagingInflater(
    private val context: Context,
    private val itemBlueprint: ViewBlueprint,
    private val pageSize: Int = 20
) {
    private val parser = MoshiStreamingParser()
    private val compiler = BlueprintCompiler()
    private val inflater = ViewInflator(context)
    private val loadedPages = ConcurrentHashMap<Int, List<ViewBlueprint>>()

    fun createRecyclerView(container: ViewGroup): RecyclerView {
        val rv = RecyclerView(context).apply {
            layoutManager = LinearLayoutManager(context)
        }
        rv.adapter = PagingAdapter()
        return rv
    }

    fun submitPage(pageIndex: Int, jsonItems: List<String>) {
        val blueprints = jsonItems.map { json ->
            val node = parser.parse(ByteArrayInputStream(json.toByteArray()))
            compiler.compile(node)
        }
        loadedPages[pageIndex] = blueprints
    }

    fun clear() {
        loadedPages.clear()
    }

    private inner class PagingAdapter : RecyclerView.Adapter<PagingViewHolder>() {
        private var totalCount = 0

        fun setTotalCount(count: Int) { totalCount = count }

        override fun getItemCount(): Int = totalCount

        override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): PagingViewHolder {
            val itemView = ViewInflator(parent.context).inflate(itemBlueprint)
            return PagingViewHolder(itemView)
        }

        override fun onBindViewHolder(holder: PagingViewHolder, position: Int) {
            val pageIndex = position / pageSize
            val offset = position % pageSize
            val page = loadedPages[pageIndex]
            val bp = page?.getOrNull(offset) ?: return
            @Suppress("UNCHECKED_CAST")
            val adapter = ViewFactoryRegistry.getAdapter(bp.type) as? ViewAdapter<View>
            adapter?.let { a ->
                val view = holder.itemView
                a.applyAttributes(view, bp)
                view.visibility = when (bp.getVisibility()) {
                    0 -> View.VISIBLE; 1 -> View.INVISIBLE; 2 -> View.GONE
                    else -> View.VISIBLE
                }
                view.isFocusable = bp.isFocusable()
                view.isClickable = bp.isClickable()
            }
        }
    }

    private class PagingViewHolder(itemView: View) : RecyclerView.ViewHolder(itemView)
}
