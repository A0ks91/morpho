package com.morpho.control

import android.view.View
import android.view.ViewGroup
import android.widget.EditText
import android.widget.TextView
import androidx.core.widget.doAfterTextChanged
import com.morpho.core.inflate.MorphoTags
import com.morpho.core.inflate.ViewInflator
import com.morpho.core.render.Attr
import com.morpho.core.view.ViewFactoryRegistry
import com.morpho.view.adapter.ViewAdapter

/**
 * Developer control over an inflated tree: find views by their layout id, read and set
 * attributes by name with the same handling the inflater uses, and attach listeners.
 */
public object MorphoView {
    internal const val KEY_OVERRIDES = 0x2468ACE1

    /** Finds the view whose layout `id` is [id] under [root] (including [root] itself). */
    @JvmStatic
    public fun find(
        root: View,
        id: String,
    ): View? {
        val want = ViewInflator.stableViewId(id)
        if (root.id == want) return root
        return root.findViewById(want)
    }

    /** Typed lookup. Returns null when the id is missing or the view has another type. */
    public inline fun <reified T : View> findAs(
        root: View,
        id: String,
    ): T? = find(root, id) as? T

    /**
     * Finds the first view under [root] (including [root] itself, depth first) whose layout `tag`
     * attribute equals [tag]. Tags need not be unique, unlike ids.
     */
    @JvmStatic
    public fun findByTag(
        root: View,
        tag: String,
    ): View? = root.findViewWithTag(tag)

    /** Typed tag lookup. Returns null when no view has the tag or it has another type. */
    public inline fun <reified T : View> findAsByTag(
        root: View,
        tag: String,
    ): T? = findByTag(root, tag) as? T

    /** Every view under [root] (inclusive) whose layout `tag` equals [tag], in tree order. */
    @JvmStatic
    public fun findAllByTag(
        root: View,
        tag: String,
    ): List<View> {
        val out = ArrayList<View>()
        walk(root) { if (tag == it.tag) out.add(it) }
        return out
    }

    /** All views under [root] (inclusive) whose layout type is [type], in tree order. */
    @JvmStatic
    public fun findAllOfType(
        root: View,
        type: String,
    ): List<View> {
        val out = ArrayList<View>()
        walk(root) { if (MorphoTags.getAppliedBlueprint(it)?.type == type) out.add(it) }
        return out
    }

    /**
     * Sets attribute [name] to [value] through the view's adapter, so typed values, colors,
     * dimensions and per-type handling behave exactly as in a layout. Returns false when the view
     * was not inflated by Morpho or the attribute name is unknown.
     */
    @JvmStatic
    public fun set(
        view: View,
        name: String,
        value: Any,
    ): Boolean {
        val bp = MorphoTags.getAppliedBlueprint(view) ?: return false
        val id = Attr.fromString(name)
        if (id == 0) return false
        @Suppress("UNCHECKED_CAST")
        val adapter = ViewFactoryRegistry.getAdapter(bp.type) as? ViewAdapter<View> ?: return false
        val only =
            com.morpho.core.parser
                .ViewBlueprint(bp.type, bp.id)
        only.setAttr(id, value)
        adapter.applyAttributes(view, only)
        @Suppress("UNCHECKED_CAST")
        val overrides =
            (view.getTag(KEY_OVERRIDES) as? MutableMap<Int, Any>)
                ?: HashMap<Int, Any>().also { view.setTag(KEY_OVERRIDES, it) }
        overrides[id] = value
        return true
    }

    /** Reads the current value of [name]: the last [set] value, else the layout's. Null when absent. */
    @JvmStatic
    public fun get(
        view: View,
        name: String,
    ): Any? {
        val bp = MorphoTags.getAppliedBlueprint(view) ?: return null
        val id = Attr.fromString(name)
        if (id == 0) return null
        (view.getTag(KEY_OVERRIDES) as? Map<*, *>)?.get(id)?.let { return it }
        return if (bp.hasAttr(id)) bp.getAttr(id) ?: bp.getStringAttr(id) else null
    }

    /** Runs [action] when the view with layout id [id] is clicked. */
    @JvmStatic
    public fun onClick(
        root: View,
        id: String,
        action: (View) -> Unit,
    ): Boolean {
        val v = find(root, id) ?: return false
        v.setOnClickListener(action)
        return true
    }

    /** Observes text edits of the [TextView] with layout id [id]. */
    @JvmStatic
    public fun onTextChanged(
        root: View,
        id: String,
        action: (CharSequence) -> Unit,
    ): Boolean {
        val v = find(root, id) as? TextView ?: return false
        if (v is EditText) {
            v.doAfterTextChanged { action(it ?: "") }
        } else {
            v.addTextChangedListener(
                object : android.text.TextWatcher {
                    override fun beforeTextChanged(
                        s: CharSequence?,
                        st: Int,
                        c: Int,
                        a: Int,
                    ) = Unit

                    override fun onTextChanged(
                        s: CharSequence?,
                        st: Int,
                        b: Int,
                        c: Int,
                    ) = action(s ?: "")

                    override fun afterTextChanged(s: android.text.Editable?) = Unit
                },
            )
        }
        return true
    }

    /** Runs [action] on pull-to-refresh of the SwipeRefreshLayout with layout id [id]. */
    @JvmStatic
    public fun onRefresh(
        root: View,
        id: String,
        action: () -> Unit,
    ): Boolean {
        val hook = com.morpho.core.view.ViewHooks.refresh ?: return false
        val v = find(root, id)?.takeIf { hook.isRefreshLayout(it) } ?: return false
        hook.setListener(v) { action() }
        return true
    }

    /** Shows or hides the refresh indicator of the SwipeRefreshLayout with layout id [id]. */
    @JvmStatic
    public fun setRefreshing(
        root: View,
        id: String,
        refreshing: Boolean,
    ): Boolean {
        val hook = com.morpho.core.view.ViewHooks.refresh ?: return false
        val v = find(root, id)?.takeIf { hook.isRefreshLayout(it) } ?: return false
        hook.setRefreshing(v, refreshing)
        return true
    }

    private fun walk(
        v: View,
        visit: (View) -> Unit,
    ) {
        visit(v)
        if (v is ViewGroup) for (i in 0 until v.childCount) walk(v.getChildAt(i), visit)
    }
}
