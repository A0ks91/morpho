package com.morpho.view

import android.graphics.PorterDuff
import android.view.ContextThemeWrapper
import android.view.View
import com.google.android.material.bottomappbar.BottomAppBar
import com.google.android.material.button.MaterialButton
import com.google.android.material.button.MaterialButtonGroup
import com.google.android.material.card.MaterialCardView
import com.google.android.material.checkbox.MaterialCheckBox
import com.google.android.material.divider.MaterialDivider
import com.google.android.material.floatingactionbutton.FloatingActionButton
import com.google.android.material.materialswitch.MaterialSwitch
import com.google.android.material.navigation.NavigationView
import com.google.android.material.navigationrail.NavigationRailView
import com.google.android.material.progressindicator.CircularProgressIndicator
import com.google.android.material.progressindicator.LinearProgressIndicator
import com.google.android.material.radiobutton.MaterialRadioButton
import com.google.android.material.slider.RangeSlider
import com.google.android.material.slider.Slider
import com.morpho.core.inflate.ViewInflator
import com.morpho.core.parser.BlueprintCompiler
import com.morpho.core.parser.MoshiStreamingParser
import com.morpho.core.pool.ViewPool
import com.morpho.core.view.BuiltinAdapters
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment

/** Each rare attr reaches the view's own setter, and a pooled view goes back to its original value on reset. */
@RunWith(RobolectricTestRunner::class)
class FamilyAttrsTest {
    private val ctx = ContextThemeWrapper(RuntimeEnvironment.getApplication(), com.google.android.material.R.style.Theme_Material3_DayNight)
    init { BuiltinAdapters.registerAll(ctx) }

    private fun inflate(type: String, attrs: String): View {
        val json = """{"version":1,"root":{"type":"$type","attributes":{$attrs},"layoutParams":{"width":"match_parent","height":"wrap_content"}}}"""
        return ViewInflator(ctx).inflate(BlueprintCompiler().compile(MoshiStreamingParser().parse(json.byteInputStream())))
    }

    @Test fun fabBorderIsDrawnByMorpho() {
        val fab = inflate("FloatingActionButton", "\"borderWidth\":4") as com.google.android.material.floatingactionbutton.FloatingActionButton
        // The ring sits inside an InsetDrawable by half the stroke, so its outer edge lands on the
        // shape edge and the whole ring stays inside the outline the elevation shadow follows.
        val inset = fab.foreground as android.graphics.drawable.InsetDrawable
        val fg = inset.drawable as com.google.android.material.shape.MaterialShapeDrawable
        assertEquals(4f, fg.strokeWidth)
        assertEquals(android.graphics.Color.TRANSPARENT, fg.fillColor!!.defaultColor)
        assertEquals(fab.rippleColorStateList!!.defaultColor, fg.strokeColor!!.defaultColor)
        assertEquals(fab.shapeAppearanceModel, fg.shapeAppearanceModel)
        // A pooled reset removes the border again.
        com.morpho.core.pool.ViewPool.reset(fab)
        assertEquals(null, fab.foreground)
    }

