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

        for (i in NAMES.indices) {
            val name = NAMES[i]
            ViewFactoryRegistry.registerLazy(name) { create(i) }
        }
    }

    // The one adapter instance a couple of types share; built on first use like the rest.
    private val editText: ViewAdapter<out View> by lazy { editTextAdapter() }
    private val frame: ViewAdapter<out View> by lazy { FrameLayoutAdapter() }
    private val linear: ViewAdapter<out View> by lazy { LinearLayoutAdapter() }

    /** The type names this set registers, in the same order as [create]. */
    private val NAMES: Array<String> =
        arrayOf(
            "TextView",
            "LinearLayout",
            "ImageView",
            "Button",
            "ScrollView",
            "RecyclerView",
            "FrameLayout",
            "ViewGroup",
            "GridLayout",
            "HorizontalScrollView",
            "NestedScrollView",
            "ProgressBar",
            "ListView",
            "GridView",
            "RatingBar",
            "WebView",
            "MorphoOptimizedViewGroup",
            "NumberPicker",
            "TimePicker",
            "DatePicker",
            "EditText",
            "CheckBox",
            "RadioButton",
            "RadioGroup",
            "ToggleButton",
            "SeekBar",
            "ImageButton",
            "View",
            "Space",
            "ComposeView",
            "Switch",
            "TextClock",
            "Chronometer",
            "Spinner",
            "ViewFlipper",
            "CalendarView",
            "SearchView",
            "AutoCompleteTextView",
            "VideoView",
            "CheckedTextView",
            "MultiAutoCompleteTextView",
            "RelativeLayout",
            "FragmentContainerView",
            "GLSurfaceView",
            "GestureOverlayView",
            "TwoLineListItem",
            "DialerFilter",
            "TableLayout",
            "TableRow",
            "TabWidget",
            "ZoomControls",
            "ViewAnimator",
            "ViewSwitcher",
            "TextSwitcher",
            "ImageSwitcher",
            "AdapterViewFlipper",
            "StackView",
            "ZoomButton",
            "ExpandableListView",
            "SurfaceView",
            "TextureView",
            "ViewStub",
            "MediaController",
            "TabHost",
            "AnalogClock",
        )

    /**
     * One switch instead of one supplier lambda per type: a lambda per registration is a synthetic class the JVM
     * loads during init, and there were 46 of them here alone. The adapters themselves still load on first use.
     */
    @Suppress("DEPRECATION") // platform widgets deprecated long ago with no replacement, still creatable
    private fun create(i: Int): ViewAdapter<out View> =
        when (i) {
        0 -> TextViewAdapter()
        1 -> LinearLayoutAdapter()
        2 -> ImageViewAdapter()
        3 -> ButtonAdapter()
        4 -> ScrollViewAdapter()
        5 -> RecyclerViewAdapter()
        6 -> FrameLayoutAdapter()
        7 -> FrameLayoutAdapter()
        8 -> GridLayoutAdapter()
        9 -> HorizontalScrollViewAdapter()
        10 -> NestedScrollViewAdapter()
        11 -> ProgressBarAdapter()
        12 -> ListViewAdapter()
        13 -> GridViewAdapter()
        14 -> RatingBarAdapter()
        15 -> WebViewAdapter()
        16 -> MorphoOptimizedViewGroupAdapter()
        17 -> NumberPickerAdapter()
        18 -> TimePickerAdapter()
        19 -> DatePickerAdapter()
        20 -> editText
        21 -> checkBoxAdapter()
        22 -> radioButtonAdapter()
        23 -> RadioGroupAdapter()
        24 -> toggleButtonAdapter()
        25 -> SeekBarAdapter()
        26 -> ImageButtonAdapter()
        27 -> plainViewAdapter()
        28 -> spaceAdapter()
        29 -> ComposeViewAdapter()
        30 -> TextWidgetAdapter(::Switch)
        31 -> TextWidgetAdapter(::TextClock)
        32 -> TextWidgetAdapter(::Chronometer)
        33 -> SimpleViewAdapter(::Spinner)
        34 -> SimpleViewAdapter(::ViewFlipper)
        35 -> CalendarViewAdapter()
        36 -> SearchViewAdapter()
        37 -> AutoCompleteAdapter()
        38 -> VideoViewAdapter()
        39 -> TextWidgetAdapter({ c: Context -> CheckedTextView(c) })
        40 -> sub({ c: Context -> MultiAutoCompleteTextView(c) }, AutoCompleteAdapter())
        41 -> RelativeLayoutAdapter()
        42 -> sub({ c: Context -> androidx.fragment.app.FragmentContainerView(c) }, frame)
        43 -> SimpleViewAdapter { c: Context -> android.opengl.GLSurfaceView(c) }
        44 -> sub({ c: Context -> android.gesture.GestureOverlayView(c) }, frame)
        45 -> sub({ c: Context -> android.widget.TwoLineListItem(c) }, RelativeLayoutAdapter())
        46 -> sub({ c: Context -> android.widget.DialerFilter(c) }, RelativeLayoutAdapter())
        47 -> sub({ c: Context -> android.widget.TableLayout(c) }, linear)
        48 -> sub({ c: Context -> android.widget.TableRow(c) }, linear)
        49 -> sub({ c: Context -> android.widget.TabWidget(c) }, linear)
        50 -> sub({ c: Context -> android.widget.ZoomControls(c) }, linear)
        51 -> sub({ c: Context -> android.widget.ViewAnimator(c) }, frame)
        52 -> sub({ c: Context -> android.widget.ViewSwitcher(c) }, frame)
        53 -> sub({ c: Context -> android.widget.TextSwitcher(c) }, frame)
        54 -> sub({ c: Context -> android.widget.ImageSwitcher(c) }, frame)
        55 -> SimpleViewAdapter { c: Context -> android.widget.AdapterViewFlipper(c) }
        56 -> SimpleViewAdapter { c: Context -> android.widget.StackView(c) }
        57 -> sub({ c: Context -> android.widget.ZoomButton(c) }, ImageViewAdapter())
        58 -> sub({ c: Context -> android.widget.ExpandableListView(c) }, ListViewAdapter())
        59 -> SimpleViewAdapter { c: Context -> android.view.SurfaceView(c) }
        60 -> SimpleViewAdapter { c: Context -> android.view.TextureView(c) }
        61 -> SimpleViewAdapter { c: Context -> android.view.ViewStub(c) }
        62 -> sub({ c: Context -> android.widget.MediaController(c, false) }, frame)
        63 -> sub({ c: Context -> android.widget.TabHost(c) }, frame)
        64 -> SimpleViewAdapter { c: Context -> android.widget.AnalogClock(c) }
            else -> throw IllegalArgumentException("no core adapter at index $i")
        }
}
