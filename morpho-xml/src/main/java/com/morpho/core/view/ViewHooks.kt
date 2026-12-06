package com.morpho.core.view

import android.view.View
import android.view.ViewGroup
import com.morpho.core.parser.LayoutParamsBlueprint
import com.morpho.core.parser.ViewBlueprint
import com.morpho.core.parser.ViewFrame
import java.util.concurrent.CopyOnWriteArrayList

/**
 * Extension points that let a view set (AppCompat, Material, extras) plug behavior into the core engine without the
 * core knowing those libraries. A set registers its hooks from its [com.morpho.view.widgets.WidgetSet].
 */
public object ViewHooks {
    public fun interface LayoutParamsHook {
        /** Returns LayoutParams for [parent], or null when this hook does not handle that parent. */
        public fun create(
            parent: ViewGroup,
            bp: LayoutParamsBlueprint,
            extras: Map<String, Any>,
            idOf: (String) -> Int,
        ): ViewGroup.LayoutParams?
    }

    public fun interface ChildrenHook {
        /** Builds the children of [view] itself and returns true, or returns false to let the core inflate them. */
        public fun build(
            view: ViewGroup,
            frame: ViewFrame,
        ): Boolean
    }

    public interface RefreshHook {
        public fun isRefreshLayout(view: View): Boolean

        public fun setListener(
            view: View,
            listener: (() -> Unit)?,
        )

        public fun setRefreshing(
            view: View,
            refreshing: Boolean,
        )
    }

    private val afterInflateHooks = CopyOnWriteArrayList<(View) -> Unit>()
    private val layoutParamHooks = CopyOnWriteArrayList<LayoutParamsHook>()
    private val childrenHooks = CopyOnWriteArrayList<ChildrenHook>()

    /** A view with a close icon (a Material Chip) whose tap is the `onCloseIconClick` event. */
    public interface CloseIconHook {
        public fun isCloseable(view: View): Boolean

        public fun setListener(
            view: View,
            listener: (() -> Unit)?,
        )
    }

    @Volatile
    public var refresh: RefreshHook? = null

    @Volatile
    public var closeIcon: CloseIconHook? = null

    public fun addLayoutParams(h: LayoutParamsHook) {
        layoutParamHooks.addIfAbsent(h)
    }

    public fun addAfterInflate(h: (View) -> Unit) {
        if (h !in afterInflateHooks) afterInflateHooks.add(h)
    }

    public fun afterInflate(view: View) {
        for (h in afterInflateHooks) h(view)
    }

    public fun addChildren(h: ChildrenHook) {
        childrenHooks.addIfAbsent(h)
    }

    public fun layoutParams(
        parent: ViewGroup,
        bp: LayoutParamsBlueprint,
        extras: Map<String, Any>,
        idOf: (String) -> Int,
    ): ViewGroup.LayoutParams? {
        for (h in layoutParamHooks) h.create(parent, bp, extras, idOf)?.let { return it }
        return null
    }

    public fun buildChildren(
        view: ViewGroup,
        frame: ViewFrame,
    ): Boolean {
        for (h in childrenHooks) if (h.build(view, frame)) return true
        return false
    }
}
