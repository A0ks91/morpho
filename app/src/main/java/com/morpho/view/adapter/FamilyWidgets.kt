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
    registerFrameworkContainers(::reg, linear, frame)
}

/** Framework and AppCompat containers and simple widgets that were missing from the registry. */
private fun registerFrameworkContainers(reg: (String, ViewAdapter<out View>) -> Unit, linear: LinearLayoutAdapter, frame: FrameLayoutAdapter) {
    reg("RelativeLayout", RelativeLayoutAdapter())
    reg("TableLayout", sub({ c: Context -> android.widget.TableLayout(c) }, linear))
    reg("TableRow", sub({ c: Context -> android.widget.TableRow(c) }, linear))
    reg("TabWidget", sub({ c: Context -> android.widget.TabWidget(c) }, linear))
    reg("ZoomControls", sub({ c: Context -> android.widget.ZoomControls(c) }, linear))
    reg("LinearLayoutCompat", LinearLayoutCompatAdapter())
    reg("ViewAnimator", sub({ c: Context -> android.widget.ViewAnimator(c) }, frame))
    reg("ViewSwitcher", sub({ c: Context -> android.widget.ViewSwitcher(c) }, frame))
    reg("TextSwitcher", sub({ c: Context -> android.widget.TextSwitcher(c) }, frame))
    reg("ImageSwitcher", sub({ c: Context -> android.widget.ImageSwitcher(c) }, frame))
    reg("AdapterViewFlipper", SimpleViewAdapter { c: Context -> android.widget.AdapterViewFlipper(c) })
    reg("StackView", SimpleViewAdapter { c: Context -> android.widget.StackView(c) })
    reg("ZoomButton", sub({ c: Context -> android.widget.ZoomButton(c) }, ImageViewAdapter()))
    reg("QuickContactBadge", sub({ c: Context -> android.widget.QuickContactBadge(c) }, ImageViewAdapter()))
    reg("CheckableImageButton", sub({ c: Context -> com.google.android.material.internal.CheckableImageButton(c) }, ImageViewAdapter()))
    reg("ExpandableListView", sub({ c: Context -> android.widget.ExpandableListView(c) }, ListViewAdapter()))
    reg("SurfaceView", SimpleViewAdapter { c: Context -> android.view.SurfaceView(c) })
    reg("TextureView", SimpleViewAdapter { c: Context -> android.view.TextureView(c) })
    reg("Group", SimpleViewAdapter { c: Context -> androidx.constraintlayout.widget.Group(c) })
    reg("Flow", SimpleViewAdapter { c: Context -> androidx.constraintlayout.helper.widget.Flow(c) })
    reg("Layer", SimpleViewAdapter { c: Context -> androidx.constraintlayout.helper.widget.Layer(c) })
    reg("Placeholder", SimpleViewAdapter { c: Context -> androidx.constraintlayout.widget.Placeholder(c) })
    reg("ViewStub", SimpleViewAdapter { c: Context -> android.view.ViewStub(c) })
    reg("MediaController", sub({ c: Context -> android.widget.MediaController(c, false) }, frame))
    reg("TabHost", sub({ c: Context -> android.widget.TabHost(c) }, frame))
    @Suppress("DEPRECATION")
    reg("AnalogClock", SimpleViewAdapter { c: Context -> android.widget.AnalogClock(c) })
    reg("MotionLayout", sub({ c: Context -> androidx.constraintlayout.motion.widget.MotionLayout(c) }, ConstraintLayoutAdapter()))
    registerOptionalViews(reg)
}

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

private fun registerOptionalViews(reg: (String, ViewAdapter<out View>) -> Unit) {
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
