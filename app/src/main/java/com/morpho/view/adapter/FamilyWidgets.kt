package com.morpho.view.adapter

import android.content.Context
import android.view.View
import android.widget.CheckedTextView
import android.widget.MultiAutoCompleteTextView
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
import com.google.android.material.bottomsheet.BottomSheetDragHandleView
import com.google.android.material.button.MaterialButtonGroup
import com.google.android.material.button.MaterialButtonToggleGroup
import com.google.android.material.carousel.MaskableFrameLayout
import com.google.android.material.checkbox.MaterialCheckBox
import com.google.android.material.circularreveal.CircularRevealFrameLayout
import com.google.android.material.circularreveal.CircularRevealGridLayout
import com.google.android.material.circularreveal.CircularRevealLinearLayout
import com.google.android.material.circularreveal.CircularRevealRelativeLayout
import com.google.android.material.circularreveal.cardview.CircularRevealCardView
import com.google.android.material.circularreveal.coordinatorlayout.CircularRevealCoordinatorLayout
import com.google.android.material.dockedtoolbar.DockedToolbarLayout
import com.google.android.material.floatingtoolbar.FloatingToolbarLayout
import com.google.android.material.imageview.ShapeableImageView
import com.google.android.material.listitem.ListItemCardView
import com.google.android.material.listitem.ListItemLayout
import com.google.android.material.listitem.ListItemRevealLayout
import com.google.android.material.loadingindicator.LoadingIndicator
import com.google.android.material.overflow.OverflowLinearLayout
import com.google.android.material.radiobutton.MaterialRadioButton
import com.google.android.material.textfield.MaterialAutoCompleteTextView
import com.google.android.material.textview.MaterialTextView
import com.morpho.core.parser.ViewBlueprint
import com.morpho.core.render.Attr
import com.morpho.core.view.ViewFactoryRegistry

/** Same attributes as [TextViewAdapter] plus `checked` for toggles, for the AppCompat and Material text widgets. */
private fun <T : View> sub(create: (Context) -> T, base: ViewAdapter<out View>): ViewAdapter<T> {
    @Suppress("UNCHECKED_CAST")
    return SubclassAdapter(create, base as ViewAdapter<View>) as ViewAdapter<T>
}

/** `MaterialButtonGroup` and `MaterialButtonToggleGroup`: orientation, plus singleSelection and selectionRequired on the toggle group. */
internal class ButtonGroupAdapter<T : MaterialButtonGroup>(private val create: (Context) -> T) : ViewAdapter<T> {
    private val linear = LinearLayoutAdapter()
    override fun createView(context: Context): T = create(context)
    override fun applyAttributes(view: T, blueprint: ViewBlueprint) {
        linear.applyAttributes(view, blueprint)
        if (view is MaterialButtonToggleGroup) {
            blueprint.flag(Attr.SINGLE_SELECTION)?.let { view.isSingleSelection = it }
            blueprint.flag(Attr.SELECTION_REQUIRED)?.let { view.isSelectionRequired = it }
        }
    }
    override fun reset(view: T) {
        if (view is MaterialButtonToggleGroup) { view.isSingleSelection = false; view.isSelectionRequired = false; view.clearChecked() }
    }
}

