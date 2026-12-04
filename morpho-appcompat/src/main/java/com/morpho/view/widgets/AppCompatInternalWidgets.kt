package com.morpho.view.widgets

import android.content.Context
import android.view.View
import androidx.appcompat.view.menu.ActionMenuItemView
import androidx.appcompat.view.menu.ExpandedMenuView
import androidx.appcompat.view.menu.ListMenuItemView
import androidx.appcompat.widget.ActionBarContainer
import androidx.appcompat.widget.ActionBarContextView
import androidx.appcompat.widget.ActionBarOverlayLayout
import androidx.appcompat.widget.ActivityChooserView
import androidx.appcompat.widget.AlertDialogLayout
import androidx.appcompat.widget.DialogTitle
import androidx.appcompat.widget.ScrollingTabContainerView
import androidx.appcompat.widget.ButtonBarLayout
import androidx.appcompat.widget.ContentFrameLayout
import androidx.appcompat.widget.FitWindowsFrameLayout
import androidx.appcompat.widget.FitWindowsLinearLayout
import com.morpho.core.view.ViewFactoryRegistry
import com.morpho.view.adapter.*
import com.morpho.view.adapter.FrameLayoutAdapter
import com.morpho.view.adapter.LinearLayoutAdapter
import com.morpho.view.adapter.ViewAdapter

/**
 * Views AppCompat marks as library internals. They are normal public classes at runtime, but they live in
 * their own object so a missing or locked class in some AppCompat version skips these types (logged)
 * instead of failing the whole AppCompat set.
 */
@com.morpho.annot.MorphoInternalApi
@android.annotation.SuppressLint("RestrictedApi")
public object AppCompatInternalWidgets {
    public fun register() {
        try {
            registerAll()
        } catch (e: LinkageError) {
            android.util.Log.w("Morpho", "some AppCompat internal views are not usable in this AppCompat version and were skipped", e)
        }
    }

    private fun registerAll() {
        fun reg(name: String, a: () -> ViewAdapter<out View>,
        ) = ViewFactoryRegistry.registerLazy(name, a)
        val linear by lazy { LinearLayoutAdapter() }
        val frame by lazy { FrameLayoutAdapter() }
        reg("ButtonBarLayout") { sub({ c: Context -> ButtonBarLayout(c, null) }, linear) }
        reg("FitWindowsLinearLayout") { sub({ c: Context -> FitWindowsLinearLayout(c) }, linear) }
        reg("ContentFrameLayout") { sub({ c: Context -> ContentFrameLayout(c) }, frame) }
        reg("FitWindowsFrameLayout") { sub({ c: Context -> FitWindowsFrameLayout(c) }, frame) }
        // Internal AppCompat views: they appear in inflated action bars and dialogs, so layouts may name them.
        reg("ActionBarContainer") { sub({ c: Context -> ActionBarContainer(c) }, frame) }
        reg("ActionBarContextView") { SimpleViewAdapter { c: Context -> ActionBarContextView(c) } }
        reg("ActionBarOverlayLayout") { SimpleViewAdapter { c: Context -> ActionBarOverlayLayout(c) } }
        reg("DialogTitle") { TextWidgetAdapter({ c: Context -> DialogTitle(c) }) }
        reg("ListMenuItemView") { sub({ c: Context -> ListMenuItemView(c, null) }, linear) }
        reg("ExpandedMenuView") { sub({ c: Context -> ExpandedMenuView(c, null) }, ListViewAdapter()) }
        reg("ActionMenuItemView") { TextWidgetAdapter({ c: Context -> ActionMenuItemView(c) }) }
        reg("ActivityChooserView") { SimpleViewAdapter { c: Context -> ActivityChooserView(c) } }
        reg("AlertDialogLayout") { sub({ c: Context -> AlertDialogLayout(c) }, LinearLayoutCompatAdapter()) }
        reg("ScrollingTabContainerView") { sub({ c: Context -> ScrollingTabContainerView(c) }, HorizontalScrollViewAdapter()) }
    }
}
