package com.morpho.view

import android.view.ContextThemeWrapper
import android.view.View
import android.widget.TextView
import com.morpho.core.inflate.ViewInflator
import com.morpho.core.parser.BlueprintCompiler
import com.morpho.core.parser.MoshiStreamingParser
import com.morpho.core.view.BuiltinAdapters
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment

/** Every AppCompat and Material widget in the family list must inflate to its own class, not the FrameLayout fallback. */
@RunWith(RobolectricTestRunner::class)
class FamilyWidgetsTest {
    private val ctx = ContextThemeWrapper(RuntimeEnvironment.getApplication(), com.google.android.material.R.style.Theme_Material3_DayNight)
    init { BuiltinAdapters.registerAll(ctx) }

    private fun inflate(type: String, attrs: String = ""): View {
        val json = """{"version":1,"root":{"type":"$type","attributes":{$attrs},"layoutParams":{"width":"match_parent","height":"wrap_content"}}}"""
        return ViewInflator(ctx).inflate(BlueprintCompiler().compile(MoshiStreamingParser().parse(json.byteInputStream())))
    }

    private val classes = mapOf(
        "FragmentContainerView" to "androidx.fragment.app.FragmentContainerView",
        "GLSurfaceView" to "android.opengl.GLSurfaceView",
        "GestureOverlayView" to "android.gesture.GestureOverlayView",
        "TwoLineListItem" to "android.widget.TwoLineListItem",
        "DialerFilter" to "android.widget.DialerFilter",
        "SearchBar" to "com.google.android.material.search.SearchBar",
        "MaterialSearchView" to "com.google.android.material.search.SearchView",
        "MaterialSplitButton" to "com.google.android.material.button.MaterialSplitButton",
        "TabItem" to "com.google.android.material.tabs.TabItem",
        "AppCompatTextView" to "androidx.appcompat.widget.AppCompatTextView",
        "MaterialTextView" to "com.google.android.material.textview.MaterialTextView",
        "AppCompatCheckBox" to "androidx.appcompat.widget.AppCompatCheckBox",
        "MaterialCheckBox" to "com.google.android.material.checkbox.MaterialCheckBox",
        "AppCompatRadioButton" to "androidx.appcompat.widget.AppCompatRadioButton",
        "MaterialRadioButton" to "com.google.android.material.radiobutton.MaterialRadioButton",
        "AppCompatToggleButton" to "androidx.appcompat.widget.AppCompatToggleButton",
        "CheckedTextView" to "android.widget.CheckedTextView",
        "AppCompatCheckedTextView" to "androidx.appcompat.widget.AppCompatCheckedTextView",
        "AppCompatButton" to "androidx.appcompat.widget.AppCompatButton",
        "AppCompatImageView" to "androidx.appcompat.widget.AppCompatImageView",
        "AppCompatImageButton" to "androidx.appcompat.widget.AppCompatImageButton",
        "ShapeableImageView" to "com.google.android.material.imageview.ShapeableImageView",
        "BottomSheetDragHandleView" to "com.google.android.material.bottomsheet.BottomSheetDragHandleView",
        "AppCompatSeekBar" to "androidx.appcompat.widget.AppCompatSeekBar",
        "AppCompatRatingBar" to "androidx.appcompat.widget.AppCompatRatingBar",
        "AppCompatSpinner" to "androidx.appcompat.widget.AppCompatSpinner",
        "AppCompatAutoCompleteTextView" to "androidx.appcompat.widget.AppCompatAutoCompleteTextView",
        "MaterialAutoCompleteTextView" to "com.google.android.material.textfield.MaterialAutoCompleteTextView",
        "MultiAutoCompleteTextView" to "android.widget.MultiAutoCompleteTextView",
        "AppCompatMultiAutoCompleteTextView" to "androidx.appcompat.widget.AppCompatMultiAutoCompleteTextView",
        "LoadingIndicator" to "com.google.android.material.loadingindicator.LoadingIndicator",
        "MaterialButtonGroup" to "com.google.android.material.button.MaterialButtonGroup",
        "MaterialButtonToggleGroup" to "com.google.android.material.button.MaterialButtonToggleGroup",
        "ButtonBarLayout" to "androidx.appcompat.widget.ButtonBarLayout",
        "ActionBarContainer" to "androidx.appcompat.widget.ActionBarContainer",
        "ActionBarContextView" to "androidx.appcompat.widget.ActionBarContextView",
        "ActionBarOverlayLayout" to "androidx.appcompat.widget.ActionBarOverlayLayout",
        "DialogTitle" to "androidx.appcompat.widget.DialogTitle",
        "ListMenuItemView" to "androidx.appcompat.view.menu.ListMenuItemView",
        "ExpandedMenuView" to "androidx.appcompat.view.menu.ExpandedMenuView",
        "ActionMenuItemView" to "androidx.appcompat.view.menu.ActionMenuItemView",
        "ActivityChooserView" to "androidx.appcompat.widget.ActivityChooserView",
        "AlertDialogLayout" to "androidx.appcompat.widget.AlertDialogLayout",
        "ScrollingTabContainerView" to "androidx.appcompat.widget.ScrollingTabContainerView",
        "FitWindowsLinearLayout" to "androidx.appcompat.widget.FitWindowsLinearLayout",
        "OverflowLinearLayout" to "com.google.android.material.overflow.OverflowLinearLayout",
        "CircularRevealLinearLayout" to "com.google.android.material.circularreveal.CircularRevealLinearLayout",
        "ActionMenuView" to "androidx.appcompat.widget.ActionMenuView",
        "ContentFrameLayout" to "androidx.appcompat.widget.ContentFrameLayout",
        "FitWindowsFrameLayout" to "androidx.appcompat.widget.FitWindowsFrameLayout",
        "MaskableFrameLayout" to "com.google.android.material.carousel.MaskableFrameLayout",
        "CircularRevealFrameLayout" to "com.google.android.material.circularreveal.CircularRevealFrameLayout",
        "DockedToolbarLayout" to "com.google.android.material.dockedtoolbar.DockedToolbarLayout",
        "FloatingToolbarLayout" to "com.google.android.material.floatingtoolbar.FloatingToolbarLayout",
        "ListItemLayout" to "com.google.android.material.listitem.ListItemLayout",
        "ListItemRevealLayout" to "com.google.android.material.listitem.ListItemRevealLayout",
        "CircularRevealGridLayout" to "com.google.android.material.circularreveal.CircularRevealGridLayout",
        "CircularRevealRelativeLayout" to "com.google.android.material.circularreveal.CircularRevealRelativeLayout",
        "CircularRevealCardView" to "com.google.android.material.circularreveal.cardview.CircularRevealCardView",
        "ListItemCardView" to "com.google.android.material.listitem.ListItemCardView",
        "CircularRevealCoordinatorLayout" to "com.google.android.material.circularreveal.coordinatorlayout.CircularRevealCoordinatorLayout",
        "RelativeLayout" to "android.widget.RelativeLayout",
        "TableLayout" to "android.widget.TableLayout",
        "TableRow" to "android.widget.TableRow",
        "TabWidget" to "android.widget.TabWidget",
        "ZoomControls" to "android.widget.ZoomControls",
        "LinearLayoutCompat" to "androidx.appcompat.widget.LinearLayoutCompat",
        "ViewAnimator" to "android.widget.ViewAnimator",
        "ViewSwitcher" to "android.widget.ViewSwitcher",
        "TextSwitcher" to "android.widget.TextSwitcher",
        "ImageSwitcher" to "android.widget.ImageSwitcher",
        "AdapterViewFlipper" to "android.widget.AdapterViewFlipper",
        "StackView" to "android.widget.StackView",
        "ZoomButton" to "android.widget.ZoomButton",
        "QuickContactBadge" to "android.widget.QuickContactBadge",
        "CheckableImageButton" to "com.google.android.material.internal.CheckableImageButton",
        "ExpandableListView" to "android.widget.ExpandableListView",
        "SurfaceView" to "android.view.SurfaceView",
        "TextureView" to "android.view.TextureView",
        "Group" to "androidx.constraintlayout.widget.Group",
        "Flow" to "androidx.constraintlayout.helper.widget.Flow",
        "Layer" to "androidx.constraintlayout.helper.widget.Layer",
        "Placeholder" to "androidx.constraintlayout.widget.Placeholder",
        "ViewStub" to "android.view.ViewStub",
        "MediaController" to "android.widget.MediaController",
        "TabHost" to "android.widget.TabHost",
        "AnalogClock" to "android.widget.AnalogClock",
        "MotionLayout" to "androidx.constraintlayout.motion.widget.MotionLayout",
    )

    @Test fun everyFamilyTypeInflatesToItsOwnClass() {
        for ((type, cls) in classes) assertEquals(type, cls, inflate(type).javaClass.name)
    }

    @Test fun textWidgetsKeepTextAndCheckedState() {
        for (t in listOf("AppCompatTextView", "MaterialTextView", "AppCompatCheckBox", "MaterialCheckBox", "AppCompatRadioButton", "MaterialRadioButton", "AppCompatToggleButton")) {
            val v = inflate(t, "\"text\":\"hi\",\"textSize\":\"18sp\"") as TextView
            assertEquals(t, "hi", v.text.toString())
        }
        assertTrue((inflate("MaterialCheckBox", "\"checked\":true") as android.widget.CompoundButton).isChecked)
    }

    @Test fun toggleGroupSelectionAttrs() {
        val g = inflate("MaterialButtonToggleGroup", "\"singleSelection\":true,\"selectionRequired\":true") as com.google.android.material.button.MaterialButtonToggleGroup
        assertTrue(g.isSingleSelection); assertTrue(g.isSelectionRequired)
    }
}
