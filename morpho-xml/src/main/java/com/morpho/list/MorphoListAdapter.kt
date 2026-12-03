package com.morpho.list

import android.view.View
import android.view.ViewGroup
import androidx.recyclerview.widget.AsyncListDiffer
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListUpdateCallback
import androidx.recyclerview.widget.RecyclerView

/**
 * RecyclerView adapter with background DiffUtil, several item view types, header and footer
 * views, item clicks and a load-more callback.
 *
 * Item views are built by [createItemView] (for example from a Morpho template via
 * `Morpho.inflate`) and filled by [bindItem]; both are plain lambdas so the adapter holds no
 * layout knowledge. ViewHolders are reused by RecyclerView; [bindItem] must set every value it
 * owns, because a recycled view still shows the previous item.
 */
public class MorphoListAdapter<T : Any>(
    private val sameItem: (T, T) -> Boolean,
    private val sameContents: (T, T) -> Boolean = { a, b -> a == b },
    private val viewTypeOf: (T) -> Int = { 0 },
    private val createItemView: (parent: ViewGroup, viewType: Int) -> View,
    private val bindItem: (view: View, item: T, position: Int) -> Unit,
) : RecyclerView.Adapter<MorphoListAdapter.Holder>() {
    public class Holder internal constructor(
        view: View,
    ) : RecyclerView.ViewHolder(view)

    private val headers = ArrayList<View>()
    private val footers = ArrayList<View>()

    // A header's or footer's view type follows the view, not its position: RecyclerView pools holders by type.
    private val headerTypes = ArrayList<Int>()
    private val footerTypes = ArrayList<Int>()
    private var nextExtraType = 0

    private val differ =
        AsyncListDiffer(
            object : ListUpdateCallback {
                override fun onInserted(
                    position: Int,
                    count: Int,
                ) = notifyItemRangeInserted(position + headers.size, count)

                override fun onRemoved(
                    position: Int,
                    count: Int,
                ) = notifyItemRangeRemoved(position + headers.size, count)

                override fun onMoved(
                    from: Int,
                    to: Int,
                ) = notifyItemMoved(from + headers.size, to + headers.size)

                override fun onChanged(
                    position: Int,
                    count: Int,
                    payload: Any?,
                ) = notifyItemRangeChanged(position + headers.size, count, payload)
            },
            androidx.recyclerview.widget.AsyncDifferConfig
                .Builder(
                    object : DiffUtil.ItemCallback<T>() {
                        override fun areItemsTheSame(
                            o: T,
                            n: T,
                        ): Boolean = sameItem(o, n)

                        override fun areContentsTheSame(
                            o: T,
                            n: T,
                        ): Boolean = sameContents(o, n)
                    },
                ).build(),
        )

    /** Called with (item, position in the data list, item view) on click. Null disables clicks. */
    public var onItemClick: ((item: T, position: Int, view: View) -> Unit)? = null

    /** Called once when the last [loadMoreThreshold] items come into view; call [loadMoreDone] to re-arm. */
    public var onLoadMore: (() -> Unit)? = null
    public var loadMoreThreshold: Int = 3
    private var loadMoreArmed = true

    /** Current data (headers and footers excluded). */
    public val items: List<T> get() = differ.currentList

    public fun submitList(
        list: List<T>?,
        onCommitted: Runnable? = null,
    ) {
        differ.submitList(list, onCommitted)
    }

    public fun itemAt(position: Int): T? = items.getOrNull(position)

    /** Re-arms [onLoadMore] after a page finished loading. */
    public fun loadMoreDone() {
        loadMoreArmed = true
    }

    public fun addHeader(view: View) {
        headers.add(view)
        headerTypes.add(nextExtraType++)
        notifyItemInserted(headers.size - 1)
    }

    public fun addFooter(view: View) {
        footers.add(view)
        footerTypes.add(nextExtraType++)
        notifyItemInserted(itemCount - 1)
    }

    public fun removeHeader(view: View) {
        val i = headers.indexOf(view)
        if (i >= 0) {
            headers.removeAt(i)
            headerTypes.removeAt(i)
            notifyItemRemoved(i)
        }
    }

    public fun removeFooter(view: View) {
        val i = footers.indexOf(view)
        if (i < 0) return
        val pos = headers.size + items.size + i
        footers.removeAt(i)
        footerTypes.removeAt(i)
        notifyItemRemoved(pos)
    }

    override fun getItemCount(): Int = headers.size + items.size + footers.size

    override fun getItemViewType(position: Int): Int =
        when {
            position < headers.size -> HEADER_BASE + headerTypes[position]
            position >= headers.size + items.size -> FOOTER_BASE + footerTypes[position - headers.size - items.size]
            else -> viewTypeOf(items[position - headers.size]).also { if (!(it >= 0 && it < HEADER_BASE)) throw com.morpho.core.error.MorphoException(com.morpho.core.error.MorphoException.Code.ARGUMENT, "view type out of range") }
        }

    override fun onCreateViewHolder(
        parent: ViewGroup,
        viewType: Int,
    ): Holder =
        when {
            viewType >= FOOTER_BASE ->
                Holder(
                    footers[footerTypes.indexOf(viewType - FOOTER_BASE).also { if (it < 0) throw com.morpho.core.error.MorphoException(com.morpho.core.error.MorphoException.Code.STATE, "Footer was removed") }],
                )
            viewType >= HEADER_BASE ->
                Holder(
                    headers[headerTypes.indexOf(viewType - HEADER_BASE).also { if (it < 0) throw com.morpho.core.error.MorphoException(com.morpho.core.error.MorphoException.Code.STATE, "Header was removed") }],
                )
            else -> Holder(createItemView(parent, viewType))
        }

    override fun onBindViewHolder(
        holder: Holder,
        position: Int,
    ) {
        val index = position - headers.size
        if (index !in items.indices) return
        val item = items[index]
        bindItem(holder.itemView, item, index)
        holder.itemView.setOnClickListener(
            if (onItemClick == null) {
                null
            } else {
                View.OnClickListener { v ->
                    val i = holder.bindingAdapterPosition - headers.size
                    if (i in items.indices) onItemClick?.invoke(items[i], i, v)
                }
            },
        )
        if (loadMoreArmed && index >= items.size - loadMoreThreshold) {
            val cb = onLoadMore
            if (cb != null) {
                loadMoreArmed = false
                holder.itemView.post { cb() }
            }
        }
    }

    private companion object {
        const val HEADER_BASE = 1_000_000
        const val FOOTER_BASE = 2_000_000
    }
}
