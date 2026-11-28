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
import androidx.appcompat.widget.ActionMenuView
import androidx.appcompat.widget.AppCompatAutoCompleteTextView
import androidx.appcompat.widget.AppCompatButton
import androidx.appcompat.widget.AppCompatCheckBox
import androidx.appcompat.widget.AppCompatCheckedTextView
import androidx.appcompat.widget.AppCompatImageButton
import androidx.appcompat.widget.AppCompatImageView
import androidx.appcompat.widget.AppCompatMultiAutoCompleteTextView
import androidx.appcompat.widget.AppCompatRadioButton
import androidx.appcompat.widget.AppCompatRatingBar
import androidx.appcompat.widget.AppCompatSeekBar
import androidx.appcompat.widget.AppCompatSpinner
import androidx.appcompat.widget.AppCompatTextView
import androidx.appcompat.widget.AppCompatToggleButton
import androidx.appcompat.widget.ButtonBarLayout
import androidx.appcompat.widget.ContentFrameLayout
import androidx.appcompat.widget.FitWindowsFrameLayout
import androidx.appcompat.widget.FitWindowsLinearLayout
import com.morpho.core.view.ViewFactoryRegistry
import com.morpho.view.adapter.*
import com.morpho.view.adapter.ButtonAdapter
import com.morpho.view.adapter.FrameLayoutAdapter
import com.morpho.view.adapter.ImageViewAdapter
import com.morpho.view.adapter.LinearLayoutAdapter
import com.morpho.view.adapter.RatingBarAdapter
import com.morpho.view.adapter.SwitchCompatAdapter
import com.morpho.view.adapter.ToolbarAdapter
import com.morpho.view.adapter.ViewAdapter

/** AppCompat views: every type this set adds to the registry. */
@com.morpho.annot.MorphoInternalApi public object AppCompatWidgets : WidgetSet {
    override fun register() {
        com.morpho.view.adapter.FamilyAttrs
            .register(com.morpho.view.adapter.AppCompatAttrRows.rows)
        com.morpho.view.adapter.PostChildrenAttrs.registerBaselineIndex(androidx.appcompat.widget.LinearLayoutCompat::class.java) { v, i ->
            (v as androidx.appcompat.widget.LinearLayoutCompat).baselineAlignedChildIndex = i
        }

        fun reg(
            name: String,
            a: ViewAdapter<out View>,
        ) = ViewFactoryRegistry.register(name, a)
        val editText = editTextAdapter()
        val familyText = TextWidgetAdapter { c: Context -> AppCompatTextView(c) }
        val linear = LinearLayoutAdapter()
        val frame = FrameLayoutAdapter()
        reg("Toolbar", ToolbarAdapter())
        reg("SwitchCompat", SwitchCompatAdapter())
        reg("AppCompatEditText", editText)
        reg("AppCompatTextView", familyText)
        reg("AppCompatCheckBox", TextWidgetAdapter { c: Context -> AppCompatCheckBox(c) })
        reg("AppCompatRadioButton", TextWidgetAdapter { c: Context -> AppCompatRadioButton(c) })
        reg("AppCompatToggleButton", TextWidgetAdapter { c: Context -> AppCompatToggleButton(c) })
        reg("AppCompatCheckedTextView", TextWidgetAdapter { c: Context -> AppCompatCheckedTextView(c) })
        reg("AppCompatButton", sub({ c: Context -> AppCompatButton(c) }, ButtonAdapter()))
        reg("AppCompatImageView", sub({ c: Context -> AppCompatImageView(c) }, ImageViewAdapter()))
        reg("AppCompatImageButton", sub({ c: Context -> AppCompatImageButton(c) }, ImageViewAdapter()))
        reg("AppCompatSeekBar", sub({ c: Context -> AppCompatSeekBar(c) }, SeekBarAdapter()))
        reg("AppCompatRatingBar", sub({ c: Context -> AppCompatRatingBar(c) }, RatingBarAdapter()))
        reg("AppCompatSpinner", SimpleViewAdapter { c: Context -> AppCompatSpinner(c) })
        reg("AppCompatAutoCompleteTextView", sub({ c: Context -> AppCompatAutoCompleteTextView(c) }, AutoCompleteAdapter()))
        reg("AppCompatMultiAutoCompleteTextView", sub({ c: Context -> AppCompatMultiAutoCompleteTextView(c) }, AutoCompleteAdapter()))
        reg("ButtonBarLayout", sub({ c: Context -> ButtonBarLayout(c, null) }, linear))
        reg("FitWindowsLinearLayout", sub({ c: Context -> FitWindowsLinearLayout(c) }, linear))
        reg("ActionMenuView", SimpleViewAdapter { c: Context -> ActionMenuView(c) })
        reg("ContentFrameLayout", sub({ c: Context -> ContentFrameLayout(c) }, frame))
        reg("FitWindowsFrameLayout", sub({ c: Context -> FitWindowsFrameLayout(c) }, frame))
        // Internal AppCompat views: they appear in inflated action bars and dialogs, so layouts may name them.
        reg("ActionBarContainer", sub({ c: Context -> ActionBarContainer(c) }, frame))
        reg("ActionBarContextView", SimpleViewAdapter { c: Context -> ActionBarContextView(c) })
        reg("ActionBarOverlayLayout", SimpleViewAdapter { c: Context -> ActionBarOverlayLayout(c) })
        reg("DialogTitle", TextWidgetAdapter { c: Context -> DialogTitle(c) })
        reg("ListMenuItemView", sub({ c: Context -> ListMenuItemView(c, null) }, linear))
        reg("ExpandedMenuView", sub({ c: Context -> ExpandedMenuView(c, null) }, ListViewAdapter()))
        reg("ActionMenuItemView", TextWidgetAdapter { c: Context -> ActionMenuItemView(c) })
        reg("ActivityChooserView", SimpleViewAdapter { c: Context -> ActivityChooserView(c) })
        reg("AlertDialogLayout", sub({ c: Context -> AlertDialogLayout(c) }, LinearLayoutCompatAdapter()))
        reg("ScrollingTabContainerView", sub({ c: Context -> ScrollingTabContainerView(c) }, HorizontalScrollViewAdapter()))
        reg("LinearLayoutCompat", LinearLayoutCompatAdapter())
    }
}
