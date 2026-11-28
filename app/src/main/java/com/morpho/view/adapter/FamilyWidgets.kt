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
internal fun <T : View> sub(create: (Context) -> T, base: ViewAdapter<out View>): ViewAdapter<T> {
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




/**
 * Views from androidx libraries the host app may or may not ship. Morpho adds no dependency: when the class is on the
 * classpath (host app uses it) the type is registered, otherwise it is simply absent. Looked up once, by name.
 */
private val OPTIONAL_VIEWS = listOf(
    "SlidingPaneLayout" to "androidx.slidingpanelayout.widget.SlidingPaneLayout",
    "ViewPager" to "androidx.viewpager.widget.ViewPager",
    "PagerTabStrip" to "androidx.viewpager.widget.PagerTabStrip",
    "PagerTitleStrip" to "androidx.viewpager.widget.PagerTitleStrip",
    "CircularProgressDrawableView" to "androidx.swiperefreshlayout.widget.CircularProgressDrawable"
)

internal fun registerOptionalViews(reg: (String, ViewAdapter<out View>) -> Unit) {
    for ((name, cls) in OPTIONAL_VIEWS) {
        val ctor = try {
            Class.forName(cls).takeIf { View::class.java.isAssignableFrom(it) }?.getConstructor(Context::class.java)
        } catch (e: ReflectiveOperationException) { null } catch (e: LinkageError) { null } ?: continue
        reg(name, SimpleViewAdapter { c: Context -> ctor.newInstance(c) as View })
    }
}

/** RelativeLayout: common attrs plus `gravity`. Child rules (alignParent*, toLeftOf...) live in the layout-params factory. */
internal class RelativeLayoutAdapter : ViewAdapter<android.widget.RelativeLayout> {
    override fun createView(context: Context) = android.widget.RelativeLayout(context)
    override fun applyAttributes(view: android.widget.RelativeLayout, blueprint: com.morpho.core.parser.ViewBlueprint) {
        ViewPropertyApplier.applyCommonAttributes(view, blueprint)
        blueprint.string(com.morpho.core.render.Attr.GRAVITY)?.let { view.gravity = com.morpho.core.render.GravityParser.parse(it) }
    }
}

/** LinearLayoutCompat is not a LinearLayout subclass, so it gets its own orientation and gravity handling. */
internal class LinearLayoutCompatAdapter : ViewAdapter<androidx.appcompat.widget.LinearLayoutCompat> {
    override fun createView(context: Context) = androidx.appcompat.widget.LinearLayoutCompat(context)
    override fun applyAttributes(view: androidx.appcompat.widget.LinearLayoutCompat, blueprint: com.morpho.core.parser.ViewBlueprint) {
        ViewPropertyApplier.applyCommonAttributes(view, blueprint)
        blueprint.string(com.morpho.core.render.Attr.ORIENTATION)?.let { view.orientation = if (it.trim().equals("vertical", true) || it.trim() == "1") 1 else 0 }
        blueprint.string(com.morpho.core.render.Attr.GRAVITY)?.let { view.gravity = com.morpho.core.render.GravityParser.parse(it) }
    }
}
