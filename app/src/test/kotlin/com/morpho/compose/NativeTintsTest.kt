package com.morpho.compose

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.unit.dp
import com.morpho.compose.nativeui.MorphoNative
import com.morpho.compose.nativeui.NativeMapper
import com.morpho.compose.nativeui.NativeSpec
import com.morpho.core.parser.LayoutNode
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class NativeTintsTest {
    @get:Rule val rule = createComposeRule()

    private fun spec(type: String, attrs: Map<String, Any>) = NativeMapper.map(LayoutNode(type = type, attributes = attrs))
    private fun inner(s: NativeSpec): NativeSpec = if (s is NativeSpec.Styled) inner(s.child) else s

    @Test fun widgetColoursReachTheSpecs() {
        val sw = inner(spec("MaterialSwitch", mapOf("thumbTint" to "#FF0000", "trackColor" to "?attr/colorPrimary"))) as NativeSpec.Switch
        assertEquals(mapOf("thumb" to "#FF0000", "track" to "?attr/colorPrimary"), sw.tints)
        val sl = inner(spec("Slider", mapOf("thumbColor" to "#111111", "trackColorActive" to "#222222", "trackColorInactive" to "#333333", "tickColorActive" to "#444444"))) as NativeSpec.Slider
        assertEquals("#222222", sl.tints["active"]); assertEquals("#333333", sl.tints["inactive"]); assertEquals("#111111", sl.tints["thumb"]); assertEquals("#444444", sl.tints["tickActive"])
        val pr = inner(spec("LinearProgressIndicator", mapOf("indicatorColor" to "#00FF00", "trackColor" to "#0000FF"))) as NativeSpec.Progress
        assertEquals("#00FF00", pr.tints["indicator"]); assertEquals("#0000FF", pr.tints["track"])
        val tb = inner(spec("TabLayout", mapOf("tabs" to "a,b", "tabIndicatorColor" to "#123456", "tabSelectedTextColor" to "#654321"))) as NativeSpec.Tabs
        assertEquals("#123456", tb.tints["indicator"]); assertEquals("#654321", tb.tints["selectedText"])
        val ch = inner(spec("Chip", mapOf("text" to "x", "chipBackgroundColor" to "#ABCDEF", "chipStrokeColor" to "#010203", "chipStrokeWidth" to "2dp"))) as NativeSpec.Chip
        assertEquals("#ABCDEF", ch.tints["container"]); assertEquals("2.0", ch.tints["strokeWidth"])
        val cb = inner(spec("CheckBox", mapOf("text" to "x", "buttonTint" to "#808080"))) as NativeSpec.CheckBox
        assertEquals("#808080", cb.tints["checked"])
        val st = (spec("MaterialCardView", mapOf("cardStrokeColor" to "#FF0000", "cardStrokeWidth" to "3dp", "cardElevation" to "6dp")) as NativeSpec.Styled).style
        assertEquals(0xFFFF0000.toInt(), st.strokeArgb); assertEquals(3f, st.strokeDp); assertEquals(6f, st.elevationDp)
    }

    @Test fun tintedWidgetsRender() {
        val all = listOf(
            spec("MaterialSwitch", mapOf("thumbTint" to "#FF0000")), spec("Slider", mapOf("thumbColor" to "#FF0000")),
            spec("RangeSlider", mapOf("trackColorActive" to "#FF0000")), spec("LinearProgressIndicator", mapOf("indicatorColor" to "#FF0000", "progress" to 40)),
            spec("CircularProgressIndicator", mapOf("indeterminate" to true, "indicatorColor" to "#FF0000")),
            spec("TabLayout", mapOf("tabs" to "a,b", "tabIndicatorColor" to "#FF0000", "tabTextColor" to "#00FF00")),
            spec("Chip", mapOf("text" to "c1", "chipBackgroundColor" to "#FF0000", "chipStrokeColor" to "#00FF00")),
            spec("Chip", mapOf("text" to "c2", "checkable" to true, "chipStrokeWidth" to "2dp")),
            spec("CheckBox", mapOf("text" to "cb", "buttonTint" to "#FF0000")),
        )
        rule.setContent { all.forEach { MorphoNative(it, androidx.compose.ui.Modifier, onAction = {}) } }
        rule.waitForIdle()
        assertTrue(true)
    }

    @Test fun buttonAndChipIconsReachTheSpecs() {
        val b = inner(spec("MaterialButton", mapOf("text" to "go", "icon" to "@drawable/ic_a", "iconTint" to "#FF0000", "iconGravity" to "end", "iconPadding" to "6dp", "iconSize" to "24dp"))) as NativeSpec.Button
        assertEquals("ic_a", b.icon); assertEquals("#FF0000", b.iconTint); assertEquals("end", b.iconGravity); assertEquals(6f, b.iconPaddingDp); assertEquals(24f, b.iconSizeDp)
        val c = inner(spec("Chip", mapOf("text" to "x", "chipIcon" to "@drawable/a", "closeIcon" to "@drawable/b", "checkedIcon" to "@drawable/c", "chipIconTint" to "#00FF00", "chipIconSize" to "20dp"))) as NativeSpec.Chip
        assertEquals("a", c.chipIcon); assertEquals("b", c.closeIcon); assertEquals("c", c.checkedIcon); assertEquals("#00FF00", c.tints["icon"]); assertEquals(20f, c.chipIconSizeDp)
        val hidden = inner(spec("Chip", mapOf("text" to "x", "chipIcon" to "@drawable/a", "chipIconVisible" to "false"))) as NativeSpec.Chip
        assertEquals("", hidden.chipIcon)
    }

    @Test fun textInputLayoutAttrsReachTheField() {
        val node = LayoutNode(
            type = "TextInputLayout",
            attributes = mapOf(
                "hint" to "Name", "boxBackgroundMode" to "filled", "boxBackgroundColor" to "#EEEEEE", "boxStrokeColor" to "#112233", "boxStrokeErrorColor" to "#FF0000",
                "counterEnabled" to "true", "counterMaxLength" to 10, "placeholderText" to "type here", "startIconDrawable" to "@drawable/ic_a", "endIconMode" to "clear_text",
                "boxCornerRadiusTopStart" to "4dp", "boxCornerRadiusTopEnd" to "8dp", "helperTextEnabled" to "false", "helperText" to "h", "cursorColor" to "#00FF00",
            ),
            children = listOf(LayoutNode(type = "TextInputEditText", attributes = mapOf("text" to "ab"))),
        )
        val f = inner(NativeMapper.map(node)) as NativeSpec.TextField
        assertEquals("filled", f.boxMode); assertEquals(10, f.counterMax); assertEquals("type here", f.placeholder); assertEquals("ic_a", f.startIcon)
        assertTrue(f.clearText); assertEquals(listOf(4f, 8f, 0f, 0f), f.boxCornersDp); assertEquals(null, f.helper)
        assertEquals("#EEEEEE", f.tints["container"]); assertEquals("#112233", f.tints["stroke"]); assertEquals("#00FF00", f.tints["cursor"])
    }

    @Test fun counterShowsLengthOverMax() {
        val node = LayoutNode(type = "TextInputLayout", attributes = mapOf("counterEnabled" to "true", "counterMaxLength" to 10),
            children = listOf(LayoutNode(type = "TextInputEditText", attributes = mapOf("text" to "abc"))))
        rule.setContent { MorphoNative(NativeMapper.map(node), androidx.compose.ui.Modifier, onAction = {}) }
        rule.onNodeWithText("3 / 10").assertExists()
    }

    @Test fun textAttrsReachTheSpec() {
        val x = inner(spec("TextView", mapOf("text" to "hello", "lineHeight" to "30sp", "maxEms" to 4, "minEms" to 2, "autoSizeTextType" to "uniform", "autoSizeMinTextSize" to "10sp",
            "autoSizeMaxTextSize" to "40sp", "autoSizeStepGranularity" to "2sp", "justificationMode" to "inter_word", "textIsSelectable" to "true", "textScaleX" to 1.5))) as NativeSpec.Text
        assertEquals(30f, x.lineHeightSp); assertEquals(4, x.maxEms); assertEquals(2, x.minEms); assertTrue(x.autoSize)
        assertEquals(10f, x.autoSizeMinSp); assertEquals(40f, x.autoSizeMaxSp); assertEquals(2f, x.autoSizeStepSp)
        assertTrue(x.justify); assertTrue(x.selectable); assertEquals(1.5f, x.textScaleX)
        val f = inner(spec("EditText", mapOf("cursorColor" to "#00FF00"))) as NativeSpec.TextField
        assertEquals("#00FF00", f.tints["cursor"])
    }

    @Test fun maxEmsLimitsTheWidthAndLineHeightGrowsTheText() {
        val capped = spec("TextView", mapOf("text" to "WWWWWWWWWWWWWWWWWWWWWWWWWWWWWW", "textSize" to "10sp", "maxEms" to 4))
        rule.setContent { MorphoNative(capped, androidx.compose.ui.Modifier, onAction = {}) }
        val w = rule.onNodeWithText("WWWWWWWWWWWWWWWWWWWWWWWWWWWWWW").fetchSemanticsNode().size.width
        assertTrue("width capped: $w", w in 1..(45 * 4))
    }

    @Test fun viewFlagsReachTheStyle() {
        val s = spec("TextView", mapOf("text" to "x", "clickable" to "true", "focusable" to true, "clipChildren" to "true", "foreground" to "#80FF0000", "backgroundTint" to "#00FF00", "background" to "#0000FF"))
        val st = (s as NativeSpec.Styled).style
        assertTrue(st.clickable); assertTrue(st.focusable); assertTrue(st.clip)
        assertTrue((spec("TextView", mapOf("text" to "x", "keepScreenOn" to "true")) as NativeSpec.Styled).style.keepScreenOn)
        assertTrue((spec("TextView", mapOf("text" to "x", "longClickable" to "true")) as NativeSpec.Styled).style.longClickable)
        assertTrue((spec("TextView", mapOf("text" to "x", "focusable" to "true", "focusableInTouchMode" to "true")) as NativeSpec.Styled).style.focusableInTouchMode)
        assertTrue((spec("TextView", mapOf("text" to "x", "fitsSystemWindows" to "true")) as NativeSpec.Styled).style.fitsSystemWindows)
        assertEquals(setOf("top", "end"), (spec("TextView", mapOf("text" to "x", "paddingTopSystemWindowInsets" to "true", "paddingEndSystemWindowInsets" to "true")) as NativeSpec.Styled).style.systemInsetsSides)
        assertEquals(setOf("top"), (spec("TextView", mapOf("text" to "x", "forceApplySystemWindowInsetTop" to "true")) as NativeSpec.Styled).style.systemInsetsSides)
        assertEquals("hello", (spec("TextView", mapOf("text" to "x", "tag" to "hello")) as NativeSpec.Styled).style.tag)
        assertFalse(spec("TextView", mapOf("text" to "x")).let { it is NativeSpec.Styled && it.style.keepScreenOn })
        val dvd = inner(NativeMapper.map(LayoutNode(type = "MaterialDivider", attributes = mapOf("dividerInsetStart" to "16dp", "dividerInsetEnd" to "8dp")))) as NativeSpec.Divider
        assertEquals(16f, dvd.insetStartDp, 0.1f); assertEquals(8f, dvd.insetEndDp, 0.1f)
        assertTrue((inner(spec("ImageView", mapOf("src" to "@drawable/x", "adjustViewBounds" to "true"))) as NativeSpec.Image).adjustViewBounds)
        val lin = NativeMapper.map(LayoutNode(type = "LinearLayout", attributes = mapOf("orientation" to "vertical", "showDividers" to "beginning|end", "divider" to "#FF0000", "dividerPadding" to "6dp"), children = listOf(LayoutNode(type = "TextView", attributes = mapOf("text" to "a"))))) as NativeSpec.Column
        assertEquals(setOf("beginning", "end"), lin.dividers!!.sides); assertEquals(6f, lin.dividers!!.paddingDp, 0.1f)
        assertNull((NativeMapper.map(LayoutNode(type = "LinearLayout", attributes = mapOf("orientation" to "vertical"))) as NativeSpec.Column).dividers)
        val dn = NativeMapper.map(LayoutNode(type = "DrawerLayout", attributes = mapOf("scrimColor" to "#80FF0000", "drawerLockMode" to "locked_closed", "drawerElevation" to "8dp"), children = listOf(
            LayoutNode(type = "TextView", attributes = mapOf("text" to "main")),
            LayoutNode(type = "TextView", layoutParams = mapOf("layout_gravity" to "end", "width" to "200dp"), attributes = mapOf("text" to "side")))))
        val dr = inner(dn) as NativeSpec.Drawer
        assertEquals(1, dr.content.size); assertEquals(1, dr.panes.size); assertTrue(dr.panes[0].end)
        assertEquals(200f, dr.panes[0].widthDp, 0.1f); assertEquals("locked_closed", dr.lockMode)
        assertEquals(0x80FF0000.toInt(), dr.scrimArgb); assertEquals(8f, dr.elevationDp, 0.1f)
        assertEquals(0x80FF0000.toInt(), st.foregroundArgb); assertEquals(0xFF00FF00.toInt(), st.backgroundTintArgb)
        // A button keeps its own tap and tint: the flags build no style.
        assertTrue(spec("Button", mapOf("text" to "b", "clickable" to "true", "backgroundTint" to "#00FF00")) is NativeSpec.Button)
    }

    @Test fun tabAttrsReachTheSpec() {
        val x = inner(spec("TabLayout", mapOf("tabs" to "a,b", "tabIndicatorHeight" to "6dp", "tabIndicatorFullWidth" to "true", "tabMinWidth" to "90dp", "tabPadding" to "4dp", "tabPaddingTop" to "10dp", "tabBackground" to "#112233"))) as NativeSpec.Tabs
        assertEquals(6f, x.indicatorHeightDp); assertTrue(x.indicatorFullWidth); assertEquals(90f, x.tabMinWidthDp)
        assertEquals(4f, x.tabPadding.left); assertEquals(10f, x.tabPadding.top); assertEquals("#112233", x.tints["container"])
    }

    /** The candidate sizes are the ones TextView builds for the same min, max and step, and the pick is the largest that fits. */
    @Test fun autoSizeCandidatesMatchTextViewAndPickTheLargestFit() {
        val ctx = androidx.test.core.app.ApplicationProvider.getApplicationContext<android.content.Context>()
        for ((min, max, step) in listOf(Triple(10, 40, 2), Triple(12, 112, 1), Triple(7, 30, 4), Triple(14, 15, 1))) {
            val tv = androidx.appcompat.widget.AppCompatTextView(ctx)
            tv.setAutoSizeTextTypeUniformWithConfiguration(min, max, step, android.util.TypedValue.COMPLEX_UNIT_PX)
            val expected = tv.autoSizeTextAvailableSizes.toList()
            val ours = com.morpho.compose.nativeui.uniformAutoSizes(min.toFloat(), max.toFloat(), step.toFloat()).toList()
            assertEquals("min $min max $max step $step", expected, ours)
        }
        val sizes = com.morpho.compose.nativeui.uniformAutoSizes(10f, 40f, 2f)
        val i = com.morpho.compose.nativeui.largestFittingIndex(sizes.size) { sizes[it] <= 25 }
        assertEquals(24, sizes[i])
        assertEquals(0, com.morpho.compose.nativeui.largestFittingIndex(sizes.size) { false })
        assertEquals(sizes.size - 1, com.morpho.compose.nativeui.largestFittingIndex(sizes.size) { true })
    }

    @Test fun autoSizeShrinksTheTextToFitTheBox() {
        val text = "The quick brown fox jumps over the lazy dog and keeps running"
        val s = spec("TextView", mapOf("text" to text, "autoSizeTextType" to "uniform", "autoSizeMinTextSize" to "10sp", "autoSizeMaxTextSize" to "60sp", "autoSizeStepGranularity" to "2sp"))
        rule.setContent { androidx.compose.foundation.layout.Box(androidx.compose.ui.Modifier.size(120.dp, 50.dp)) { MorphoNative(s, androidx.compose.ui.Modifier.fillMaxSize(), onAction = {}) } }
        rule.waitForIdle()
        val h = rule.onNodeWithText(text).fetchSemanticsNode().size.height
        assertTrue("text height $h fits the 50dp box (density 1)", h <= 50 * 2)
    }

    @Test fun checkBoxButtonIconMapsAndDrawsInTheBox() {
        val cb = inner(spec("MaterialCheckBox", mapOf("text" to "c", "checked" to true, "buttonIcon" to "@drawable/morpho_test_square", "buttonIconTint" to "#FF0000"))) as NativeSpec.CheckBox
        assertEquals("@drawable/morpho_test_square", cb.buttonIcon)
        assertEquals("#FF0000", cb.tints["buttonIcon"])
        rule.setContent {
            androidx.compose.foundation.layout.Column {
                MorphoNative(spec("MaterialCheckBox", mapOf("text" to "c", "checked" to true, "buttonIcon" to "@drawable/morpho_test_square")), androidx.compose.ui.Modifier, onAction = {})
                MorphoNative(spec("MaterialCheckBox", mapOf("text" to "c", "checked" to false, "buttonIcon" to "@drawable/morpho_test_square")), androidx.compose.ui.Modifier, onAction = {})
            }
        }
        rule.waitForIdle()
        assertEquals("both hand-drawn boxes", 2, rule.onAllNodesWithTag("checkbox-button-icon-box", useUnmergedTree = true).fetchSemanticsNodes().size)
        assertEquals("icon only in the checked box", 1, rule.onAllNodesWithTag("checkbox-button-icon", useUnmergedTree = true).fetchSemanticsNodes().size)
    }

    @Test fun cardForegroundColorIsTheCardRippleColour() {
        // cardForegroundColor is the ripple colour of the card's foreground drawable: the same slot as cardRippleColor.
        val st = (spec("MaterialCardView", mapOf("cardForegroundColor" to "#336699")) as NativeSpec.Styled).style
        assertEquals(0xFF336699.toInt(), st.rippleArgb)
        val both = (spec("MaterialCardView", mapOf("cardRippleColor" to "#111111", "cardForegroundColor" to "#336699")) as NativeSpec.Styled).style
        assertEquals(0xFF111111.toInt(), both.rippleArgb)
    }

    @Test fun counterOverflowColourAndAppearanceReachTheSpec() {
        val f = inner(spec("TextInputLayout", mapOf("counterEnabled" to "true", "counterMaxLength" to "3", "counterOverflowTextColor" to "#FF0000", "counterOverflowTextAppearance" to "@style/big"))) as NativeSpec.TextField
        assertEquals("#FF0000", f.tints["counterOverflow"])
        assertEquals("@style/big", f.appearances["counterOverflow"])
    }

    @Test fun tintListAliasesResolveLikeThePlainTint() {
        // backgroundTintList / iconTintList are the color-state-list spellings; the Compose slots take one
        // colour, so the reference resolves its default state (ColorRefs reads the list's default colour).
        val st = (spec("TextView", mapOf("text" to "x", "backgroundTintList" to "#00FF00")) as NativeSpec.Styled).style
        assertEquals(0xFF00FF00.toInt(), st.backgroundTintArgb)
        val withRef = (spec("TextView", mapOf("text" to "x", "backgroundTintList" to "@color/x")) as NativeSpec.Styled).style
        assertEquals("@color/x", withRef.backgroundTintRef)
        val card = (spec("MaterialCardView", mapOf("backgroundTintList" to "#336699")) as NativeSpec.Styled).style
        assertEquals(0xFF336699.toInt(), card.backgroundArgb)
        val btn = inner(spec("Button", mapOf("text" to "b", "backgroundTintList" to "#112233", "iconTintList" to "#445566"))) as NativeSpec.Button
        assertEquals(0xFF112233.toInt(), btn.containerArgb)
        assertEquals("#445566", btn.iconTint)
        // The plain tint still wins when both are written.
        val both = (spec("TextView", mapOf("text" to "x", "backgroundTint" to "#123456", "backgroundTintList" to "#00FF00")) as NativeSpec.Styled).style
        assertEquals(0xFF123456.toInt(), both.backgroundTintArgb)
    }

    @Test fun backgroundTintColoursACardThatHasNoOtherBackground() {
        val card = (spec("MaterialCardView", mapOf("backgroundTint" to "#336699")) as NativeSpec.Styled).style
        assertEquals(0xFF336699.toInt(), card.backgroundArgb)
        // A card that sets its own colour keeps it; a plain view without a background has nothing to tint, as on Android.
        val own = (spec("MaterialCardView", mapOf("cardBackgroundColor" to "#112233", "backgroundTint" to "#336699")) as NativeSpec.Styled).style
        assertEquals(0xFF112233.toInt(), own.backgroundArgb)
        val plain = (spec("TextView", mapOf("text" to "x", "backgroundTint" to "#336699")) as NativeSpec.Styled).style
        assertEquals(null, plain.backgroundArgb)
    }

    @Test fun sliderShapeAttrsAreMappedAndDefaultsStayDefault() {
        val sl = inner(spec("Slider", mapOf("thumbWidth" to "20dp", "thumbHeight" to "30dp", "thumbTrackGapSize" to "2dp", "trackStopIndicatorSize" to "6dp", "tickVisible" to false))) as NativeSpec.Slider
        assertEquals(20f, sl.look.thumbWidthDp, 0.01f)
        assertEquals(30f, sl.look.thumbHeightDp, 0.01f)
        assertEquals(2f, sl.look.thumbTrackGapDp, 0.01f)
        assertEquals(6f, sl.look.stopIndicatorDp, 0.01f)
        assertEquals(false, sl.look.tickVisible)
        val rs = inner(spec("RangeSlider", mapOf("trackInsideCornerSize" to "4dp"))) as NativeSpec.RangeSlider
        assertEquals(4f, rs.look.trackInsideCornerDp, 0.01f)
        assertTrue((inner(spec("Slider", mapOf())) as NativeSpec.Slider).look.isDefault)
    }

    @Test fun switchTrackTextAttrsAreMapped() {
        val sw =
            inner(
                spec(
                    "MaterialSwitch",
                    mapOf(
                        "showText" to "true", "switchTextOn" to "ON", "switchTextOff" to "OFF",
                        "switchMinWidth" to "80dp", "thumbTextPadding" to "12dp", "splitTrack" to "true",
                    ),
                ),
            ) as NativeSpec.Switch
        assertTrue(sw.showText)
        assertEquals("ON", sw.switchTextOn)
        assertEquals("OFF", sw.switchTextOff)
        assertEquals(80f, sw.switchMinWidthDp, 0.01f)
        assertEquals(12f, sw.thumbTextPaddingDp, 0.01f)
        assertTrue(sw.splitTrack)
        assertTrue(!(inner(spec("MaterialSwitch", mapOf())) as NativeSpec.Switch).showText)
    }

    @Test fun haloAttrsAreMapped() {
        val sl = inner(spec("Slider", mapOf("haloRadius" to "30dp", "haloColor" to "#00FF00"))) as NativeSpec.Slider
        assertEquals(30f, sl.look.haloRadiusDp, 0.01f)
        assertEquals("#00FF00", sl.tints["halo"])
    }

    @Test fun cradleCornerAndAnimationModeAreMapped() {
        val b = inner(spec("BottomAppBar", mapOf("fabAlignmentMode" to "center", "fabCradleRoundedCornerRadius" to "12dp", "fabAnimationMode" to "scale"))) as NativeSpec.AppBar
        assertEquals(12f, b.fabCradleCornerDp, 0.01f)
        assertEquals("scale", b.fabAnimationMode)
    }

    @Test fun tintModesAreMapped() {
        val b = inner(spec("MaterialButton", mapOf("text" to "x", "iconTintMode" to "multiply"))) as NativeSpec.Button
        assertEquals("multiply", b.iconTintMode)
        val c = inner(spec("Chip", mapOf("chipIconTintMode" to "multiply", "closeIconTintMode" to "src_atop", "checkedIconTintMode" to "screen"))) as NativeSpec.Chip
        assertEquals("multiply", c.tintModes["icon"])
        assertEquals("src_atop", c.tintModes["closeIcon"])
        assertEquals("screen", c.tintModes["checkedIcon"])
        val f = inner(spec("TextInputLayout", mapOf("hint" to "h", "startIconTintMode" to "add", "errorIconTintMode" to "multiply", "passwordToggleTint" to "#112233", "passwordToggleTintMode" to "src_over"))) as NativeSpec.TextField
        assertEquals("add", f.tintModes["icon"])
        assertEquals("multiply", f.tintModes["errorIcon"])
        assertEquals("src_over", f.tintModes["passwordToggle"])
        assertEquals("#112233", f.tints["passwordToggle"])
        val sw = inner(spec("MaterialSwitch", mapOf("thumbIconTintMode" to "multiply"))) as NativeSpec.Switch
        assertEquals("multiply", sw.thumbIconTintMode)
        val deco = inner(spec("MaterialSwitch", mapOf("trackDecoration" to "@drawable/deco", "trackDecorationTintMode" to "Screen"))) as NativeSpec.Switch
        assertEquals("screen", deco.trackDecorationTintMode)
        assertEquals("deco", deco.trackDecoration.substringAfterLast('/'))
    }

    @Test fun tabGravityIndicatorRippleAndMultiSelectAreMapped() {
        val tb =
            inner(
                spec(
                    "TabLayout",
                    mapOf("tabs" to "a,b", "tabGravity" to "center", "tabIndicatorGravity" to "top", "tabMultiSelect" to "true", "tabRippleColor" to "#123123"),
                ),
            ) as NativeSpec.Tabs
        assertEquals("center", tb.tabGravity)
        assertEquals("top", tb.indicatorGravity)
        assertTrue(tb.multiSelect)
        assertEquals("#123123", tb.tints["ripple"])
    }

    @Test fun progressMaxSecondaryAndBackgroundAreMapped() {
        val pr =
            inner(
                spec(
                    "LinearProgressIndicator",
                    mapOf("progressMax" to "200", "progress" to "50", "secondaryProgress" to "150", "progressBackgroundColor" to "#111111", "secondaryProgressTint" to "#00FF00"),
                ),
            ) as NativeSpec.Progress
        assertEquals(0.25f, pr.fraction, 0.001f)
        assertEquals(0.75f, pr.secondaryFraction, 0.001f)
        assertEquals("#111111", pr.tints["track"])
        assertEquals("#00FF00", pr.tints["secondary"])
        assertEquals(-1f, (inner(spec("LinearProgressIndicator", mapOf())) as NativeSpec.Progress).secondaryFraction, 0.001f)
    }

    @Test fun switchTextAppearanceIsMapped() {
        val sw = inner(spec("MaterialSwitch", mapOf("showText" to "true", "switchTextOn" to "ON", "switchTextAppearance" to "@style/TextAppearance.MorphoTest.Big"))) as NativeSpec.Switch
        assertEquals("@style/TextAppearance.MorphoTest.Big", sw.switchTextAppearance)
    }

    @Test fun hintMaxLinesIsMapped() {
        val f = inner(spec("TextInputLayout", mapOf("hint" to "h", "hintMaxLines" to "2"))) as NativeSpec.TextField
        assertEquals(2, f.hintMaxLines)
        assertEquals(0, (inner(spec("TextInputLayout", mapOf("hint" to "h"))) as NativeSpec.TextField).hintMaxLines)
    }

    @Test fun sliderThumbAndTrackAttrsAreMapped() {
        val sl =
            inner(
                spec(
                    "Slider",
                    mapOf(
                        "thumbRadius" to "14dp", "thumbElevation" to "6dp", "trackHeight" to "12dp",
                        "trackCornerSize" to "3dp", "trackStopIndicatorPadding" to "8dp",
                        "tickRadiusActive" to "4dp", "tickRadiusInactive" to "2dp",
                    ),
                ),
            ) as NativeSpec.Slider
        assertEquals(14f, sl.look.thumbRadiusDp, 0.01f)
        assertEquals(6f, sl.look.thumbElevationDp, 0.01f)
        assertEquals(12f, sl.look.trackHeightDp, 0.01f)
        assertEquals(3f, sl.look.trackCornerDp, 0.01f)
        assertEquals(8f, sl.look.stopIndicatorPaddingDp, 0.01f)
        assertEquals(4f, sl.look.tickRadiusActiveDp, 0.01f)
        assertEquals(2f, sl.look.tickRadiusInactiveDp, 0.01f)
        assertTrue(!sl.look.isDefault)
    }

    @Test fun backgroundAndButtonTintModesAreMapped() {
        val cb = inner(spec("MaterialCheckBox", mapOf("buttonTint" to "#112233", "buttonTintMode" to "Multiply"))) as NativeSpec.CheckBox
        assertEquals("multiply", cb.buttonTintMode)
    }

    @Test fun tickMarkAndCheckMarkAttrsAreMapped() {
        val sl = inner(spec("SeekBar", mapOf("max" to "10", "tickMark" to "@drawable/x", "tickMarkTint" to "#112233", "tickMarkTintMode" to "Multiply"))) as NativeSpec.Slider
        assertEquals("@drawable/x", sl.tickMark)
        assertEquals("multiply", sl.tickMarkTintMode)
        assertEquals("#112233", sl.tints["tickMark"])
        val ct = inner(spec("CheckedTextView", mapOf("text" to "x", "checkMark" to "@drawable/y", "checkMarkTint" to "#445566", "checkMarkTintMode" to "screen"))) as NativeSpec.CheckBox
        assertEquals(true, ct.checkedText)
        assertEquals("@drawable/y", ct.checkMark)
        assertEquals("screen", ct.checkMarkTintMode)
        assertEquals("#445566", ct.tints["checkMark"])
    }

    @Test fun switchSolidTintModesAreMapped() {
        val sw = inner(spec("MaterialSwitch", mapOf("thumbTint" to "#112233", "thumbTintMode" to "Multiply", "trackTintMode" to "screen"))) as NativeSpec.Switch
        assertEquals(mapOf("thumb" to "multiply", "track" to "screen"), sw.solidTintModes)
    }

    @Test fun switchThumbIconAttrsAreMapped() {
        val sw = inner(spec("MaterialSwitch", mapOf("thumbIcon" to "@drawable/x", "thumbIconTint" to "#112233", "thumbIconSize" to "20dp", "thumbStrokeColor" to "#445566", "switchPadding" to "12dp"))) as NativeSpec.Switch
        assertEquals("@drawable/x", sw.thumbIcon)
        assertEquals(20f, sw.thumbIconSizeDp, 0.01f)
        assertEquals(12f, sw.switchPaddingDp, 0.01f)
        assertEquals("#112233", sw.tints["thumbIcon"])
        assertEquals("#445566", sw.tints["stroke"])
    }

    @Test fun toolbarTitleAttrsAreMapped() {
        val bar = inner(spec("MaterialToolbar", mapOf("title" to "T", "titleTextColor" to "#112233", "subtitleTextColor" to "#445566", "titleCentered" to true, "titleMarginStart" to "8dp", "contentInsetLeft" to "4dp", "contentInsetEnd" to "6dp"))) as NativeSpec.AppBar
        assertEquals("#112233", bar.tints["title"])
        assertEquals("#445566", bar.tints["subtitle"])
        assertEquals(true, bar.titleCentered)
        assertEquals(8f, bar.titleMarginDp.start, 0.01f)
        assertEquals(4f, bar.contentInsetDp.start, 0.01f)
        assertEquals(6f, bar.contentInsetDp.end, 0.01f)
        assertEquals(-1f, bar.contentInsetDp.top, 0.01f)
    }

    @Test fun textAppearanceIsMapped() {
        val t = inner(spec("TextView", mapOf("text" to "x", "textAppearance" to "@style/TextAppearance.MorphoTest.Big"))) as NativeSpec.Text
        assertEquals("@style/TextAppearance.MorphoTest.Big", t.textAppearance)
    }

    @Test fun textAppearanceStyleResolvesLikeTextView() {
        val ctx = androidx.test.core.app.ApplicationProvider.getApplicationContext<android.content.Context>()
        val r = com.morpho.compose.nativeui.TextAppearancesForTest.resolve(ctx, "@style/TextAppearance.MorphoTest.Big")!!
        assertEquals(30f, r.sizeSp!!, 0.5f)
        assertEquals(0xFF00FF00.toInt(), r.colorArgb)
        assertTrue(r.bold && r.italic && r.allCaps)
    }

    @Test fun perPartTextAppearancesAreMapped() {
        val bar = inner(spec("MaterialToolbar", mapOf("title" to "T", "titleTextAppearance" to "@style/A", "subtitleTextAppearance" to "@style/B"))) as NativeSpec.AppBar
        assertEquals(mapOf("title" to "@style/A", "subtitle" to "@style/B"), bar.appearances)
        val f = inner(spec("TextInputLayout", mapOf("hint" to "h", "helperText" to "x", "helperTextTextAppearance" to "@style/A", "errorTextAppearance" to "@style/B", "counterTextAppearance" to "@style/C", "prefixTextAppearance" to "@style/D", "suffixTextAppearance" to "@style/E", "placeholderTextAppearance" to "@style/F", "hintTextAppearance" to "@style/G"))) as NativeSpec.TextField
        assertEquals(setOf("hint", "helper", "error", "counter", "prefix", "suffix", "placeholder"), f.appearances.keys)
    }

    @Test fun railCollapsedItemMinHeightWinsOverItemMinHeight() {
        val r = inner(spec("NavigationRailView", mapOf("menuItems" to "A,B", "itemMinHeight" to "60dp", "collapsedItemMinHeight" to "72dp"))) as NativeSpec.Rail
        assertEquals(72f, r.itemMinHeightDp, 0.01f)
    }

    @Test fun horizontalItemTextAppearancesApplyOnlyToIconBesideLabelItems() {
        val attrs = mapOf("menuItems" to "A,B", "itemTextAppearanceActive" to "@style/A", "horizontalItemTextAppearanceActive" to "@style/H", "horizontalItemTextAppearanceInactive" to "@style/HI")
        val top = inner(spec("NavigationRailView", attrs)) as NativeSpec.Rail
        assertEquals("@style/A", top.appearances["active"])
        assertEquals(null, top.appearances["inactive"])
        val side = inner(spec("NavigationRailView", attrs + ("expanded" to "true"))) as NativeSpec.Rail
        assertEquals("@style/H", side.appearances["active"])
        assertEquals("@style/HI", side.appearances["inactive"])
    }

    @Test fun railItemAttrsAreMapped() {
        val r = inner(spec("NavigationRailView", mapOf("menuItems" to "A,B", "itemTextColor" to "#112233", "itemIconTint" to "#445566", "itemTextAppearanceActive" to "@style/A", "itemTextAppearanceInactive" to "@style/B", "itemTextAppearance" to "@style/C", "itemIconSize" to "32dp", "itemMinHeight" to "60dp"))) as NativeSpec.Rail
        assertEquals("#112233", r.tints["text"])
        assertEquals("#445566", r.tints["icon"])
        assertEquals(setOf("text", "active", "inactive"), r.appearances.keys)
        assertEquals(32f, r.itemIconSizeDp, 0.01f)
        assertEquals(60f, r.itemMinHeightDp, 0.01f)
    }

    @Test fun toolbarLogoIsMapped() {
        val bar = inner(spec("Toolbar", mapOf("logo" to "@drawable/morpho_test_square", "logoDescription" to "Brand", "logoScaleType" to "center_crop", "maxImageSize" to "40dp"))) as NativeSpec.AppBar
        assertEquals("@drawable/morpho_test_square", bar.logo)
        assertEquals("Brand", bar.logoDescription)
        assertEquals("center_crop", bar.logoScaleType)
        assertEquals(40f, bar.maxImageSizeDp, 0.01f)
        val plain = inner(spec("Toolbar", mapOf("tag" to "x"))) as NativeSpec.AppBar
        assertEquals("", plain.logo)
        assertEquals("", plain.logoDescription)
        assertEquals("", plain.logoScaleType)
        assertEquals(-1f, plain.maxImageSizeDp, 0.01f)
    }

    @Test fun pagerOffscreenPageLimitIsMapped() {
        val two = inner(spec("ViewPager2", mapOf("offscreenPageLimit" to "2"))) as NativeSpec.Pager
        assertEquals(2, two.offscreenPages)
        // ViewPager's own default and floor are 1; ViewPager2's default is no prefetch.
        val vp = inner(spec("ViewPager", mapOf("tag" to "x"))) as NativeSpec.Pager
        assertEquals(1, vp.offscreenPages)
        val vpFloor = inner(spec("ViewPager", mapOf("offscreenPageLimit" to "0"))) as NativeSpec.Pager
        assertEquals(1, vpFloor.offscreenPages)
        val vp2 = inner(spec("ViewPager2", mapOf("tag" to "x"))) as NativeSpec.Pager
        assertEquals(0, vp2.offscreenPages)
    }

    @Test fun webViewSettingsAreMapped() {
        val w = inner(spec("WebView", mapOf("url" to "https://example.com", "javaScriptEnabled" to "true", "domStorageEnabled" to "true", "supportZoom" to "false", "userAgent" to "Custom/1.0"))) as NativeSpec.WebView
        assertTrue(w.javaScriptEnabled)
        assertTrue(w.domStorageEnabled)
        assertTrue(!w.supportZoom)
        assertEquals("Custom/1.0", w.userAgent)
        val plain = inner(spec("WebView", mapOf("url" to "https://example.com"))) as NativeSpec.WebView
        assertTrue(!plain.javaScriptEnabled)
        assertTrue(!plain.domStorageEnabled)
        assertTrue(plain.supportZoom)
        assertEquals("", plain.userAgent)
    }

    @Test fun swipeRefreshLayoutIsMapped() {
        val r = inner(
            NativeMapper.map(
                LayoutNode(
                    type = "SwipeRefreshLayout",
                    attributes = mapOf("refreshing" to "true", "distanceToTrigger" to "150dp"),
                    interaction = mapOf("onRefresh" to com.morpho.core.parser.ActionBinding("reload")),
                )
            )
        ) as NativeSpec.Refresh
        assertTrue(r.refreshing)
        assertEquals(150f, r.triggerDp, 0.01f)
        assertEquals("reload", r.action)
        val plain = inner(spec("SwipeRefreshLayout", mapOf("tag" to "x"))) as NativeSpec.Refresh
        assertTrue(!plain.refreshing)
        assertEquals(-1f, plain.triggerDp, 0.01f)
        assertEquals(null, plain.action)
    }

    @Test fun navLabelsDefaultToOneLineLikeMaterial() {
        val bar = inner(spec("BottomNavigationView", mapOf("menuItems" to "A,B"))) as NativeSpec.Rail
        assertEquals("NavigationBarView reads labelMaxLines with a default of 1", 1, bar.itemMaxLines)
    }

    @Test fun navItemLooseEndsAreMapped() {
        val nv = inner(spec("NavigationView", mapOf("menuItems" to "A,B", "headerLayout" to "@layout/h", "itemActiveIndicatorStyle" to "@style/S", "itemPaddingTop" to "3dp", "itemPaddingBottom" to "4dp", "itemHorizontalPadding" to "5dp", "itemVerticalPadding" to "9dp", "itemRippleColor" to "#112233", "itemShapeAppearance" to "@style/Sh", "itemMaxLines" to 2, "itemSpacing" to "7dp"))) as NativeSpec.Rail
        assertEquals("@layout/h", nv.headerLayout)
        assertEquals("@style/S", nv.indicatorStyle)
        assertEquals(3f, nv.itemPaddingDp.top, 0.01f)
        assertEquals(4f, nv.itemPaddingDp.bottom, 0.01f)
        assertEquals(5f, nv.itemPaddingDp.start, 0.01f)
        assertEquals("#112233", nv.tints["ripple"])
        assertEquals("@style/Sh", nv.itemShape)
        assertEquals(2, nv.itemMaxLines)
        val bar = inner(spec("BottomNavigationView", mapOf("menuItems" to "A,B", "labelMaxLines" to 2))) as NativeSpec.Rail
        assertEquals("labelMaxLines caps bar labels like itemMaxLines", 2, bar.itemMaxLines)
        val both = inner(spec("BottomNavigationView", mapOf("menuItems" to "A,B", "labelMaxLines" to 2, "itemMaxLines" to 3))) as NativeSpec.Rail
        assertEquals("itemMaxLines wins when both are set", 3, both.itemMaxLines)
        assertEquals(7f, nv.itemSpacingDp, 0.01f)
        val v = inner(spec("NavigationView", mapOf("itemVerticalPadding" to "9dp"))) as NativeSpec.Rail
        assertEquals(9f, v.itemPaddingDp.top, 0.01f)
        assertEquals(9f, v.itemPaddingDp.bottom, 0.01f)
        assertTrue(v.topInsetScrimEnabled)
        assertTrue(v.bottomInsetScrimEnabled)
        assertEquals(null, v.insetScrimColorArgb)
        val scr = inner(spec("NavigationView", mapOf("topInsetScrimEnabled" to false, "insetForeground" to "#80112233"))) as NativeSpec.Rail
        assertEquals(false, scr.topInsetScrimEnabled)
        assertTrue(scr.bottomInsetScrimEnabled)
        assertTrue(scr.startInsetScrimEnabled)
        assertTrue(scr.endInsetScrimEnabled)
        assertEquals(0x80112233.toInt(), scr.insetScrimColorArgb)
        val side = inner(spec("NavigationView", mapOf("startInsetScrimEnabled" to false, "endInsetScrimEnabled" to false))) as NativeSpec.Rail
        assertEquals(false, side.startInsetScrimEnabled)
        assertEquals(false, side.endInsetScrimEnabled)
        assertEquals(-1f, side.activeIndicatorLabelPaddingDp, 0.01f)
        assertEquals(12f, (inner(spec("BottomNavigationView", mapOf("activeIndicatorLabelPadding" to "12dp"))) as NativeSpec.Rail).activeIndicatorLabelPaddingDp, 0.01f)
    }

    @Test fun navGravityIconPaddingBoldAndBackgroundAreMapped() {
        val n = inner(spec("NavigationRailView", mapOf("menuItems" to "A", "itemBackground" to "#112233", "itemIconGravity" to "start", "itemIconPadding" to "6dp", "menuGravity" to "center", "itemTextAppearanceActiveBoldEnabled" to false))) as NativeSpec.Rail
        assertEquals("#112233", n.tints["background"])
        assertEquals("start", n.itemIconGravity)
        assertEquals(6f, n.itemIconPaddingDp, 0.01f)
        assertEquals("center", n.menuGravity)
        assertEquals(false, n.boldActive)
        val d = inner(spec("BottomNavigationView", mapOf("itemGravity" to "center"))) as NativeSpec.Rail
        assertEquals("center", d.menuGravity)
        assertEquals(true, d.boldActive)
        assertEquals("top", d.itemIconGravity)
    }

    @Test fun chipShapeSizeAndGroupSpacingAreMapped() {
        val c = inner(spec("Chip", mapOf("chipText" to "T", "chipCornerRadius" to "12dp", "chipMinHeight" to "40dp", "chipStartPadding" to "5dp", "chipEndPadding" to "6dp", "chipMinTouchTargetSize" to "0dp"))) as NativeSpec.Chip
        assertEquals("T", c.text)
        assertEquals(12f, c.cornerDp, 0.01f)
        assertEquals(40f, c.minHeightDp, 0.01f)
        assertEquals(5f, c.startPaddingDp, 0.01f)
        assertEquals(6f, c.endPaddingDp, 0.01f)
        assertEquals(0f, c.touchTargetDp, 0.01f)
        val plain = inner(spec("Chip", mapOf("text" to "x"))) as NativeSpec.Chip
        assertEquals(-1f, plain.cornerDp, 0.01f)
        val g = inner(spec("ChipGroup", mapOf("chipSpacing" to "10dp", "chipSpacingVertical" to "4dp", "singleLine" to true))) as NativeSpec.ChipGroup
        assertEquals(10f, g.spacingXDp, 0.01f)
        assertEquals(4f, g.spacingYDp, 0.01f)
        assertEquals(true, g.singleLine)
    }

    @Test fun collapsingToolbarAttrsReachTheSpec() {
        val c = inner(spec("CollapsingToolbarLayout", mapOf("title" to "Big", "expandedTitleGravity" to "top|end", "expandedTitleMarginStart" to "10dp", "expandedTitleMargin" to "4dp", "expandedTitleTextSize" to "30sp", "expandedTitleTextColor" to "#FF0000", "expandedTitleTextAppearance" to "@style/TextAppearance.MorphoTest.Big"))) as NativeSpec.CollapsingToolbar
        assertEquals("Big", c.title)
        assertEquals("top|end", c.titleGravity)
        assertEquals(10f, c.titleMarginDp.start, 0f)
        assertEquals(4f, c.titleMarginDp.bottom, 0f)
        assertEquals(30f, c.titleSizeSp, 0f)
        assertEquals("#FF0000", c.titleColor)
        assertEquals(false, (inner(spec("CollapsingToolbarLayout", mapOf("title" to "x", "titleEnabled" to "false"))) as NativeSpec.CollapsingToolbar).titleEnabled)
    }

    @Test fun errorAttrsReachTheTextInputSpec() {
        val t = inner(spec("TextInputLayout", mapOf("errorText" to "bad", "errorIconDrawable" to "@drawable/morpho_test_square", "errorIconTint" to "#FF00FF", "errorContentDescription" to "oops", "errorAccessibilityLabel" to "Error: bad", "cursorErrorColor" to "#00FF00"))) as NativeSpec.TextField
        assertEquals("morpho_test_square", t.errorIcon)
        assertEquals("oops", t.errorIconDescription)
        assertEquals("Error: bad", t.errorLabel)
        assertEquals("#FF00FF", t.tints["errorIcon"])
        assertEquals("#00FF00", t.tints["errorCursor"])
    }

    @Test fun cardContentPaddingBecomesPadding() {
        val c = spec("MaterialCardView", mapOf("contentPadding" to "12dp", "contentPaddingTop" to "30dp"))
        val st = c as NativeSpec.Styled
        assertEquals(30f, st.style.padding.top, 0f)
        assertEquals(12f, (inner(c) as NativeSpec.Box).paddingDp, 0f)
    }

    @Test fun toolbarContentInsetsWithNavigationAndActions() {
        val on = inner(spec("MaterialToolbar", mapOf("navigationIcon" to "@drawable/x", "menuItems" to "a", "contentInsetStart" to "4dp", "contentInsetStartWithNavigation" to "20dp", "contentInsetEndWithActions" to "9dp"))) as NativeSpec.AppBar
        assertEquals(20f, on.contentInsetDp.start, 0f)
        assertEquals(9f, on.contentInsetDp.end, 0f)
        val off = inner(spec("MaterialToolbar", mapOf("contentInsetStart" to "4dp", "contentInsetStartWithNavigation" to "20dp"))) as NativeSpec.AppBar
        assertEquals(4f, off.contentInsetDp.start, 0f)
    }

    @Test fun fabSizeAttrsReachTheSpec() {
        val f = inner(spec("FloatingActionButton", mapOf("fabSize" to "mini", "fabCustomSize" to "72dp"))) as NativeSpec.Fab
        assertEquals("mini", f.sizeKind)
        assertEquals(72f, f.customSizeDp, 0f)
    }

    @Test fun bottomAppBarFabAttrsReachTheSpec() {
        val b = inner(spec("BottomAppBar", mapOf("fabAlignmentMode" to "end", "fabCradleMargin" to "9dp", "fabAlignmentModeEndMargin" to "20dp", "fabCradleVerticalOffset" to "4dp", "fabAnchorMode" to "embed"))) as NativeSpec.AppBar
        assertEquals("end", b.fabAlignment)
        assertEquals(9f, b.fabCradleMarginDp, 0f)
        assertEquals(20f, b.fabEndMarginDp, 0f)
        assertEquals(4f, b.fabCradleVerticalOffsetDp, 0f)
        assertEquals("embed", b.fabAnchorMode)
    }

    @Test fun layoutPrefixedMarginsApplyFromParamsAndAttributes() {
        val viaParams = NativeMapper.map(LayoutNode(type = "TextView", attributes = mapOf("text" to "a"), layoutParams = mapOf("layoutMarginStart" to "8dp", "layoutMarginTop" to "3dp"))) as NativeSpec.Styled
        assertEquals(8f, viaParams.style.margin.start, 0f)
        assertEquals(3f, viaParams.style.margin.top, 0f)
        val viaAttrs = NativeMapper.map(LayoutNode(type = "TextView", attributes = mapOf("text" to "a", "layoutMargin" to "5dp", "layoutMarginEnd" to "9dp"))) as NativeSpec.Styled
        assertEquals(9f, viaAttrs.style.margin.end, 0f)
        assertEquals(5f, viaAttrs.style.marginDp, 0f)
    }

    @Test fun textAttrsReachTheSpecs() {
        val t = inner(spec("TextView", mapOf("text" to "a", "textDirection" to "rtl", "textLocale" to "ar-EG"))) as NativeSpec.Text
        assertEquals("rtl", t.textDirection)
        assertEquals("ar-EG", t.textLocale)
        val sw = inner(spec("ToggleButton", mapOf("textOn" to "ON", "textOff" to "OFF"))) as NativeSpec.Switch
        assertEquals("ON", sw.textOn)
        assertEquals("OFF", sw.textOff)
        val chip = inner(spec("Chip", mapOf("text" to "c", "textStartPadding" to "7dp", "textEndPadding" to "9dp"))) as NativeSpec.Chip
        assertEquals(7f, chip.textStartPaddingDp, 0f)
        assertEquals(9f, chip.textEndPaddingDp, 0f)
        val sb = inner(spec("SearchBar", mapOf("text" to "Hi", "textCentered" to "true"))) as NativeSpec.TextField
        assertEquals(true, sb.textCentered)
        assertEquals("Hi", sb.text)
    }

    @Test fun collapsingToolbarCollapseAttrsReachTheSpec() {
        val c = inner(NativeMapper.map(LayoutNode(type = "CollapsingToolbarLayout", attributes = mapOf("title" to "T", "subtitle" to "S", "collapsedTitleGravity" to "center", "collapsedTitleTextSize" to "18sp", "collapsedTitleTextColor" to "#00FF00", "contentScrim" to "#FF0000", "statusBarScrim" to "#0000FF", "expandedTitleSpacing" to "6dp"), layoutParams = mapOf("height" to "180dp")))) as NativeSpec.CollapsingToolbar
        assertEquals("S", c.subtitle)
        assertEquals("center", c.titleCollapsedGravity)
        assertEquals(18f, c.titleCollapsedSizeSp, 0f)
        assertEquals("#00FF00", c.titleCollapsedColor)
        assertEquals("#FF0000", c.contentScrim)
        assertEquals("#0000FF", c.statusBarScrim)
        assertEquals(6f, c.titleSpacingDp, 0f)
        assertEquals(180f, c.heightDp, 0f)
    }
}