    @Test fun materialButton() {
        val b = inflate("MaterialButton", """"checkable":true,"insetTop":3,"insetBottom":4,"insetLeft":5,"insetRight":6,"iconTintMode":"multiply","backgroundTintMode":"screen","secondaryIconGravity":"end","secondaryIconTintMode":"src_atop"""") as MaterialButton
        assertEquals(true, b.isCheckable); assertEquals(3, b.insetTop); assertEquals(4, b.insetBottom); assertEquals(5, b.insetLeft); assertEquals(6, b.insetRight)
        assertEquals(PorterDuff.Mode.MULTIPLY, b.iconTintMode); assertEquals(PorterDuff.Mode.SCREEN, b.backgroundTintMode)
        assertEquals(3, b.secondaryIconGravity); assertEquals(PorterDuff.Mode.SRC_ATOP, b.secondaryIconTintMode)
    }

    @Test fun groupsCardsAndChecks() {
        assertEquals(9, (inflate("MaterialButtonGroup", "\"spacing\":9") as MaterialButtonGroup).spacing)
        val c = inflate("MaterialCardView", "\"checkable\":true,\"checkedIconGravity\":\"bottom_end\"") as MaterialCardView
        assertEquals(true, c.isCheckable); assertEquals(8388693, c.checkedIconGravity)
        val cb = inflate("MaterialCheckBox", "\"useMaterialThemeColors\":false,\"checkedState\":\"indeterminate\",\"buttonIconTintMode\":\"add\",\"buttonTint\":\"#FF0000\",\"buttonTintMode\":\"multiply\"") as MaterialCheckBox
        assertEquals(false, cb.isUseMaterialThemeColors); assertEquals(MaterialCheckBox.STATE_INDETERMINATE, cb.checkedState)
        assertEquals(PorterDuff.Mode.ADD, cb.buttonIconTintMode); assertEquals(0xFFFF0000.toInt(), androidx.core.widget.CompoundButtonCompat.getButtonTintList(cb)!!.defaultColor); assertEquals(PorterDuff.Mode.MULTIPLY, cb.supportButtonTintMode)
        assertEquals(false, (inflate("MaterialRadioButton", "\"useMaterialThemeColors\":false") as MaterialRadioButton).isUseMaterialThemeColors)
    }

    @Test fun dividersSwitchAndFab() {
        val d = inflate("MaterialDivider", "\"dividerInsetStart\":7,\"dividerInsetEnd\":8") as MaterialDivider
        assertEquals(7, d.dividerInsetStart); assertEquals(8, d.dividerInsetEnd)
        val nv = inflate("NavigationView", "\"dividerInsetStart\":2,\"dividerInsetEnd\":3") as NavigationView
        assertEquals(2, nv.dividerInsetStart); assertEquals(3, nv.dividerInsetEnd)
        val sw = inflate("MaterialSwitch", "\"thumbIconTintMode\":\"multiply\",\"trackDecorationTintMode\":\"screen\"") as MaterialSwitch
        assertEquals(PorterDuff.Mode.MULTIPLY, sw.thumbIconTintMode); assertEquals(PorterDuff.Mode.SCREEN, sw.trackDecorationTintMode)
        assertEquals(PorterDuff.Mode.ADD, (inflate("FloatingActionButton", "\"backgroundTintMode\":\"add\"") as FloatingActionButton).backgroundTintMode)
    }

    @Test fun progressIndicators() {
        val l = inflate("LinearProgressIndicator", "\"indicatorColor\":\"#00FF00\",\"trackColor\":\"#0000FF\",\"showAnimationBehavior\":\"inward\",\"hideAnimationBehavior\":\"escape\",\"indicatorDirection\":\"righttoleft\",\"trackStopIndicatorSize\":4") as LinearProgressIndicator
        assertEquals(0xFF00FF00.toInt(), l.indicatorColor[0]); assertEquals(0xFF0000FF.toInt(), l.trackColor)
        assertEquals(2, l.showAnimationBehavior); assertEquals(3, l.hideAnimationBehavior); assertEquals(1, l.indicatorDirection); assertEquals(4, l.trackStopIndicatorSize)
        val c = inflate("CircularProgressIndicator", "\"indicatorSize\":60,\"indicatorDirection\":\"counterclockwise\"") as CircularProgressIndicator
        assertEquals(60, c.indicatorSize); assertEquals(1, c.indicatorDirection)
    }

    @Test fun slidersAndBars() {
        val s = inflate("Slider", "\"labelBehavior\":\"gone\",\"trackStopIndicatorSize\":3") as Slider
        assertEquals(2, s.labelBehavior); assertEquals(3, s.trackStopIndicatorSize)
        assertEquals(1, (inflate("RangeSlider", "\"labelBehavior\":\"withinbounds\"") as RangeSlider).labelBehavior)
        val r = inflate("NavigationRailView", "\"itemIconSize\":30,\"itemIconGravity\":\"start\",\"menuGravity\":\"center\",\"expanded\":true") as NavigationRailView
        assertEquals(30, r.itemIconSize); assertEquals(1, r.itemIconGravity); assertEquals(17, r.menuGravity); assertEquals(true, r.isExpanded)
        val ba = inflate("BottomAppBar", "\"fabAlignmentMode\":\"end\",\"fabAnchorMode\":\"cradle\",\"fabAnimationMode\":\"fade\",\"menuAlignmentMode\":\"start\"") as BottomAppBar
        assertEquals(1, ba.fabAlignmentMode); assertEquals(1, ba.fabAnchorMode); assertEquals(2, ba.fabAnimationMode); assertEquals(1, ba.menuAlignmentMode)
    }

    @Test fun badValuesAreIgnoredAndWrongViewsUntouched() {
        val b = inflate("MaterialButton", "\"insetTop\":\"abc\",\"iconTintMode\":\"nope\",\"secondaryIconGravity\":\"sideways\"") as MaterialButton
        assertNotNull(b)
        assertNotNull(inflate("TextView", "\"insetTop\":5,\"checkable\":true,\"indicatorColor\":\"#fff\""))
    }

    @Test fun poolResetPutsOriginalsBack() {
        val b = inflate("MaterialButton", "\"checkable\":true,\"insetTop\":11,\"iconTintMode\":\"add\"") as MaterialButton
        val fresh = MaterialButton(ctx)
        ViewPool.reset(b)
        assertEquals(fresh.isCheckable, b.isCheckable); assertEquals(fresh.insetTop, b.insetTop); assertEquals(fresh.iconTintMode, b.iconTintMode)
    }

    @Test fun batchB() {
        val sw = inflate("SwitchCompat", "\"thumbTintMode\":\"multiply\",\"trackTintMode\":\"screen\",\"textOn\":\"ON\",\"textOff\":\"OFF\"") as androidx.appcompat.widget.SwitchCompat
        assertEquals(PorterDuff.Mode.MULTIPLY, sw.thumbTintMode); assertEquals(PorterDuff.Mode.SCREEN, sw.trackTintMode); assertEquals("ON", sw.textOn.toString()); assertEquals("OFF", sw.textOff.toString())
        val tb = inflate("MaterialToolbar", "\"contentInsetLeft\":7,\"contentInsetRight\":8,\"contentInsetStartWithNavigation\":9,\"contentInsetEndWithActions\":10,\"logoScaleType\":\"center_crop\"") as com.google.android.material.appbar.MaterialToolbar
        assertEquals(7, tb.contentInsetLeft); assertEquals(8, tb.contentInsetRight); assertEquals(9, tb.contentInsetStartWithNavigation); assertEquals(10, tb.contentInsetEndWithActions)
        assertEquals(android.widget.ImageView.ScaleType.CENTER_CROP, tb.logoScaleType)
        val sp = inflate("Spinner", "\"prompt\":\"Pick\",\"dropDownWidth\":120,\"dropDownVerticalOffset\":3,\"dropDownHorizontalOffset\":4,\"entries\":\"a, b\"") as android.widget.Spinner
        assertEquals("Pick", sp.prompt.toString()); assertEquals(120, sp.dropDownWidth); assertEquals(3, sp.dropDownVerticalOffset); assertEquals(4, sp.dropDownHorizontalOffset); assertEquals(2, sp.adapter.count)
        val ch = inflate("Chip", "\"checkable\":true") as com.google.android.material.chip.Chip
        assertEquals(true, ch.isCheckable)
    }

    @Test fun collapsingToolbar() {
        val c = inflate("CollapsingToolbarLayout", "\"titleEnabled\":false,\"titleCollapseMode\":1,\"expandedTitleGravity\":17,\"collapsedTitleGravity\":5,\"expandedTitleTextSize\":30,\"collapsedTitleTextSize\":18,\"contentScrim\":\"#FF0000\",\"statusBarScrim\":\"#00FF00\"") as com.google.android.material.appbar.CollapsingToolbarLayout
        assertEquals(false, c.isTitleEnabled); assertEquals(1, c.titleCollapseMode); assertEquals(17, c.expandedTitleGravity); assertEquals(5, c.collapsedTitleGravity)
        assertEquals(30, c.expandedTitleTextSize.toInt()); assertEquals(18, c.collapsedTitleTextSize.toInt())
        assertNotNull(c.contentScrim); assertNotNull(c.statusBarScrim)
    }

    @Test fun textInputLayoutAndLift() {
        val til = inflate("TextInputLayout", "\"boxStrokeErrorColor\":\"#FF0000\",\"counterTextColor\":\"#00FF00\",\"cursorColor\":\"#0000FF\",\"expandedHintEnabled\":false,\"startIconCheckable\":true,\"endIconCheckable\":true,\"startIconContentDescription\":\"s\",\"endIconContentDescription\":\"e\",\"errorContentDescription\":\"err\",\"startIconScaleType\":\"center_crop\",\"endIconScaleType\":\"fit_xy\",\"startIconTint\":\"#111111\",\"startIconTintMode\":\"multiply\",\"endIconTint\":\"#222222\",\"endIconTintMode\":\"screen\",\"errorIconTint\":\"#333333\",\"errorIconTintMode\":\"add\",\"errorTextColor\":\"#444444\",\"helperTextTextColor\":\"#555555\",\"hintTextColor\":\"#666666\",\"placeholderTextColor\":\"#777777\",\"prefixTextColor\":\"#888888\",\"suffixTextColor\":\"#999999\",\"passwordToggleTint\":\"#AAAAAA\",\"passwordToggleTintMode\":\"multiply\"") as com.google.android.material.textfield.TextInputLayout
        assertEquals(0xFFFF0000.toInt(), til.boxStrokeErrorColor!!.defaultColor); assertEquals(0xFF00FF00.toInt(), til.counterTextColor!!.defaultColor)
        assertEquals(0xFF0000FF.toInt(), til.cursorColor!!.defaultColor); assertEquals(false, til.isExpandedHintEnabled)
        assertEquals(true, til.isStartIconCheckable); assertEquals(true, til.isEndIconCheckable)
        assertEquals("s", til.startIconContentDescription.toString()); assertEquals("e", til.endIconContentDescription.toString()); assertEquals("err", til.errorContentDescription.toString())
        assertEquals(android.widget.ImageView.ScaleType.CENTER_CROP, til.startIconScaleType); assertEquals(android.widget.ImageView.ScaleType.FIT_XY, til.endIconScaleType)
        val ab = inflate("AppBarLayout", "\"liftOnScrollColor\":\"#FF00FF\"") as com.google.android.material.appbar.AppBarLayout
        assertNotNull(ab)
        // pool reset puts the original values back
        com.morpho.core.pool.ViewPool.reset(til)
        assertEquals(true, til.isExpandedHintEnabled); assertEquals(com.google.android.material.textfield.TextInputLayout(ctx).isStartIconCheckable, til.isStartIconCheckable)
        com.morpho.core.pool.ViewPool.reset(ab)
    }

    @Test fun searchBarAndView() {
        val sb = inflate("SearchBar", "\"text\":\"q\",\"hint\":\"h\",\"textCentered\":true,\"liftOnScroll\":false,\"strokeColor\":\"#FF0000\",\"strokeWidth\":3,\"maxWidth\":400,\"defaultScrollFlagsEnabled\":false,\"onLoadAnimationFadeInEnabled\":false") as com.google.android.material.search.SearchBar
        assertEquals("q", sb.text.toString()); assertEquals("h", sb.hint.toString()); assertEquals(true, sb.textCentered); assertEquals(false, sb.isLiftOnScroll)
        assertEquals(0xFFFF0000.toInt(), sb.strokeColor); assertEquals(3, sb.strokeWidth.toInt()); assertEquals(400, sb.maxWidth)
        assertEquals(false, sb.isDefaultScrollFlagsEnabled); assertEquals(false, sb.isOnLoadAnimationFadeInEnabled)
        val sv = inflate("MaterialSearchView", "\"hint\":\"hh\",\"text\":\"tt\",\"searchPrefixText\":\"p\",\"animatedNavigationIcon\":false,\"menuItemsAnimated\":false,\"autoShowKeyboard\":false,\"useWindowInsetsController\":false") as com.google.android.material.search.SearchView
        assertEquals("hh", sv.hint.toString()); assertEquals("tt", sv.text.toString()); assertEquals("p", sv.searchPrefixText.toString())
        assertEquals(false, sv.isAnimatedNavigationIcon); assertEquals(false, sv.isMenuItemsAnimated); assertEquals(false, sv.isAutoShowKeyboard); assertEquals(false, sv.isUseWindowInsetsController)
    }

    @Test fun multiColorIndicatorSurvivesPoolRestore() {
        val multi = CircularProgressIndicator(ctx).also { it.setIndicatorColor(1, 2, 3) }
        val bp = BlueprintCompiler().compile(com.morpho.core.parser.LayoutNode(type = "CircularProgressIndicator", attributes = mapOf("indicatorColor" to "#112233")))
        com.morpho.view.adapter.FamilyAttrs.apply(multi, bp)
        assertEquals(listOf(0xFF112233.toInt()), multi.indicatorColor.toList())
        com.morpho.view.adapter.FamilyAttrs.restore(multi)
        assertEquals(listOf(1, 2, 3), multi.indicatorColor.toList())
    }

    /** An older Material lacks some members: the row that calls one is skipped and not retried, and the rest of the view still loads. */
    @Test fun rowWithMissingLibraryMemberIsSkipped() {
        val json = """{"version":1,"root":{"type":"View","attributes":{},"layoutParams":{"width":"10dp","height":"10dp"}}}"""
        val bp = BlueprintCompiler().compile(MoshiStreamingParser().parse(json.byteInputStream()))
        var calls = 0
        val row = com.morpho.view.adapter.FamilyAttr<View, String>(1, View::class.java, { _, _ -> "x" }, { null }, { _, _ -> calls++; throw NoSuchMethodError("setThing") })
        val v = View(ctx)
        val originals = HashMap<Int, Any?>()
        row.applyTo(v, bp, originals)
        row.applyTo(v, bp, originals)
        row.restore(v, "x")
        assertEquals(1, calls)
        assertEquals(true, originals.isEmpty())
    }
}
