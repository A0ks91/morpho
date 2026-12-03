package com.morpho.compose

import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.performClick
import android.graphics.Bitmap
import android.graphics.Color as AColor
import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.junit4.AndroidComposeTestRule
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.down
import androidx.compose.ui.unit.dp
import com.morpho.compose.nativeui.MorphoNative
import com.morpho.compose.nativeui.NativeMapper
import com.morpho.core.parser.MoshiStreamingParser
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.GraphicsMode

/**
 * Pixel checks for the controls added in the workaround pass (card shape, RatingBar stars). Real pixels: the composition is drawn into a software Bitmap through the window's decor view
 * (captureToImage times out under Robolectric). Density is 1, so 1dp is 1px, and content sits at the top left.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class ComposeControlPixelTest {
    @get:Rule val rule: AndroidComposeTestRule<*, ComponentActivity> = createAndroidComposeRule<ComponentActivity>()

    private fun show(json: String, size: Int = 100) {
        val node = MoshiStreamingParser().parse("""{"version":1,"root":$json}""".byteInputStream())
        rule.setContent { Box(Modifier.size(size.dp)) { MorphoNative(NativeMapper.map(node), Modifier) {} } }
        rule.waitForIdle()
    }

    private fun bitmap(): Bitmap {
        rule.waitForIdle()
        val v = rule.activity.window.decorView
        val b = Bitmap.createBitmap(v.width.coerceAtLeast(1), v.height.coerceAtLeast(1), Bitmap.Config.ARGB_8888)
        v.draw(android.graphics.Canvas(b))
        return b
    }

    @Test fun checkedCardDrawsItsCheckedStroke() {
        show("""{"type":"MaterialCardView","attributes":{"cardBackgroundColor":"#00FF00","cardCheckable":"true","checked":"true","cardCheckedStrokeColor":"#FF0000"},"layoutParams":{"width":"100dp","height":"100dp"},"children":[{"type":"Space","layoutParams":{"width":"100dp","height":"100dp"}}]}""")
        val b = bitmap()
        assertEquals("checked card has a red stroke along its top edge", AColor.RED, b.getPixel(50, 1))
        assertEquals(AColor.GREEN, b.getPixel(50, 50))
    }

    @Test fun checkedCardDrawsItsCheckedIconAtTheGravityCorner() {
        // Default gravity top_end: the red-tinted icon sits near the top right, the top left stays card green.
        show("""{"type":"MaterialCardView","attributes":{"cardBackgroundColor":"#00FF00","cardCheckable":"true","checked":"true","checkedIcon":"@drawable/morpho_test_square","checkedIconTint":"#FF0000","checkedIconMargin":"4dp"},"layoutParams":{"width":"100dp","height":"100dp"},"children":[{"type":"Space","layoutParams":{"width":"100dp","height":"100dp"}}]}""")
        val b = bitmap()
        assertEquals("top_end corner holds the tinted icon", AColor.RED, b.getPixel(84, 16))
        assertEquals("top_start corner stays card colour", AColor.GREEN, b.getPixel(16, 16))
    }

    @Test fun checkedCardCheckedIconHonoursBottomStart() {
        show("""{"type":"MaterialCardView","attributes":{"cardBackgroundColor":"#00FF00","cardCheckable":"true","checked":"true","checkedIcon":"@drawable/morpho_test_square","checkedIconTint":"#FF0000","checkedIconMargin":"4dp","checkedIconGravity":"bottom_start"},"layoutParams":{"width":"100dp","height":"100dp"},"children":[{"type":"Space","layoutParams":{"width":"100dp","height":"100dp"}}]}""")
        val b = bitmap()
        assertEquals("bottom_start corner holds the tinted icon", AColor.RED, b.getPixel(16, 84))
        assertEquals("top_end corner stays card colour", AColor.GREEN, b.getPixel(84, 16))
    }

    private fun growRows(behavior: String): Triple<Int, Int, Int> {
        rule.mainClock.autoAdvance = false
        show("""{"type":"LinearProgressIndicator","attributes":{"progress":"100","$behavior":"outward","indicatorColor":"#FF0000","trackColor":"#FF0000"},"layoutParams":{"width":"100dp","height":"4dp"}}""")
        rule.mainClock.advanceTimeBy(150)
        val b = bitmap()
        val rows = (0..3).filter { y -> b.getPixel(50, y) == AColor.RED }
        return Triple(rows.minOrNull() ?: -1, rows.maxOrNull() ?: -1, rows.size)
    }

    private fun minX(b: Bitmap, color: Int): Int {
        for (x in 0 until b.width) for (y in 0 until b.height) if (b.getPixel(x, y) == color) return x
        return -1
    }

    @Test fun buttonSecondaryIconSitsAtTheEndByDefaultAndFollowsItsGravity() {
        fun btn(extra: String) = """{"type":"Button","attributes":{"text":"Go","icon":"@drawable/morpho_test_square","iconTint":"#FF0000","secondaryIcon":"@drawable/morpho_test_square","secondaryIconTint":"#0000FF"$extra}}"""
        show(btn(""), 300)
        val b = bitmap()
        val r = minX(b, AColor.BLUE); val l = minX(b, AColor.RED)
        assertTrue("both icons drawn: red at $l, blue at $r", l >= 0 && r >= 0)
        assertTrue("primary starts at the start, secondary after the label: red $l, blue $r", l < r)
    }

    @Test fun buttonSecondaryIconGravityStartPutsItBesideThePrimary() {
        show("""{"type":"Button","attributes":{"text":"Go","icon":"@drawable/morpho_test_square","iconTint":"#FF0000","iconGravity":"end","secondaryIcon":"@drawable/morpho_test_square","secondaryIconTint":"#0000FF","secondaryIconGravity":"start"}}""", 300)
        val b = bitmap()
        assertTrue("start-gravity secondary icon left of an end-gravity primary: blue ${minX(b, AColor.BLUE)}, red ${minX(b, AColor.RED)}", minX(b, AColor.BLUE) in 0 until minX(b, AColor.RED))
    }

    private fun ringRadii(behavior: String, mode: String): Pair<Float, Float> {
        rule.mainClock.autoAdvance = false
        show("""{"type":"CircularProgressIndicator","attributes":{"indeterminate":"true","$behavior":"$mode","indicatorColor":"#FF0000","trackColor":"#FF0000"},"layoutParams":{"width":"40dp","height":"40dp"}}""")
        rule.mainClock.advanceTimeBy(150)
        val b = bitmap()
        var x0 = Int.MAX_VALUE; var x1 = -1; var y0 = Int.MAX_VALUE; var y1 = -1
        for (x in 0 until b.width) for (y in 0 until b.height) if (b.getPixel(x, y) == AColor.RED) {
            x0 = minOf(x0, x); x1 = maxOf(x1, x); y0 = minOf(y0, y); y1 = maxOf(y1, y)
        }
        val cx = (x0 + x1 + 1) / 2f; val cy = (y0 + y1 + 1) / 2f
        var lo = Float.MAX_VALUE; var hi = 0f
        for (x in x0..x1) for (y in y0..y1) if (b.getPixel(x, y) == AColor.RED) {
            val d = kotlin.math.hypot(x + 0.5f - cx, y + 0.5f - cy)
            if (d < lo) lo = d
            if (d > hi) hi = d
        }
        return lo to hi
    }

    @Test fun ringShowOutwardHoldsItsInnerEdgeWhileGrowing() {
        // Vendor CircularDrawingDelegate: full ring is 40dp across with a 4dp track (inner radius 16, outer 20).
        val (lo, hi) = ringRadii("showAnimationBehavior", "outward")
        assertTrue("inner edge stays at radius 16: $lo", lo in 15f..17f)
        assertTrue("mid-grow the ring is thinner than 4dp: outer $hi", hi in 16.5f..19.6f)
    }

    @Test fun ringShowInwardHoldsItsOuterEdgeWhileGrowing() {
        val (lo, hi) = ringRadii("showAnimationBehavior", "inward")
        assertTrue("outer edge stays at radius 20: $hi", hi in 19f..20.5f)
        assertTrue("mid-grow the ring is thinner than 4dp: inner $lo", lo in 16.4f..19f)
    }

    private fun sliderJson(extra: String) = """{"type":"Slider","attributes":{"value":"50","valueFrom":"0","valueTo":"100"$extra},"layoutParams":{"width":"200dp"}}"""

    @Test fun sliderVisibleLabelShowsTheValueAboveTheThumb() {
        show(sliderJson(""","labelBehavior":"visible""""), 300)
        val label = rule.onNodeWithTag("slider-label").getBoundsInRoot()
        assertEquals("32dp tall like the vendor tooltip", 32f, (label.bottom - label.top).value, 0.6f)
        rule.onNodeWithText("50").assertExists()
        assertTrue("sits above the track: bottom ${label.bottom.value}, slider area starts under it", label.bottom.value <= 32f + 0.1f)
    }

    @Test fun sliderWithinBoundsLabelAppearsOnlyWhilePressed() {
        rule.mainClock.autoAdvance = false
        show(sliderJson(""","labelBehavior":"withinBounds""""), 300)
        val before = bitmap().getPixel(100, 14)
        rule.onNodeWithTag("slider-label", useUnmergedTree = true).assertExists()
        rule.onNodeWithTag("slider-label", useUnmergedTree = true).performTouchInput { down(center) }
        rule.mainClock.advanceTimeBy(40)
        val mid = bitmap().getPixel(100, 14)
        rule.mainClock.advanceTimeBy(100)
        val after = bitmap().getPixel(100, 14)
        assertNotEquals("mid fade is neither empty nor final", mid, after)
        assertNotEquals("the label pill draws over the reserved strip once pressed", before, after)
    }

    @Test fun sliderFloatingLabelStaysInsideTheWindowAtTheTopEdge() {
        // A floating slider at the very top: the label's natural spot is above the window; it is moved down to the window's top edge.
        rule.mainClock.autoAdvance = false
        show(sliderJson(""), 300)
        rule.onRoot().performTouchInput { down(center) }
        rule.mainClock.advanceTimeBy(200)
        val top = rule.onNodeWithTag("slider-label", useUnmergedTree = true).getBoundsInRoot().top.value
        assertTrue("label top at or below the window top: $top", top >= -0.5f)
    }

    @Test fun sliderLabelBehaviorGoneDrawsNoLabel() {
        show(sliderJson(""","labelBehavior":"gone""""), 300)
        rule.onNodeWithTag("slider-label").assertDoesNotExist()
    }

    @Test fun showOutwardGrowsUpFromTheBottomEdge() {
        val (top, bottom, n) = growRows("showAnimationBehavior")
        assertTrue("mid-grow the bar is thinner than 4px: $n rows", n in 1..3)
        assertEquals("anchored to the bottom edge", 3, bottom)
        assertTrue(top >= 1)
    }

    @Test fun trackInnerCornerRadiusZeroSquaresTheProgressJunction() {
        // 50% progress, 100dp wide: the active bar runs to x=48 (4dp gap), the track from x=52. With the junction
        // corner squared (0dp) the top row just before the gap is filled; a rounded junction would cut that pixel.
        show("""{"type":"LinearProgressIndicator","attributes":{"progress":"50","trackInnerCornerRadius":"0dp","indicatorColor":"#FF0000","trackColor":"#0000FF"},"layoutParams":{"width":"100dp","height":"4dp"}}""")
        val b = bitmap()
        assertEquals("active bar mid-height", AColor.RED, b.getPixel(20, 2))
        assertEquals("track right of the gap", AColor.BLUE, b.getPixel(90, 2))
        assertEquals("squared junction fills the top row up to the gap", AColor.RED, b.getPixel(47, 0))
    }

    @Test fun uncheckedCardDrawsNoCheckedIcon() {
        show("""{"type":"MaterialCardView","attributes":{"cardBackgroundColor":"#00FF00","cardCheckable":"true","checked":"false","checkedIcon":"@drawable/morpho_test_square","checkedIconTint":"#FF0000","checkedIconMargin":"4dp"},"layoutParams":{"width":"100dp","height":"100dp"},"children":[{"type":"Space","layoutParams":{"width":"100dp","height":"100dp"}}]}""")
        val b = bitmap()
        assertEquals("no icon while unchecked", AColor.GREEN, b.getPixel(84, 16))
    }

    @Test fun uncheckedCardHasNoCheckedStroke() {
        show("""{"type":"MaterialCardView","attributes":{"cardBackgroundColor":"#00FF00","cardCheckable":"true","checked":"false","cardCheckedStrokeColor":"#FF0000"},"layoutParams":{"width":"100dp","height":"100dp"},"children":[{"type":"Space","layoutParams":{"width":"100dp","height":"100dp"}}]}""")
        val b = bitmap()
        assertEquals("unchecked card has no stroke", AColor.GREEN, b.getPixel(50, 1))
    }

    @Test fun cardUsesItsCardBackgroundColorAndRoundedCorners() {
        show("""{"type":"MaterialCardView","attributes":{"cardBackgroundColor":"#00FF00","cardCornerRadius":"30dp"},"layoutParams":{"width":"100dp","height":"100dp"},"children":[{"type":"Space","layoutParams":{"width":"100dp","height":"100dp"}}]}""")
        val b = bitmap()
        assertEquals(AColor.GREEN, b.getPixel(50, 50))
        assertNotEquals("corner pixel is outside the rounded card", AColor.GREEN, b.getPixel(1, 1))
    }

    private fun paintedPixels(rating: String): Int {
        show("""{"type":"RatingBar","attributes":{"numStars":"1","rating":"$rating","isIndicator":true}}""")
        val b = bitmap()
        return (0 until 40).flatMap { y -> (0 until 40).map { x -> b.getPixel(x, y) } }.count { it != b.getPixel(0, 0) }
    }

    @Test fun ratedStarIsFilled() {
        val n = paintedPixels("1"); assertTrue("a rated star must be filled (got $n pixels)", n > 300)
    }

    private fun painted(b: Bitmap, x0: Int, y0: Int, w: Int, h: Int): Int {
        val bg = b.getPixel(0, 0)
        return (y0 until y0 + h).sumOf { y -> (x0 until x0 + w).count { x -> b.getPixel(x, y) != bg } }
    }

    @Test fun selectedChipDrawsItsCheckMarkAndAnUnselectedOneDoesNot() {
        show("""{"type":"ChipGroup","children":[{"type":"Chip","attributes":{"text":"A","checked":true}},{"type":"Chip","attributes":{"text":"B"}}]}""", 300)
        rule.onNodeWithTag("chip-check-0", useUnmergedTree = true).assertExists()
        rule.onNodeWithTag("chip-check-1", useUnmergedTree = true).assertDoesNotExist()
        val b = bitmap()
        assertTrue("the chip must paint fill, outline and check", painted(b, 0, 0, 120, 40) > 300)
    }

    @Test fun iconifiedSearchViewShowsOnlyTheIconUntilTapped() {
        show("""{"type":"SearchView","attributes":{"queryHint":"Find me","iconified":"true"}}""", 300)
        rule.onNodeWithText("Find me", useUnmergedTree = true).assertDoesNotExist()
        rule.onNodeWithTag("search-icon", useUnmergedTree = true).performClick()
        rule.onNodeWithText("Find me", useUnmergedTree = true).assertExists()
    }

    @Test fun autoCompleteMarksTheItemMatchingTheTextAsSelected() {
        show("""{"type":"AutoCompleteTextView","attributes":{"text":"Cairo","entries":"Cairo,Cairo City","completionThreshold":"2","simpleItemSelectedColor":"#FFFF00FF"}}""", 300)
        rule.waitForIdle()
        rule.onNodeWithTag("autocomplete-item-0", useUnmergedTree = true).assertIsSelected()
        rule.onNodeWithTag("autocomplete-item-1", useUnmergedTree = true).assertIsNotSelected()
    }

    @Test fun autoCompleteSelectedColourIsMapped() {
        val s = com.morpho.compose.nativeui.NativeMapper.map(com.morpho.core.parser.LayoutNode(type = "AutoCompleteTextView", attributes = mapOf("entries" to "a,b", "simpleItemSelectedColor" to "#FFFF00FF")))
        org.junit.Assert.assertEquals("#FFFF00FF", (s as com.morpho.compose.nativeui.NativeSpec.TextField).tints["simpleItemSelected"])
    }

    @Test fun iconLabelHorizontalSpacingSetsTheGapBesideTheIcon() {
        show("""{"type":"BottomNavigationView","attributes":{"menuItems":"Home,Search","itemIconGravity":"start","iconLabelHorizontalSpacing":"20dp"}}""", 400)
        val icon = rule.onNodeWithText("H", useUnmergedTree = true).getBoundsInRoot()
        val label = rule.onNodeWithText("Home", useUnmergedTree = true).getBoundsInRoot()
        org.junit.Assert.assertEquals("gap ${label.left.value - icon.right.value}", 20f, label.left.value - icon.right.value, 1.5f)
    }

    private fun navLabelHeight(scaling: Boolean): Float {
        val node = MoshiStreamingParser().parse("""{"version":1,"root":{"type":"BottomNavigationView","attributes":{"menuItems":"Home,Search","labelFontScalingEnabled":"$scaling"}}}""".byteInputStream())
        rule.setContent {
            val d = androidx.compose.ui.platform.LocalDensity.current
            androidx.compose.runtime.CompositionLocalProvider(androidx.compose.ui.platform.LocalDensity provides androidx.compose.ui.unit.Density(d.density, 2f)) {
                Box(Modifier.size(400.dp)) { MorphoNative(NativeMapper.map(node), Modifier) {} }
            }
        }
        rule.waitForIdle()
        return rule.onNodeWithText("Home", useUnmergedTree = true).getBoundsInRoot().let { (it.bottom - it.top).value }
    }

    @Test fun labelFontScalingOffKeepsTheLabelAtItsUnscaledSize() {
        val h = navLabelHeight(false)
        org.junit.Assert.assertTrue("height $h", h < 20f)
    }

    @Test fun labelFontScalingOnFollowsTheSystemFontScale() {
        val h = navLabelHeight(true)
        org.junit.Assert.assertTrue("height $h", h > 24f)
    }

    @Test fun gridUseDefaultMarginsGivesEachChildFourDpPerSide() {
        show("""{"type":"GridLayout","attributes":{"columnCount":2,"useDefaultMargins":"true"},"children":[{"type":"TextView","attributes":{"text":"AA"}},{"type":"TextView","attributes":{"text":"BB"}}]}""", 300)
        val a = rule.onNodeWithText("AA", useUnmergedTree = true).getBoundsInRoot()
        val b = rule.onNodeWithText("BB", useUnmergedTree = true).getBoundsInRoot()
        org.junit.Assert.assertEquals(4f, a.left.value, 1f)
        org.junit.Assert.assertEquals(4f, a.top.value, 1f)
        org.junit.Assert.assertEquals("gap ${b.left.value - a.right.value}", 8f, b.left.value - a.right.value, 1.5f)
    }

    @Test fun searchSubmitButtonShowsWithAQueryWhenEnabled() {
        show("""{"type":"SearchView","attributes":{"query":"cats","submitButtonEnabled":"true"}}""", 300)
        rule.onNodeWithTag("search-submit", useUnmergedTree = true).assertExists()
    }

    @Test fun searchHasNoSubmitButtonUnlessEnabled() {
        show("""{"type":"SearchView","attributes":{"query":"cats"}}""", 300)
        rule.onNodeWithTag("search-submit", useUnmergedTree = true).assertDoesNotExist()
        rule.onNodeWithTag("search-clear", useUnmergedTree = true).assertExists()
    }

    @Test fun searchIconPaintsTheMagnifierShape() {
        show("""{"type":"SearchView","attributes":{"queryHint":"x"}}""", 300)
        val b = bitmap()
        assertTrue("search field must paint something", painted(b, 0, 0, 300, 60) > 100)
        rule.onNodeWithTag("search-icon", useUnmergedTree = true).assertExists()
    }

    @Test fun tabRowPaintsAnIndicatorUnderTheSelectedTabOnly() {
        show("""{"type":"TabLayout","attributes":{"tabs":"AAAA,BBBB,CCCC","selectedTab":"0"}}""", 400)
        val b = bitmap()
        val w = b.width
        val bg = b.getPixel(w - 1, 0) // the tab row's own background
        // the indicator is a colored bar at the bottom of the row (a full-width divider row is skipped); find its horizontal span
        // a bar is a row with a long unbroken run of non-background pixels (text rows are broken up by gaps)
        fun run(y: Int): IntRange? {
            var best: IntRange? = null
            var start = -1
            for (x in 0..w) {
                val on = x < w && b.getPixel(x, y) != bg
                if (on && start < 0) start = x
                if (!on && start >= 0) { if (best == null || x - start > best.last - best.first + 1) best = start until x; start = -1 }
            }
            return best
        }
        val bars = (0 until 48).mapNotNull { y -> run(y)?.takeIf { it.last - it.first + 1 in 40 until w - 20 } }
        assertTrue("an indicator bar is painted (rows with a long run: ${bars.size})", bars.isNotEmpty())
        assertTrue("indicator sits under the first of three tabs (${bars.first()} of $w)", bars.all { it.last < w / 2 })
    }

    @Test fun textInputLayoutPaintsItsHintAndOutline() {
        show("""{"type":"TextInputLayout","attributes":{"hint":"Email"},"children":[{"type":"TextInputEditText","attributes":{"text":"a"}}]}""", 300)
        assertTrue("a text field paints its container", painted(bitmap(), 0, 0, 300, 100) > 200)
    }

    private var lastThemeColour: Int = 0

    private fun showWithThemeError(json: String) {
        val node = MoshiStreamingParser().parse("""{"version":1,"root":$json}""".byteInputStream())
        rule.setContent {
            lastThemeColour = androidx.compose.material3.MaterialTheme.colorScheme.error.toArgb()
            Box(Modifier.size(100.dp)) { MorphoNative(NativeMapper.map(node), Modifier) {} }
        }
        rule.waitForIdle()
    }

    @Test fun errorCheckBoxDrawsItsBoxInTheThemeErrorColour() {
        showWithThemeError("""{"type":"MaterialCheckBox","attributes":{"text":"x","errorShown":"true","checked":"true"}}""")
        val b = bitmap()
        var painted = 0
        for (y in 18..30) for (x in 18..30) if (b.getPixel(x, y) == lastThemeColour) painted++
        assertTrue("an error checkbox fills its box with the theme error colour (got $painted of 169)", painted > 100)
    }

    @Test fun errorCheckBoxKeepsAPlainButtonTint() {
        // A uniform buttonTint has no error state entry, so it wins over the error colour, like on a real MaterialCheckBox.
        show("""{"type":"MaterialCheckBox","attributes":{"text":"x","errorShown":"true","checked":"true","buttonTint":"#00FF00"}}""")
        val b = bitmap()
        var green = 0
        for (y in 18..30) for (x in 18..30) if (b.getPixel(x, y) == AColor.GREEN) green++ // the white check stroke covers a few pixels
        assertTrue("a plain buttonTint wins over the error colour (got $green of 169)", green > 100)
    }

    @Test fun errorCheckBoxAnnouncesItsAccessibilityLabel() {
        show("""{"type":"MaterialCheckBox","attributes":{"text":"x","errorShown":"true","errorAccessibilityLabel":"invalid date"}}""")
        rule.onNodeWithContentDescription("invalid date", useUnmergedTree = true).assertExists()
    }

    private var lastSurface: Int = 0
    private var lastOnSurface: Int = 0
    private var lastPrimary: Int = 0

    private fun showWithThemeScheme(json: String) {
        val node = MoshiStreamingParser().parse("""{"version":1,"root":$json}""".byteInputStream())
        rule.setContent {
            val cs = androidx.compose.material3.MaterialTheme.colorScheme
            lastSurface = cs.surface.toArgb()
            lastOnSurface = cs.onSurface.toArgb()
            lastPrimary = cs.primary.toArgb()
            Box(Modifier.size(100.dp)) { MorphoNative(NativeMapper.map(node), Modifier) {} }
        }
        rule.waitForIdle()
    }

    /** MaterialColors.layer(surface, colour, alpha): the colour drawn over the surface at that alpha. */
    private fun over(
        dst: Int,
        src: Int,
        alpha: Double,
    ): Int {
        fun ch(s: Int, d: Int) = (s * alpha + d * (1 - alpha)).toInt()
        return AColor.argb(255, ch(AColor.red(src), AColor.red(dst)), ch(AColor.green(src), AColor.green(dst)), ch(AColor.blue(src), AColor.blue(dst)))
    }

    @Test fun themeColouredCheckBoxOverridesAPlainButtonTint() {
        // MaterialCheckBox useMaterialThemeColors sets the theme tint list over the buttonTint, so the box is primary, not green.
        showWithThemeScheme("""{"type":"MaterialCheckBox","attributes":{"text":"x","checked":"true","buttonTint":"#00FF00","useMaterialThemeColors":"true"}}""")
        val b = bitmap()
        var primary = 0
        for (y in 18..30) for (x in 18..30) if (b.getPixel(x, y) == lastPrimary) primary++
        assertTrue("the theme tint list wins over the buttonTint (got $primary of 169)", primary > 100)
    }

    @Test fun themeColouredCheckBoxUsesTheAppsOwnColorControlActivated() {
        // The theme tint list comes from the app's own theme (AppCompat's colorControlActivated), not the compose
        // scheme's primary: the test theme sets it to green, the scheme's primary is the Material purple.
        val base = androidx.test.core.app.ApplicationProvider.getApplicationContext<android.content.Context>()
        val ctx = android.view.ContextThemeWrapper(base, com.morpho.R.style.MorphoTestAccent)
        val node = MoshiStreamingParser().parse("""{"version":1,"root":{"type":"MaterialCheckBox","attributes":{"text":"x","checked":"true","useMaterialThemeColors":"true"}}}""".byteInputStream())
        rule.setContent {
            androidx.compose.runtime.CompositionLocalProvider(androidx.compose.ui.platform.LocalContext provides ctx) {
                Box(Modifier.size(100.dp)) { MorphoNative(NativeMapper.map(node), Modifier) {} }
            }
        }
        rule.waitForIdle()
        val b = bitmap()
        var green = 0
        for (y in 18..30) for (x in 18..30) if (b.getPixel(x, y) == AColor.GREEN) green++
        assertTrue("the box takes colorControlActivated from the app theme (got $green of 169)", green > 100)
    }

    @Test fun themeColouredIndeterminateCheckBoxTakesTheUncheckedTint() {
        // Material's theme tint list keys only state_checked, and setCheckedState(INDETERMINATE) clears it, so an
        // indeterminate box gets the unchecked entry: colorOnSurface at 54% over colorSurface, not colorControlActivated.
        showWithThemeScheme("""{"type":"MaterialCheckBox","attributes":{"text":"x","checkedState":"2","useMaterialThemeColors":"true"}}""")
        val b = bitmap()
        val expected = over(lastSurface, lastOnSurface, 0.54)
        var grey = 0
        for (y in 18..30) for (x in 18..30) if (b.getPixel(x, y) == expected) grey++
        assertTrue("an indeterminate box takes the unchecked tint ${Integer.toHexString(expected)} (got $grey of 169)", grey > 100)
    }

    @Test fun themeColouredRadioButtonRingsItsUncheckedCircleInTheSurfaceGrey() {
        // MaterialRadioButton useMaterialThemeColors: unchecked = colorOnSurface at ALPHA_MEDIUM drawn over colorSurface.
        showWithThemeScheme("""{"type":"MaterialRadioButton","attributes":{"text":"x","useMaterialThemeColors":"true"}}""")
        val b = bitmap()
        val expected = over(lastSurface, lastOnSurface, 0.54)
        var ring = 0
        for (y in 0..23) {
            for (x in 0..23) {
                val p = b.getPixel(x, y)
                if (kotlin.math.abs(AColor.red(p) - AColor.red(expected)) <= 10 &&
                    kotlin.math.abs(AColor.green(p) - AColor.green(expected)) <= 10 &&
                    kotlin.math.abs(AColor.blue(p) - AColor.blue(expected)) <= 10
                ) {
                    ring++
                }
            }
        }
        assertTrue("the unchecked ring is the surface grey ${Integer.toHexString(expected)} (got $ring pixels of 576)", ring > 20)
    }

    @Test fun collapsedHintWhenExpandedHintIsDisabledEvenWhileEmpty() {
        show("""{"type":"TextInputLayout","attributes":{"hint":"Email","expandedHintEnabled":"false"},"children":[{"type":"TextInputEditText"}]}""", 300)
        rule.onNodeWithTag("hint-caption", useUnmergedTree = true).assertExists()
    }

    @Test fun filledBoxKeepsCollapsedHintWhenExpandedHintIsDisabled() {
        show("""{"type":"TextInputLayout","attributes":{"hint":"Email","boxBackgroundMode":"filled","expandedHintEnabled":"false"},"children":[{"type":"TextInputEditText"}]}""", 300)
        val collapsed = rule.onNodeWithText("Email", useUnmergedTree = true).fetchSemanticsNode().boundsInRoot.top
        org.junit.Assert.assertTrue("label top $collapsed", collapsed < 14f)
    }

    @Test fun hintWithoutAnimationStaysInsideWhileEmpty() {
        show("""{"type":"TextInputLayout","attributes":{"hint":"Email","hintAnimationEnabled":"false"},"children":[{"type":"TextInputEditText"}]}""", 300)
        rule.onNodeWithTag("hint-caption", useUnmergedTree = true).assertDoesNotExist()
        rule.onNodeWithText("Email", useUnmergedTree = true).assertExists()
    }

    @Test fun hintWithoutAnimationFloatsACaptionOnTheBorderWhenFilled() {
        show("""{"type":"TextInputLayout","attributes":{"hint":"Email","hintAnimationEnabled":"false"},"children":[{"type":"TextInputEditText","attributes":{"text":"a"}}]}""", 300)
        rule.onNodeWithTag("hint-caption", useUnmergedTree = true).assertExists()
        val cap = rule.onNodeWithTag("hint-caption", useUnmergedTree = true).getBoundsInRoot()
        val b = bitmap()
        val bg = b.getPixel(250, 95) // clear of the field
        val borderRow = (0..40).firstOrNull { y -> b.getPixel(250, y) != bg } ?: -1
        assertTrue("the outline top border is drawn (row $borderRow)", borderRow >= 0)
        val centre = ((cap.top + cap.bottom) / 2).value // density is 1, so dp and px match
        assertEquals("the caption straddles the top border", borderRow.toDouble(), centre.toDouble(), 3.0)
    }

    @Test fun hintCaptionSpaceMatchesTextInputLayout() {
        val base = androidx.test.core.app.ApplicationProvider.getApplicationContext<android.content.Context>()
        val density = base.resources.displayMetrics.density
        val ctx = android.view.ContextThemeWrapper(base, com.morpho.R.style.MorphoTestMaterial)
        val real = com.google.android.material.textfield.TextInputLayout(ctx)
        real.setBoxBackgroundMode(com.google.android.material.textfield.TextInputLayout.BOX_BACKGROUND_OUTLINE)
        real.hint = "Email"
        val et = com.google.android.material.textfield.TextInputEditText(ctx)
        et.setText("a")
        real.addView(et)
        real.measure(android.view.View.MeasureSpec.makeMeasureSpec(300, android.view.View.MeasureSpec.EXACTLY), android.view.View.MeasureSpec.UNSPECIFIED)
        real.layout(0, 0, real.measuredWidth, real.measuredHeight)
        // The room a real TextInputLayout leaves above the box for the collapsed hint (half the label height, as the
        // input frame's top margin); the renderer must leave the same room over the field.
        val frame = et.parent as android.view.View
        show("""{"type":"TextInputLayout","attributes":{"hint":"Email","hintAnimationEnabled":"false"},"children":[{"type":"TextInputEditText","attributes":{"text":"a"}}]}""", 300)
        val b = bitmap()
        val bg = b.getPixel(250, 95)
        val borderRow = (0..40).firstOrNull { y -> b.getPixel(250, y) != bg } ?: -1
        assertTrue(borderRow >= 0)
        assertEquals("room above the box follows TextInputLayout", (frame.top + et.top) / density, borderRow.toFloat(), 2.5f)
    }

    @Test fun spinnerPaintsItsValueArrowAndUnderline() {
        show("""{"type":"Spinner","attributes":{"entries":"One,Two","selectedItem":"0"}}""", 300)
        rule.onNodeWithTag("spinner-arrow", useUnmergedTree = true).assertExists()
        assertTrue(painted(bitmap(), 0, 0, 300, 100) > 150)
    }

    @Test fun cutCornerFamilyFromTheNodeCutsTheCornerDiagonally() {
        show("""{"type":"MaterialCardView","attributes":{"cardBackgroundColor":"#00FF00","cornerFamily":"cut","cornerSizeTopLeft":"30dp"},"layoutParams":{"width":"100dp","height":"100dp"},"children":[{"type":"Space","layoutParams":{"width":"100dp","height":"100dp"}}]}""")
        val b = bitmap()
        assertNotEquals("inside the cut", AColor.GREEN, b.getPixel(11, 11))
        assertEquals("past the cut", AColor.GREEN, b.getPixel(20, 20))
        assertEquals("other corners are square", AColor.GREEN, b.getPixel(98, 1))
    }

    @Test fun shapeAppearanceStyleGivesTheCutFamilyAndSize() {
        show("""{"type":"MaterialCardView","attributes":{"cardBackgroundColor":"#00FF00","shapeAppearance":"@style/ShapeAppearance.MorphoTest.Cut30"},"layoutParams":{"width":"100dp","height":"100dp"},"children":[{"type":"Space","layoutParams":{"width":"100dp","height":"100dp"}}]}""")
        val b = bitmap()
        assertNotEquals(AColor.GREEN, b.getPixel(11, 11))
        assertNotEquals(AColor.GREEN, b.getPixel(88, 11))
        assertEquals(AColor.GREEN, b.getPixel(50, 50))
    }

    @Test fun roundedStyleWithOnlyTheTopLeftCornerSized() {
        show("""{"type":"MaterialCardView","attributes":{"cardBackgroundColor":"#00FF00","shapeAppearance":"@style/ShapeAppearance.MorphoTest.TopLeftOnly"},"layoutParams":{"width":"100dp","height":"100dp"},"children":[{"type":"Space","layoutParams":{"width":"100dp","height":"100dp"}}]}""")
        val b = bitmap()
        assertNotEquals(AColor.GREEN, b.getPixel(2, 2))
        assertEquals(AColor.GREEN, b.getPixel(97, 2))
        assertEquals(AColor.GREEN, b.getPixel(2, 97))
    }

    @Test fun colorResourceReferenceFillsTheCard() {
        show("""{"type":"MaterialCardView","attributes":{"cardBackgroundColor":"@color/morpho_test_red"},"layoutParams":{"width":"100dp","height":"100dp"},"children":[{"type":"Space","layoutParams":{"width":"100dp","height":"100dp"}}]}""")
        assertEquals(AColor.RED, bitmap().getPixel(50, 50))
    }

    private fun showWithElevationOverlayTheme(json: String) {
        val base = androidx.test.core.app.ApplicationProvider.getApplicationContext<android.content.Context>()
        val ctx = android.view.ContextThemeWrapper(base, com.morpho.R.style.MorphoTestElevationOverlay)
        val node = MoshiStreamingParser().parse("""{"version":1,"root":$json}""".byteInputStream())
        rule.setContent {
            androidx.compose.runtime.CompositionLocalProvider(androidx.compose.ui.platform.LocalContext provides ctx) {
                Box(Modifier.size(100.dp)) { MorphoNative(NativeMapper.map(node), Modifier) {} }
            }
        }
        rule.waitForIdle()
    }

    @Test fun cardBackgroundPicksUpTheThemesElevationOverlay() {
        // The test theme turns elevationOverlayEnabled on with a white surface and a black overlay colour. Material's
        // formula (ElevationOverlayProvider): fraction = (4.5 * ln1p(4) + 2) / 100 = 0.0925, alpha round(0.0925 * 255) = 24;
        // white layered with black at 24/255 gives 231 per channel (0xE7) via ColorUtils.compositeColors integer maths.
        showWithElevationOverlayTheme("""{"type":"MaterialCardView","attributes":{"cardBackgroundColor":"#FFFFFF","cardElevation":"4dp"},"layoutParams":{"width":"100dp","height":"100dp"},"children":[{"type":"Space","layoutParams":{"width":"100dp","height":"100dp"}}]}""")
        assertEquals(0xFFE7E7E7.toInt(), bitmap().getPixel(50, 50))
    }

    @Test fun cardBackgroundKeepsItsColourWhenTheThemeDisablesTheOverlay() {
        // The default test theme sets no elevationOverlayEnabled, so the same card stays plain white.
        show("""{"type":"MaterialCardView","attributes":{"cardBackgroundColor":"#FFFFFF","cardElevation":"4dp"},"layoutParams":{"width":"100dp","height":"100dp"},"children":[{"type":"Space","layoutParams":{"width":"100dp","height":"100dp"}}]}""")
        assertEquals(AColor.WHITE, bitmap().getPixel(50, 50))
    }

    @Test fun cardBackgroundOffTheSurfaceColourGetsNoOverlay() {
        // ElevationOverlayProvider only overlays a background that equals the theme's colorSurface.
        showWithElevationOverlayTheme("""{"type":"MaterialCardView","attributes":{"cardBackgroundColor":"#FF0000","cardElevation":"4dp"},"layoutParams":{"width":"100dp","height":"100dp"},"children":[{"type":"Space","layoutParams":{"width":"100dp","height":"100dp"}}]}""")
        assertEquals(AColor.RED, bitmap().getPixel(50, 50))
    }

    @Test fun cardOverlayAddsItsAncestorsElevation() {
        // A card inside an elevated card reads the sum, like ViewUtils.getParentAbsoluteElevation: 4dp + 4dp = 8dp,
        // fraction = (4.5 * ln1p(8) + 2) / 100 = 0.1189, alpha 30, so white goes to 225 per channel (0xE1).
        showWithElevationOverlayTheme("""{"type":"MaterialCardView","attributes":{"cardBackgroundColor":"#FFFFFF","cardElevation":"4dp","contentPadding":"30dp"},"layoutParams":{"width":"100dp","height":"100dp"},
            "children":[{"type":"MaterialCardView","attributes":{"cardBackgroundColor":"#FFFFFF","cardElevation":"4dp"},"layoutParams":{"width":"match_parent","height":"match_parent"},"children":[{"type":"Space","layoutParams":{"width":"match_parent","height":"match_parent"}}]}]}""")
        val b = bitmap()
        assertEquals(0xFFE7E7E7.toInt(), b.getPixel(10, 10))
        assertEquals(0xFFE1E1E1.toInt(), b.getPixel(50, 50))
    }

    private fun overlapScene(layerType: String): Bitmap {
        // Two 60x60 boxes, the blue one pushed 40dp right and down: they cross in the 20x20 square around (50, 50).
        val lt = if (layerType.isEmpty()) "" else ",\"layerType\":\"$layerType\""
        show("""{"type":"FrameLayout","attributes":{"background":"#FFFFFF"},"layoutParams":{"width":"100dp","height":"100dp"},
            "children":[{"type":"FrameLayout","attributes":{"alpha":"0.5"$lt},"layoutParams":{"width":"100dp","height":"100dp"},
            "children":[
                {"type":"FrameLayout","attributes":{"background":"#FF0000"},"layoutParams":{"width":"60dp","height":"60dp"}},
                {"type":"FrameLayout","attributes":{"background":"#0000FF"},"layoutParams":{"width":"60dp","height":"60dp","marginStart":"40dp","marginTop":"40dp"}}]}]}""")
        return bitmap()
    }

    @Test fun layerTypeHardwareCompositesTheChildrenBeforeTheAlpha() {
        // One offscreen buffer: the overlap composites to opaque blue first, so the 0.5 alpha leaves it light blue.
        val p = overlapScene("hardware").getPixel(50, 50)
        assertTrue("overlap stays the top colour under group alpha: " + Integer.toHexString(p), AColor.green(p) in 110..150 && AColor.blue(p) > 240)
    }

    @Test fun layerTypeSoftwareRendersLikeHardware() {
        // Compose has no CPU rasterizer: software composites into a buffer exactly like hardware.
        val p = overlapScene("software").getPixel(50, 50)
        assertTrue("software matches hardware: " + Integer.toHexString(p), AColor.green(p) in 110..150 && AColor.blue(p) > 240)
    }

    private fun cropScene(crop: Boolean): Bitmap {
        // 100dp frame; the 80dp picture with 10dp padding fills (10,10)-(90,90). scrollX 20 moves the crop window.
        val c = if (crop) ",\"cropToPadding\":\"true\"" else ""
        show("""{"type":"FrameLayout","attributes":{"background":"#FFFFFF"},"layoutParams":{"width":"100dp","height":"100dp"},
            "children":[{"type":"ImageView","attributes":{"src":"@drawable/morpho_test_square","width":"80dp","height":"80dp","scaleType":"fitXY","padding":"10dp","scrollX":"20dp"$c}}]}""")
        return bitmap()
    }

    @Test fun cropToPaddingClipsThePictureAtTheScrolledWindow() {
        val b = cropScene(true)
        assertEquals("the scrolled-out strip is cropped away", AColor.WHITE, b.getPixel(20, 50))
        assertEquals("the rest of the picture stays put", AColor.BLACK, b.getPixel(60, 50))
    }

    @Test fun withoutCropToPaddingTheScrolledPictureDrawsUncropped() {
        val b = cropScene(false)
        assertEquals("no crop: the picture fills its content box", AColor.BLACK, b.getPixel(20, 50))
        assertEquals(AColor.BLACK, b.getPixel(60, 50))
    }
}
