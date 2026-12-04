package com.morpho.view.widgets

import android.content.Context
import android.view.View
import android.widget.CheckedTextView
import android.widget.Chronometer
import android.widget.MultiAutoCompleteTextView
import android.widget.Spinner
import android.widget.Switch
import android.widget.TextClock
import android.widget.ViewFlipper
import com.morpho.adapters.DatePickerAdapter
import com.morpho.adapters.NumberPickerAdapter
import com.morpho.adapters.TimePickerAdapter
import com.morpho.core.view.ViewFactoryRegistry
import com.morpho.view.adapter.*
import com.morpho.view.adapter.ButtonAdapter
import com.morpho.view.adapter.FrameLayoutAdapter
import com.morpho.view.adapter.GridLayoutAdapter
import com.morpho.view.adapter.GridViewAdapter
import com.morpho.view.adapter.HorizontalScrollViewAdapter
import com.morpho.view.adapter.ImageViewAdapter
import com.morpho.view.adapter.LinearLayoutAdapter
import com.morpho.view.adapter.ListViewAdapter
import com.morpho.view.adapter.MorphoOptimizedViewGroupAdapter
import com.morpho.view.adapter.NestedScrollViewAdapter
import com.morpho.view.adapter.ProgressBarAdapter
import com.morpho.view.adapter.RatingBarAdapter
import com.morpho.view.adapter.RecyclerViewAdapter
import com.morpho.view.adapter.ScrollViewAdapter
import com.morpho.view.adapter.TextViewAdapter
import com.morpho.view.adapter.ViewAdapter
import com.morpho.view.adapter.WebViewAdapter

