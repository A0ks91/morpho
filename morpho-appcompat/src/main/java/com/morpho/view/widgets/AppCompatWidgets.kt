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

        AppCompatInternalWidgets.register()
        for (i in NAMES.indices) {
            val name = NAMES[i]
            ViewFactoryRegistry.registerLazy(name) { create(i) }
        }
    }

    private val editText by lazy { editTextAdapter() }
    private val familyText by lazy { TextWidgetAdapter({ c: Context -> AppCompatTextView(c) }) }
    private val linear by lazy { LinearLayoutAdapter() }
    private val frame by lazy { FrameLayoutAdapter() }

    /** The type names this set registers, in the same order as [create]. */
    private val NAMES: Array<String> =
        arrayOf(
            "Toolbar",
            "AppCompatToolbar",
            "SwitchCompat",
            "AppCompatEditText",
            "AppCompatTextView",
            "AppCompatCheckBox",
            "AppCompatRadioButton",
            "AppCompatToggleButton",
            "AppCompatCheckedTextView",
            "AppCompatButton",
            "AppCompatImageView",
            "AppCompatImageButton",
            "AppCompatSeekBar",
            "AppCompatRatingBar",
            "AppCompatSpinner",
            "AppCompatAutoCompleteTextView",
            "AppCompatMultiAutoCompleteTextView",
            "ActionMenuView",
            "LinearLayoutCompat",
        )

    /** One switch instead of one supplier lambda per type: each lambda is a class the JVM loads during init. */
    private fun create(i: Int): ViewAdapter<out View> =
        when (i) {
        0 -> ToolbarAdapter()
        1 -> ToolbarAdapter()
        2 -> SwitchCompatAdapter()
        3 -> SubclassAdapter({ c: Context -> androidx.appcompat.widget.AppCompatEditText(c) }, editText)
        4 -> familyText
        5 -> TextWidgetAdapter({ c: Context -> AppCompatCheckBox(c) })
        6 -> TextWidgetAdapter({ c: Context -> AppCompatRadioButton(c) })
        7 -> TextWidgetAdapter({ c: Context -> AppCompatToggleButton(c) })
        8 -> TextWidgetAdapter({ c: Context -> AppCompatCheckedTextView(c) })
        9 -> sub({ c: Context -> AppCompatButton(c) }, ButtonAdapter())
        10 -> sub({ c: Context -> AppCompatImageView(c) }, ImageViewAdapter())
        11 -> sub({ c: Context -> AppCompatImageButton(c) }, ImageViewAdapter())
        12 -> sub({ c: Context -> AppCompatSeekBar(c) }, SeekBarAdapter())
        13 -> sub({ c: Context -> AppCompatRatingBar(c) }, RatingBarAdapter())
        14 -> SimpleViewAdapter { c: Context -> AppCompatSpinner(c) }
        15 -> sub({ c: Context -> AppCompatAutoCompleteTextView(c) }, AutoCompleteAdapter())
        16 -> sub({ c: Context -> AppCompatMultiAutoCompleteTextView(c) }, AutoCompleteAdapter())
        17 -> SimpleViewAdapter { c: Context -> ActionMenuView(c) }
        18 -> LinearLayoutCompatAdapter()
            else -> throw IllegalArgumentException("no appcompat adapter at index $i")
        }
}