/** Registers every AppCompat and Material widget that is a plain view or layout. Called from the built-in registry. */
internal fun registerFamilyWidgets() {
    fun reg(name: String, a: ViewAdapter<out View>) = ViewFactoryRegistry.register(name, a)
    val text = TextWidgetAdapter { c: Context -> AppCompatTextView(c) }
    reg("AppCompatTextView", text)
    reg("MaterialTextView", TextWidgetAdapter { c: Context -> MaterialTextView(c) })
    reg("AppCompatCheckBox", TextWidgetAdapter { c: Context -> AppCompatCheckBox(c) })
    reg("MaterialCheckBox", TextWidgetAdapter { c: Context -> MaterialCheckBox(c) })
    reg("AppCompatRadioButton", TextWidgetAdapter { c: Context -> AppCompatRadioButton(c) })
    reg("MaterialRadioButton", TextWidgetAdapter { c: Context -> MaterialRadioButton(c) })
    reg("AppCompatToggleButton", TextWidgetAdapter { c: Context -> AppCompatToggleButton(c) })
    reg("CheckedTextView", TextWidgetAdapter { c: Context -> CheckedTextView(c) })
    reg("AppCompatCheckedTextView", TextWidgetAdapter { c: Context -> AppCompatCheckedTextView(c) })
    reg("AppCompatButton", sub({ c: Context -> AppCompatButton(c) }, ButtonAdapter()))
    reg("AppCompatImageView", sub({ c: Context -> AppCompatImageView(c) }, ImageViewAdapter()))
    reg("AppCompatImageButton", sub({ c: Context -> AppCompatImageButton(c) }, ImageViewAdapter()))
    reg("ShapeableImageView", sub({ c: Context -> ShapeableImageView(c) }, ImageViewAdapter()))
    reg("BottomSheetDragHandleView", sub({ c: Context -> BottomSheetDragHandleView(c) }, ImageViewAdapter()))
    reg("AppCompatSeekBar", sub({ c: Context -> AppCompatSeekBar(c) }, SeekBarAdapter()))
    reg("AppCompatRatingBar", sub({ c: Context -> AppCompatRatingBar(c) }, RatingBarAdapter()))
    reg("AppCompatSpinner", SimpleViewAdapter { c: Context -> AppCompatSpinner(c) })
    reg("AppCompatAutoCompleteTextView", sub({ c: Context -> AppCompatAutoCompleteTextView(c) }, AutoCompleteAdapter()))
    reg("MaterialAutoCompleteTextView", sub({ c: Context -> MaterialAutoCompleteTextView(c) }, AutoCompleteAdapter()))
    reg("MultiAutoCompleteTextView", sub({ c: Context -> MultiAutoCompleteTextView(c) }, AutoCompleteAdapter()))
    reg("AppCompatMultiAutoCompleteTextView", sub({ c: Context -> AppCompatMultiAutoCompleteTextView(c) }, AutoCompleteAdapter()))
    reg("LoadingIndicator", SimpleViewAdapter { c: Context -> LoadingIndicator(c) })
    reg("MaterialButtonGroup", ButtonGroupAdapter { c: Context -> MaterialButtonGroup(c) })
    reg("MaterialSplitButton", ButtonGroupAdapter { c: Context -> com.google.android.material.button.MaterialSplitButton(c) })
    reg("MaterialButtonToggleGroup", ButtonGroupAdapter { c: Context -> MaterialButtonToggleGroup(c) })

    reg("SearchBar", sub({ c: Context -> com.google.android.material.search.SearchBar(c) }, ToolbarAdapter()))
    reg("MaterialSearchView", sub({ c: Context -> com.google.android.material.search.SearchView(c) }, FrameLayoutAdapter()))
    reg("TabItem", SimpleViewAdapter { c: Context -> com.google.android.material.tabs.TabItem(c) })

    val linear = LinearLayoutAdapter()
    reg("ButtonBarLayout", sub({ c: Context -> ButtonBarLayout(c, null) }, linear))
    reg("FitWindowsLinearLayout", sub({ c: Context -> FitWindowsLinearLayout(c) }, linear))
    reg("OverflowLinearLayout", sub({ c: Context -> OverflowLinearLayout(c) }, linear))
    reg("CircularRevealLinearLayout", sub({ c: Context -> CircularRevealLinearLayout(c) }, linear))
    reg("ActionMenuView", SimpleViewAdapter { c: Context -> ActionMenuView(c) })
    val frame = FrameLayoutAdapter()
    reg("ContentFrameLayout", sub({ c: Context -> ContentFrameLayout(c) }, frame))
    reg("FitWindowsFrameLayout", sub({ c: Context -> FitWindowsFrameLayout(c) }, frame))
    reg("MaskableFrameLayout", sub({ c: Context -> MaskableFrameLayout(c) }, frame))
    reg("CircularRevealFrameLayout", sub({ c: Context -> CircularRevealFrameLayout(c) }, frame))
    reg("DockedToolbarLayout", sub({ c: Context -> DockedToolbarLayout(c) }, frame))
    reg("FloatingToolbarLayout", sub({ c: Context -> FloatingToolbarLayout(c) }, frame))
    reg("ListItemLayout", sub({ c: Context -> ListItemLayout(c) }, frame))
    reg("ListItemRevealLayout", SimpleViewAdapter { c: Context -> ListItemRevealLayout(c) })
    reg("CircularRevealGridLayout", sub({ c: Context -> CircularRevealGridLayout(c) }, GridLayoutAdapter()))
    reg("CircularRevealRelativeLayout", SimpleViewAdapter { c: Context -> CircularRevealRelativeLayout(c) })
    reg("CircularRevealCardView", sub({ c: Context -> CircularRevealCardView(c) }, CardViewAdapter()))
    reg("ListItemCardView", sub({ c: Context -> ListItemCardView(c) }, CardViewAdapter()))
    reg("CircularRevealCoordinatorLayout", sub({ c: Context -> CircularRevealCoordinatorLayout(c) }, CoordinatorLayoutAdapter()))
}