/** Framework views: every type this set adds to the registry. */
@com.morpho.annot.MorphoInternalApi public object CoreWidgets : WidgetSet {
    override fun register() {
        com.morpho.view.adapter.FamilyAttrs
            .registerLazy(com.morpho.view.adapter.CoreAttrRowIds.ids) { com.morpho.view.adapter.CoreAttrRows.rows }

        fun reg(
            name: String,
            a: () -> ViewAdapter<out View>,
        ) = ViewFactoryRegistry.registerLazy(name, a)
        val editText by lazy { editTextAdapter() }
        val linear by lazy { LinearLayoutAdapter() }
        val frame by lazy { FrameLayoutAdapter() }
        reg("TextView") { TextViewAdapter() }
        reg("LinearLayout") { LinearLayoutAdapter() }
        reg("ImageView") { ImageViewAdapter() }
        reg("Button") { ButtonAdapter() }
        reg("ScrollView") { ScrollViewAdapter() }
        reg("RecyclerView") { RecyclerViewAdapter() }
        reg("FrameLayout") { FrameLayoutAdapter() }
        reg("ViewGroup") { FrameLayoutAdapter() }
        reg("GridLayout") { GridLayoutAdapter() }
        reg("HorizontalScrollView") { HorizontalScrollViewAdapter() }
        reg("NestedScrollView") { NestedScrollViewAdapter() }
        reg("ProgressBar") { ProgressBarAdapter() }
        reg("ListView") { ListViewAdapter() }
        reg("GridView") { GridViewAdapter() }
        reg("RatingBar") { RatingBarAdapter() }
        reg("WebView") { WebViewAdapter() }
        reg("MorphoOptimizedViewGroup") { MorphoOptimizedViewGroupAdapter() }
        reg("NumberPicker") { NumberPickerAdapter() }
        reg("TimePicker") { TimePickerAdapter() }
        reg("DatePicker") { DatePickerAdapter() }
        reg("EditText") { editText }
        reg("CheckBox") { checkBoxAdapter() }
        reg("RadioButton") { radioButtonAdapter() }
        reg("RadioGroup") { RadioGroupAdapter() }
        reg("ToggleButton") { toggleButtonAdapter() }
        reg("SeekBar") { SeekBarAdapter() }
        reg("ImageButton") { ImageButtonAdapter() }
        reg("View") { plainViewAdapter() }
        reg("Space") { spaceAdapter() }
        reg("ComposeView") { ComposeViewAdapter() }
        reg("Switch") { TextWidgetAdapter(::Switch) }
        reg("TextClock") { TextWidgetAdapter(::TextClock) }
        reg("Chronometer") { TextWidgetAdapter(::Chronometer) }
        reg("Spinner") { SimpleViewAdapter(::Spinner) }
        reg("ViewFlipper") { SimpleViewAdapter(::ViewFlipper) }
        reg("CalendarView") { CalendarViewAdapter() }
        reg("SearchView") { SearchViewAdapter() }
        reg("AutoCompleteTextView") { AutoCompleteAdapter() }
        reg("VideoView") { VideoViewAdapter() }
        reg("CheckedTextView") { TextWidgetAdapter({ c: Context -> CheckedTextView(c) }) }
        reg("MultiAutoCompleteTextView") { sub({ c: Context -> MultiAutoCompleteTextView(c) }, AutoCompleteAdapter()) }
        reg("RelativeLayout") { RelativeLayoutAdapter() }
        // A layout that names a Fragment gets an empty host; Morpho does not run a FragmentManager, so no fragment is attached.
        reg("FragmentContainerView") { sub({ c: Context -> androidx.fragment.app.FragmentContainerView(c) }, frame) }
        reg("GLSurfaceView") { SimpleViewAdapter { c: Context -> android.opengl.GLSurfaceView(c) } }
        reg("GestureOverlayView") { sub({ c: Context -> android.gesture.GestureOverlayView(c) }, frame) }
        @Suppress("DEPRECATION") // platform widget deprecated in API 17, no replacement; still creatable
        reg("TwoLineListItem") { sub({ c: Context -> android.widget.TwoLineListItem(c) }, RelativeLayoutAdapter()) }
        @Suppress("DEPRECATION") // platform widget deprecated in API 30, no replacement; still creatable
        reg("DialerFilter") { sub({ c: Context -> android.widget.DialerFilter(c) }, RelativeLayoutAdapter()) }
        reg("TableLayout") { sub({ c: Context -> android.widget.TableLayout(c) }, linear) }
        reg("TableRow") { sub({ c: Context -> android.widget.TableRow(c) }, linear) }
        @Suppress("DEPRECATION") // platform widget deprecated in API 30, no replacement; still creatable
        reg("TabWidget") { sub({ c: Context -> android.widget.TabWidget(c) }, linear) }
        @Suppress("DEPRECATION") // platform widget deprecated in API 30, no replacement; still creatable
        reg("ZoomControls") { sub({ c: Context -> android.widget.ZoomControls(c) }, linear) }
        reg("ViewAnimator") { sub({ c: Context -> android.widget.ViewAnimator(c) }, frame) }
        reg("ViewSwitcher") { sub({ c: Context -> android.widget.ViewSwitcher(c) }, frame) }
        reg("TextSwitcher") { sub({ c: Context -> android.widget.TextSwitcher(c) }, frame) }
        reg("ImageSwitcher") { sub({ c: Context -> android.widget.ImageSwitcher(c) }, frame) }
        reg("AdapterViewFlipper") { SimpleViewAdapter { c: Context -> android.widget.AdapterViewFlipper(c) } }
        reg("StackView") { SimpleViewAdapter { c: Context -> android.widget.StackView(c) } }
        @Suppress("DEPRECATION") // platform widget deprecated in API 30, no replacement; still creatable
        reg("ZoomButton") { sub({ c: Context -> android.widget.ZoomButton(c) }, ImageViewAdapter()) }
        reg("ExpandableListView") { sub({ c: Context -> android.widget.ExpandableListView(c) }, ListViewAdapter()) }
        reg("SurfaceView") { SimpleViewAdapter { c: Context -> android.view.SurfaceView(c) } }
        reg("TextureView") { SimpleViewAdapter { c: Context -> android.view.TextureView(c) } }
        reg("ViewStub") { SimpleViewAdapter { c: Context -> android.view.ViewStub(c) } }
        reg("MediaController") { sub({ c: Context -> android.widget.MediaController(c, false) }, frame) }
        @Suppress("DEPRECATION") // platform widget deprecated in API 30, no replacement; still creatable
        reg("TabHost") { sub({ c: Context -> android.widget.TabHost(c) }, frame) }
        @Suppress("DEPRECATION") // platform widget deprecated in API 31, no replacement; still creatable
        reg("AnalogClock") { SimpleViewAdapter { c: Context -> android.widget.AnalogClock(c) } }
    }
}
