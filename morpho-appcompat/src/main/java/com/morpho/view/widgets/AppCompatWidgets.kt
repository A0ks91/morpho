package com.morpho.view.widgets

import android.content.Context
import android.view.View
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
            .registerLazy(com.morpho.view.adapter.AppCompatAttrRowIds.ids) { com.morpho.view.adapter.AppCompatAttrRows.rows }
        com.morpho.view.adapter.PostChildrenAttrs.registerBaselineIndex(androidx.appcompat.widget.LinearLayoutCompat::class.java) { v, i ->
            (v as androidx.appcompat.widget.LinearLayoutCompat).baselineAlignedChildIndex = i
        }

        fun reg(
            name: String,
            a: () -> ViewAdapter<out View>,
        ) = ViewFactoryRegistry.registerLazy(name, a)
        AppCompatInternalWidgets.register()
        val editText by lazy { editTextAdapter() }
        val familyText by lazy { TextWidgetAdapter({ c: Context -> AppCompatTextView(c) }) }
        val linear by lazy { LinearLayoutAdapter() }
        val frame by lazy { FrameLayoutAdapter() }
        reg("Toolbar") { ToolbarAdapter() }
        reg("AppCompatToolbar") { ToolbarAdapter() }
        reg("SwitchCompat") { SwitchCompatAdapter() }
        reg("AppCompatEditText") { SubclassAdapter({ c: Context -> androidx.appcompat.widget.AppCompatEditText(c) }, editText) }
        reg("AppCompatTextView") { familyText }
        reg("AppCompatCheckBox") { TextWidgetAdapter({ c: Context -> AppCompatCheckBox(c) }) }
        reg("AppCompatRadioButton") { TextWidgetAdapter({ c: Context -> AppCompatRadioButton(c) }) }
        reg("AppCompatToggleButton") { TextWidgetAdapter({ c: Context -> AppCompatToggleButton(c) }) }
        reg("AppCompatCheckedTextView") { TextWidgetAdapter({ c: Context -> AppCompatCheckedTextView(c) }) }
        reg("AppCompatButton") { sub({ c: Context -> AppCompatButton(c) }, ButtonAdapter()) }
        reg("AppCompatImageView") { sub({ c: Context -> AppCompatImageView(c) }, ImageViewAdapter()) }
        reg("AppCompatImageButton") { sub({ c: Context -> AppCompatImageButton(c) }, ImageViewAdapter()) }
        reg("AppCompatSeekBar") { sub({ c: Context -> AppCompatSeekBar(c) }, SeekBarAdapter()) }
        reg("AppCompatRatingBar") { sub({ c: Context -> AppCompatRatingBar(c) }, RatingBarAdapter()) }
        reg("AppCompatSpinner") { SimpleViewAdapter { c: Context -> AppCompatSpinner(c) } }
        reg("AppCompatAutoCompleteTextView") { sub({ c: Context -> AppCompatAutoCompleteTextView(c) }, AutoCompleteAdapter()) }
        reg("AppCompatMultiAutoCompleteTextView") { sub({ c: Context -> AppCompatMultiAutoCompleteTextView(c) }, AutoCompleteAdapter()) }
        reg("ActionMenuView") { SimpleViewAdapter { c: Context -> ActionMenuView(c) } }
        reg("LinearLayoutCompat") { LinearLayoutCompatAdapter() }
    }
}
