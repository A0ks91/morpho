package com.morpho.core.view

import android.content.Context
import android.widget.Chronometer
import android.widget.Spinner
import android.widget.Switch
import android.widget.TextClock
import android.widget.ViewFlipper
import com.google.android.material.appbar.AppBarLayout
import com.google.android.material.appbar.MaterialToolbar
import com.google.android.flexbox.FlexboxLayout
import com.google.android.material.card.MaterialCardView
import androidx.drawerlayout.widget.DrawerLayout
import com.google.android.material.appbar.CollapsingToolbarLayout
import com.google.android.material.bottomappbar.BottomAppBar
import com.google.android.material.materialswitch.MaterialSwitch
import com.google.android.material.navigation.NavigationView
import com.google.android.material.progressindicator.CircularProgressIndicator
import com.google.android.material.progressindicator.LinearProgressIndicator
import com.google.android.material.slider.RangeSlider
import com.google.android.material.slider.Slider
import com.google.android.material.divider.MaterialDivider
import com.google.android.material.floatingactionbutton.FloatingActionButton
import com.morpho.adapters.DatePickerAdapter
import com.morpho.adapters.NumberPickerAdapter
import com.morpho.adapters.TimePickerAdapter
import com.morpho.view.adapter.*
import com.morpho.view.adapter.BottomNavigationViewAdapter
import com.morpho.view.adapter.ButtonAdapter
import com.morpho.view.adapter.CardViewAdapter
import com.morpho.view.adapter.ChipAdapter
import com.morpho.view.adapter.ChipGroupAdapter
import com.morpho.view.adapter.ComposeViewAdapter
import com.morpho.view.adapter.ConstraintLayoutAdapter
import com.morpho.view.adapter.CoordinatorLayoutAdapter
import com.morpho.view.adapter.ExtendedFloatingActionButtonAdapter
import com.morpho.view.adapter.FrameLayoutAdapter
import com.morpho.view.adapter.GridLayoutAdapter
import com.morpho.view.adapter.GridViewAdapter
import com.morpho.view.adapter.HorizontalScrollViewAdapter
import com.morpho.view.adapter.ImageViewAdapter
import com.morpho.view.adapter.LinearLayoutAdapter
import com.morpho.view.adapter.ListViewAdapter
import com.morpho.view.adapter.MaterialButtonAdapter
import com.morpho.view.adapter.DelayedCircularProgress
import com.morpho.view.adapter.DelayedLinearProgress
import com.morpho.view.adapter.MorphoOptimizedViewGroupAdapter
import com.morpho.view.adapter.NestedScrollViewAdapter
import com.morpho.view.adapter.ProgressBarAdapter
import com.morpho.view.adapter.RatingBarAdapter
import com.morpho.view.adapter.RecyclerViewAdapter
import com.morpho.view.adapter.ScrollViewAdapter
import com.morpho.view.adapter.SwitchCompatAdapter
import com.morpho.view.adapter.TabLayoutAdapter
import com.morpho.view.adapter.TextInputLayoutAdapter
import com.morpho.view.adapter.TextViewAdapter
import com.morpho.view.adapter.ToolbarAdapter
import com.morpho.view.adapter.ViewPager2Adapter
import com.morpho.view.adapter.WebViewAdapter

/**
 * Centralized registry for all built-in Morpho view adapters.
 *
 * This class follows the Registry pattern to:
 * - Separate adapter registration from Morpho core initialization
 * - Enable easy testing and mocking
 * - Allow selective registration for smaller app sizes
 * - Follow Single Responsibility Principle (SRP)
 *
 * Usage:
 * ```kotlin
 * BuiltinAdapters.registerAll(context)  // Register all 35 adapters
 * // Or register selectively:
 * BuiltinAdapters.registerBasicViews()
 * BuiltinAdapters.registerLayoutContainers()
 * ```
 */
internal object BuiltinAdapters {

    /** Category: Basic view types (8 adapters) */
    private const val BASIC_VIEWS = "basic_views"

    /** Category: Layout containers (8 adapters) */
    private const val LAYOUT_CONTAINERS = "layout_containers"

    /** Category: Material & advanced widgets (8 adapters) */
    private const val MATERIAL_WIDGETS = "material_widgets"

    /** Category: Legacy & specialized views (9 adapters) */
    private const val LEGACY_VIEWS = "legacy_views"

    /** Category: Additional widget adapters (3 adapters) */
    private const val ADDITIONAL_WIDGETS = "additional_widgets"

    /**
     * Registers all 35 built-in adapters with the ViewFactoryRegistry.
     * Called automatically by [Morpho.initialize()].
     */
    @JvmStatic
    fun registerAll(context: Context) {
        com.morpho.view.widgets.WidgetSets.registerAll()
    }






    

    

    

    

    

    

    /** Widgets backed by the shared text/simple adapters (dynamic registry, no fixed index). */
    

    /**
     * Returns the list of all registered view type names.
     * Useful for debugging and validation.
     */
    @JvmStatic
    fun getRegisteredTypes(): List<String> = listOf(
        // Basic views
        "TextView", "LinearLayout", "ImageView", "Button",
        "ScrollView", "RecyclerView", "FrameLayout", "MorphoTextureView",
        // Layout containers
        "ConstraintLayout", "CoordinatorLayout", "GridLayout", "HorizontalScrollView",
        "NestedScrollView", "ViewPager2", "Toolbar", "TabLayout",
        // Material widgets
        "CardView", "Chip", "ChipGroup", "MaterialButton",
        "ExtendedFloatingActionButton", "BottomNavigationView", "SwitchCompat", "ProgressBar",
        // Legacy & specialized
        "ListView", "GridView", "RatingBar", "WebView",
        "TextInputLayout", "ComposeView", "MorphoOptimizedViewGroup",
        // Additional widgets
        "NumberPicker", "TimePicker", "DatePicker",
        // Shared-adapter widgets
        "EditText", "AppCompatEditText", "TextInputEditText", "CheckBox", "RadioButton", "RadioGroup",
        "ToggleButton", "SeekBar", "ImageButton", "View", "Space", "Guideline", "Barrier", "Switch", "TextClock", "Chronometer",
        "CalendarView", "SearchView", "AutoCompleteTextView", "VideoView",
        "Spinner", "ViewFlipper", "MaterialDivider", "FloatingActionButton", "MaterialCardView", "MaterialToolbar", "AppBarLayout",
        "Slider", "RangeSlider", "DrawerLayout", "NavigationView", "NavigationRailView", "BottomSheet", "Snackbar", "CollapsingToolbarLayout", "BottomAppBar",
        "MaterialSwitch", "LinearProgressIndicator", "CircularProgressIndicator", "FlexboxLayout", "SwipeRefreshLayout"
    )

    /**
     * Returns the count of built-in adapters per category.
     */
    @JvmStatic
    fun getAdapterCounts(): Map<String, Int> = mapOf(
        BASIC_VIEWS to 8,
        LAYOUT_CONTAINERS to 8,
        MATERIAL_WIDGETS to 8,
        LEGACY_VIEWS to 7,
        ADDITIONAL_WIDGETS to 24
    )
}