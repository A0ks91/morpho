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
        registerCategory(BASIC_VIEWS)
        registerCategory(LAYOUT_CONTAINERS)
        registerCategory(MATERIAL_WIDGETS)
        registerCategory(LEGACY_VIEWS)
        registerCategory(ADDITIONAL_WIDGETS)
    }

    /**
     * Registers only basic view adapters (TextView, LinearLayout, ImageView, Button,
     * ScrollView, RecyclerView, FrameLayout, ).
     * Useful for minimal app configurations.
     */
    @JvmStatic
    fun registerBasicViews() = registerCategory(BASIC_VIEWS)

    /**
     * Registers layout container adapters (ConstraintLayout, CoordinatorLayout, GridLayout,
     * HorizontalScrollView, NestedScrollView, ViewPager2, Toolbar, TabLayout).
     */
    @JvmStatic
    fun registerLayoutContainers() = registerCategory(LAYOUT_CONTAINERS)

    /**
     * Registers Material & advanced widget adapters (CardView, Chip, ChipGroup,
     * MaterialButton, ExtendedFloatingActionButton, BottomNavigationView,
     * SwitchCompat, ProgressBar).
     */
    @JvmStatic
    fun registerMaterialWidgets() = registerCategory(MATERIAL_WIDGETS)

    /**
     * Registers legacy & specialized view adapters (ListView, GridView, RatingBar,
     * WebView, TextInputLayout, ComposeView, MorphoOptimizedViewGroup).
     */
    @JvmStatic
    fun registerLegacyViews() = registerCategory(LEGACY_VIEWS)

    /**
     * Registers additional widget adapters (NumberPicker, TimePicker, DatePicker).
     */
    @JvmStatic
    fun registerAdditionalWidgets() = registerCategory(ADDITIONAL_WIDGETS)

    private fun registerCategory(category: String) {
        when (category) {
            BASIC_VIEWS -> registerBasicViewsInternal()
            LAYOUT_CONTAINERS -> registerLayoutContainersInternal()
            MATERIAL_WIDGETS -> registerMaterialWidgetsInternal()
            LEGACY_VIEWS -> registerLegacyViewsInternal()
            ADDITIONAL_WIDGETS -> registerAdditionalWidgetsInternal()
        }
    }

    private fun registerBasicViewsInternal() {
        ViewFactoryRegistry.register("TextView", TextViewAdapter())
        ViewFactoryRegistry.register("LinearLayout", LinearLayoutAdapter())
        ViewFactoryRegistry.register("ImageView", ImageViewAdapter())
        ViewFactoryRegistry.register("Button", ButtonAdapter())
        ViewFactoryRegistry.register("ScrollView", ScrollViewAdapter())
        ViewFactoryRegistry.register("RecyclerView", RecyclerViewAdapter())
        ViewFactoryRegistry.register("FrameLayout", FrameLayoutAdapter())
    }

    private fun registerLayoutContainersInternal() {
        ViewFactoryRegistry.register("ConstraintLayout", ConstraintLayoutAdapter())
        ViewFactoryRegistry.register("CoordinatorLayout", CoordinatorLayoutAdapter())
        ViewFactoryRegistry.register("GridLayout", GridLayoutAdapter())
        ViewFactoryRegistry.register("HorizontalScrollView", HorizontalScrollViewAdapter())
        ViewFactoryRegistry.register("NestedScrollView", NestedScrollViewAdapter())
        ViewFactoryRegistry.register("ViewPager2", ViewPager2Adapter())
        ViewFactoryRegistry.register("Toolbar", ToolbarAdapter())
        ViewFactoryRegistry.register("TabLayout", TabLayoutAdapter())
    }

    private fun registerMaterialWidgetsInternal() {
        ViewFactoryRegistry.register("CardView", CardViewAdapter())
        ViewFactoryRegistry.register("Chip", ChipAdapter())
        ViewFactoryRegistry.register("ChipGroup", ChipGroupAdapter())
        ViewFactoryRegistry.register("MaterialButton", MaterialButtonAdapter())
        ViewFactoryRegistry.register("ExtendedFloatingActionButton", ExtendedFloatingActionButtonAdapter())
        ViewFactoryRegistry.register("BottomNavigationView", BottomNavigationViewAdapter())
        ViewFactoryRegistry.register("SwitchCompat", SwitchCompatAdapter())
        ViewFactoryRegistry.register("ProgressBar", ProgressBarAdapter())
    }

    private fun registerLegacyViewsInternal() {
        ViewFactoryRegistry.register("ListView", ListViewAdapter())
        ViewFactoryRegistry.register("GridView", GridViewAdapter())
        ViewFactoryRegistry.register("RatingBar", RatingBarAdapter())
        ViewFactoryRegistry.register("WebView", WebViewAdapter())
        ViewFactoryRegistry.register("TextInputLayout", TextInputLayoutAdapter())
        ViewFactoryRegistry.register("ComposeView", ComposeViewAdapter())
        ViewFactoryRegistry.register("MorphoOptimizedViewGroup", MorphoOptimizedViewGroupAdapter())
    }

    private fun registerAdditionalWidgetsInternal() {
        ViewFactoryRegistry.register("NumberPicker", NumberPickerAdapter())
        ViewFactoryRegistry.register("TimePicker", TimePickerAdapter())
        ViewFactoryRegistry.register("DatePicker", DatePickerAdapter())
        registerMoreWidgets()
        com.morpho.view.adapter.registerFamilyWidgets()
    }

    /** Widgets backed by the shared text/simple adapters (dynamic registry, no fixed index). */
    private fun registerMoreWidgets() {
        val text = editTextAdapter()
        ViewFactoryRegistry.register("EditText", text)
        ViewFactoryRegistry.register("AppCompatEditText", text)
        ViewFactoryRegistry.register("TextInputEditText", text)
        ViewFactoryRegistry.register("CheckBox", checkBoxAdapter())
        ViewFactoryRegistry.register("RadioButton", radioButtonAdapter())
        ViewFactoryRegistry.register("RadioGroup", RadioGroupAdapter())
        ViewFactoryRegistry.register("ToggleButton", toggleButtonAdapter())
        ViewFactoryRegistry.register("SeekBar", SeekBarAdapter())
        ViewFactoryRegistry.register("ImageButton", ImageButtonAdapter())
        ViewFactoryRegistry.register("View", plainViewAdapter())
        ViewFactoryRegistry.register("Space", spaceAdapter())
        ViewFactoryRegistry.register("Guideline", guidelineAdapter())
        ViewFactoryRegistry.register("Barrier", BarrierAdapter())
        ViewFactoryRegistry.register("Switch", TextWidgetAdapter(::Switch))
        ViewFactoryRegistry.register("TextClock", TextWidgetAdapter(::TextClock))
        ViewFactoryRegistry.register("Chronometer", TextWidgetAdapter(::Chronometer))
        ViewFactoryRegistry.register("Spinner", SimpleViewAdapter(::Spinner))
        ViewFactoryRegistry.register("ViewFlipper", SimpleViewAdapter(::ViewFlipper))
        ViewFactoryRegistry.register("CalendarView", CalendarViewAdapter())
        ViewFactoryRegistry.register("SearchView", SearchViewAdapter())
        ViewFactoryRegistry.register("AutoCompleteTextView", AutoCompleteAdapter())
        ViewFactoryRegistry.register("VideoView", VideoViewAdapter())
        ViewFactoryRegistry.register("MaterialDivider", SimpleViewAdapter(::MaterialDivider))
        ViewFactoryRegistry.register("FloatingActionButton", SubclassAdapter(::FloatingActionButton, ImageViewAdapter()))
        ViewFactoryRegistry.register("MaterialCardView", SubclassAdapter(::MaterialCardView, CardViewAdapter()))
        ViewFactoryRegistry.register("MaterialToolbar", SubclassAdapter(::MaterialToolbar, ToolbarAdapter()))
        ViewFactoryRegistry.register("AppBarLayout", SubclassAdapter(::AppBarLayout, LinearLayoutAdapter()))
        ViewFactoryRegistry.register("FlexboxLayout", FlexboxLayoutAdapter())
        ViewFactoryRegistry.register("SwipeRefreshLayout", SwipeRefreshLayoutAdapter())
        ViewFactoryRegistry.register("Slider", com.morpho.view.adapter.SliderAdapter())
        ViewFactoryRegistry.register("RangeSlider", com.morpho.view.adapter.RangeSliderAdapter())
        ViewFactoryRegistry.register("DrawerLayout", com.morpho.view.adapter.DrawerLayoutAdapter())
        ViewFactoryRegistry.register("Snackbar", com.morpho.view.adapter.SnackbarAdapter())
        ViewFactoryRegistry.register("SideSheet", com.morpho.view.adapter.SideSheetAdapter())
        ViewFactoryRegistry.register("BottomSheet", com.morpho.view.adapter.BottomSheetAdapter())
        ViewFactoryRegistry.register("NavigationView", com.morpho.view.adapter.NavigationViewAdapter())
        ViewFactoryRegistry.register("NavigationRailView", com.morpho.view.adapter.NavigationRailViewAdapter())
        ViewFactoryRegistry.register("CollapsingToolbarLayout", SubclassAdapter(::CollapsingToolbarLayout, FrameLayoutAdapter()))
        ViewFactoryRegistry.register("BottomAppBar", SubclassAdapter(::BottomAppBar, ToolbarAdapter()))
        ViewFactoryRegistry.register("MaterialSwitch", SubclassAdapter(::MaterialSwitch, SwitchCompatAdapter()))
        ViewFactoryRegistry.register("LinearProgressIndicator", SubclassAdapter(::DelayedLinearProgress, ProgressBarAdapter()))
        ViewFactoryRegistry.register("CircularProgressIndicator", SubclassAdapter(::DelayedCircularProgress, ProgressBarAdapter()))
    }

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