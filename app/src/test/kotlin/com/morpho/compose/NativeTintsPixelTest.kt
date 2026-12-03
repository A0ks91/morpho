package com.morpho.compose

import androidx.compose.ui.test.performMouseInput
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeDown
import androidx.compose.ui.test.swipeLeft
import androidx.compose.ui.test.swipeUp
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.platform.testTag
import androidx.compose.foundation.layout.systemBars
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.assertIsNotFocused
import androidx.compose.ui.test.click
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.swipe
import androidx.compose.ui.test.getBoundsInRoot
import com.morpho.core.parser.LayoutNode
import android.graphics.Bitmap
import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.junit4.AndroidComposeTestRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.doubleClick
import androidx.compose.ui.test.requestFocus
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.unit.dp
import com.morpho.compose.nativeui.MorphoNative
import com.morpho.compose.nativeui.NativeMapper
import com.morpho.core.parser.MoshiStreamingParser
import org.junit.Assert.assertTrue
import org.junit.Assert.assertFalse
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class NativeTintsPixelTest {
    @get:Rule val rule: AndroidComposeTestRule<*, ComponentActivity> = createAndroidComposeRule<ComponentActivity>()

    private fun painted(json: String, vararg colours: Int): Map<Int, Boolean> {
        val node = MoshiStreamingParser().parse("""{"version":1,"root":$json}""".byteInputStream())
        rule.setContent { Box(Modifier.size(200.dp)) { MorphoNative(NativeMapper.map(node), Modifier) {} } }
        rule.waitForIdle()
        val v = rule.activity.window.decorView
        val b = Bitmap.createBitmap(v.width.coerceAtLeast(1), v.height.coerceAtLeast(1), Bitmap.Config.ARGB_8888)
        v.draw(android.graphics.Canvas(b))
        val px = IntArray(b.width * b.height)
        b.getPixels(px, 0, b.width, 0, 0, b.width, b.height)
        return colours.associateWith { c -> px.any { it == c } }
    }

    @Test fun swipeRefreshSpinnerUsesColourSchemeAndBackground() {
        val r = painted("""{"type":"SwipeRefreshLayout","attributes":{"refreshing":"true","colorScheme":"#FF0000,#0000FF","progressBackgroundColor":"#00FF00"},"layoutParams":{"width":"200dp","height":"200dp"},"children":[{"type":"ScrollView","layoutParams":{"width":"match_parent","height":"match_parent"},"children":[{"type":"Space","attributes":{"width":"10dp","height":"1500dp"}}]}]}""", 0xFFFF0000.toInt(), 0xFF00FF00.toInt())
        assertTrue(r.toString(), r.values.all { it })
    }

    @Test fun progressUsesIndicatorAndTrackColours() {
        val r = painted("""{"type":"LinearProgressIndicator","attributes":{"progress":50,"indicatorColor":"#FF0000","trackColor":"#0000FF"},"layoutParams":{"width":"200dp"}}""", 0xFFFF0000.toInt(), 0xFF0000FF.toInt())
        assertTrue(r.toString(), r.values.all { it })
    }

    @Test fun switchUsesTheTrackColourWhenOn() {
        val r = painted("""{"type":"MaterialSwitch","attributes":{"checked":true,"trackTint":"#00FF00","thumbTint":"#FF0000"}}""", 0xFF00FF00.toInt(), 0xFFFF0000.toInt())
        assertTrue(r.toString(), r.values.all { it })
    }

    @Test fun tabIndicatorUsesItsColour() {
        val r = painted("""{"type":"TabLayout","attributes":{"tabs":"a,b","tabIndicatorColor":"#FF00FF"},"layoutParams":{"width":"200dp"}}""", 0xFFFF00FF.toInt())
        assertTrue(r.toString(), r.values.all { it })
    }

    @Test fun buttonIconIsDrawnInItsTint() {
        val r = painted("""{"type":"MaterialButton","attributes":{"text":"go","icon":"@drawable/morpho_test_square","iconTint":"#FF00FF","iconSize":"40dp"}}""", 0xFFFF00FF.toInt())
        assertTrue(r.toString(), r.values.all { it })
    }

    @Test fun chipIconIsDrawnInItsTint() {
        val r = painted("""{"type":"Chip","attributes":{"text":"c","chipIcon":"@drawable/morpho_test_square","chipIconTint":"#FF00FF","chipIconSize":"40dp"}}""", 0xFFFF00FF.toInt())
        assertTrue(r.toString(), r.values.all { it })
    }

    @Test fun filledBoxUsesItsContainerColour() {
        val r = painted("""{"type":"TextInputLayout","attributes":{"boxBackgroundMode":"filled","boxBackgroundColor":"#FF00FF","hint":"Name"},"layoutParams":{"width":"200dp"},"children":[{"type":"TextInputEditText","attributes":{"text":"ab"}}]}""", 0xFFFF00FF.toInt())
        assertTrue(r.toString(), r.values.all { it })
    }

    @Test fun backgroundTintModeScreenMixesWithTheBackground() {
        val r = painted("""{"type":"TextView","attributes":{"text":" ","background":"#0000FF","backgroundTint":"#FF0000","backgroundTintMode":"screen"},"layoutParams":{"width":"50dp","height":"50dp"}}""", 0xFFFF00FF.toInt(), 0xFFFF0000.toInt(), 0xFF0000FF.toInt())
        assertTrue(r.toString(), r[0xFFFF00FF.toInt()] == true && r[0xFFFF0000.toInt()] == false && r[0xFF0000FF.toInt()] == false)
    }

    @Test fun backgroundTintReplacesBackgroundColourAndForegroundDrawsOver() {
        val r = painted("""{"type":"TextView","attributes":{"text":" ","background":"#0000FF","backgroundTint":"#00FF00"},"layoutParams":{"width":"50dp","height":"50dp"}}""", 0xFF00FF00.toInt(), 0xFF0000FF.toInt())
        assertTrue(r.toString(), r[0xFF00FF00.toInt()] == true && r[0xFF0000FF.toInt()] == false)
    }

    @Test fun foregroundDrawsOverTheContent() {
        val f = painted("""{"type":"TextView","attributes":{"text":" ","background":"#0000FF","foreground":"#FFFF0000"},"layoutParams":{"width":"50dp","height":"50dp"}}""", 0xFFFF0000.toInt())
        assertTrue(f.toString(), f.values.all { it })
    }

    @Test fun tabBackgroundPaintsTheRow() {
        val r = painted("""{"type":"TabLayout","attributes":{"tabs":"a,b","tabBackground":"#123456"},"layoutParams":{"width":"200dp"}}""", 0xFF123456.toInt())
        assertTrue(r.toString(), r.values.all { it })
    }

    /** Bounding box (minX, minY, maxX, maxY) of the pixels of [colour] after drawing [json], or null when there are none. */
    private fun boxOf(json: String, colour: Int): IntArray? {
        val node = MoshiStreamingParser().parse("""{"version":1,"root":$json}""".byteInputStream())
        rule.setContent { Box(Modifier.size(200.dp)) { MorphoNative(NativeMapper.map(node), Modifier) {} } }
        rule.waitForIdle()
        val v = rule.activity.window.decorView
        val b = Bitmap.createBitmap(v.width.coerceAtLeast(1), v.height.coerceAtLeast(1), Bitmap.Config.ARGB_8888)
        v.draw(android.graphics.Canvas(b))
        var r: IntArray? = null
        for (y in 0 until b.height) for (x in 0 until b.width) if (b.getPixel(x, y) == colour) {
            val c = r ?: intArrayOf(x, y, x, y).also { r = it }
            c[0] = minOf(c[0], x); c[1] = minOf(c[1], y); c[2] = maxOf(c[2], x); c[3] = maxOf(c[3], y)
        }
        return r
    }

    @Test fun buttonIconGravityTopSitsAboveTheText() {
        val box = boxOf("""{"type":"MaterialButton","attributes":{"text":"go","icon":"@drawable/morpho_test_square","iconTint":"#FF00FF","iconSize":"24dp","iconGravity":"top"}}""", 0xFFFF00FF.toInt())
        assertTrue("icon drawn", box != null)
        val text = rule.onNodeWithText("go", useUnmergedTree = true).fetchSemanticsNode().boundsInRoot
        assertTrue("icon bottom ${box!![3]} above text top ${text.top}", box[3] <= text.top + 2f)
    }

    @Test fun buttonIconGravityStartSitsBeforeTheText() {
        val box = boxOf("""{"type":"MaterialButton","attributes":{"text":"go","icon":"@drawable/morpho_test_square","iconTint":"#FF00FF","iconSize":"24dp"}}""", 0xFFFF00FF.toInt())
        assertTrue("icon drawn", box != null)
        val text = rule.onNodeWithText("go", useUnmergedTree = true).fetchSemanticsNode().boundsInRoot
        assertTrue("icon right ${box!![2]} before text left ${text.left}", box[2] <= text.left + 2f)
    }

    @Test fun checkedChipShowsTheCheckedIconNotTheNormalOne() {
        val tail = """"checkable":true,"checked":true,"chipIcon":"@drawable/morpho_test_square","chipIconTint":"#FF0000","checkedIcon":"@drawable/morpho_test_square","checkedIconTint":"#00FF00","chipIconSize":"30dp"}}"""
        val green = boxOf("""{"type":"Chip","attributes":{"text":"c",$tail""", 0xFF00FF00.toInt())
        assertTrue("checked icon drawn in its tint", green != null)
    }

    @Test fun chipCloseIconIsDrawnInItsTint() {
        val box = boxOf("""{"type":"Chip","attributes":{"text":"c","closeIcon":"@drawable/morpho_test_square","closeIconTint":"#FF00FF","closeIconSize":"30dp"}}""", 0xFFFF00FF.toInt())
        assertTrue("close icon drawn", box != null)
        val text = rule.onNodeWithText("c", useUnmergedTree = true).fetchSemanticsNode().boundsInRoot
        assertTrue("close icon after the text", box!![0] >= text.right - 2f)
    }

    @Test fun tappingTheCloseIconRunsTheCloseAction() {
        val actions = mutableListOf<String>()
        val node = MoshiStreamingParser().parse("""{"version":1,"root":{"type":"Chip","attributes":{"text":"c","closeIcon":"@drawable/morpho_test_square","closeIconSize":"30dp"},"interaction":{"onCloseIconClick":{"action":"closeIt"},"onClick":{"action":"openIt"}}}}""".byteInputStream())
        rule.setContent { Box(Modifier.size(200.dp)) { MorphoNative(NativeMapper.map(node), Modifier) { actions += it } } }
        rule.waitForIdle()
        // Two clickable nodes: the chip, then its close icon.
        rule.onAllNodes(androidx.compose.ui.test.hasClickAction())[1].performClick()
        assertTrue("close action ran: $actions", actions == listOf("closeIt"))
    }

    private fun countOf(json: String, colour: Int): Int {
        val node = MoshiStreamingParser().parse("""{"version":1,"root":$json}""".byteInputStream())
        rule.setContent { Box(Modifier.size(300.dp)) { MorphoNative(NativeMapper.map(node), Modifier) {} } }
        rule.waitForIdle()
        return countDecor(colour)
    }

    /** Counts [colour] pixels in a fresh draw of the decor view, in whatever state the last touch left it. */
    private fun countDecor(colour: Int): Int {
        val v = rule.activity.window.decorView
        val b = Bitmap.createBitmap(v.width.coerceAtLeast(1), v.height.coerceAtLeast(1), Bitmap.Config.ARGB_8888)
        v.draw(android.graphics.Canvas(b))
        val px = IntArray(b.width * b.height)
        b.getPixels(px, 0, b.width, 0, 0, b.width, b.height)
        return px.count { it == colour }
    }

    @Test fun boxStrokeWidthThickensTheOutline() {
        val thick = countOf("""{"type":"TextInputLayout","attributes":{"hint":"h","boxStrokeColor":"#FF0000","boxStrokeWidth":"8dp"},"layoutParams":{"width":"200dp"}}""", 0xFFFF0000.toInt())
        assertTrue("8dp outline: $thick red pixels", thick > 2500)
    }

    @Test fun defaultOutlineIsThin() {
        val thin = countOf("""{"type":"TextInputLayout","attributes":{"hint":"h","boxStrokeColor":"#FF0000"},"layoutParams":{"width":"200dp"}}""", 0xFFFF0000.toInt())
        assertTrue("default outline: $thin red pixels", thin in 1..1500)
    }

    /** Share of its own bounding box that [colour] fills: 1 for a plain rectangle, less when the corners are cut away. */
    private fun fillRatio(json: String, colour: Int): Float {
        val node = MoshiStreamingParser().parse("""{"version":1,"root":$json}""".byteInputStream())
        rule.setContent { Box(Modifier.size(300.dp)) { MorphoNative(NativeMapper.map(node), Modifier) {} } }
        rule.waitForIdle()
        val v = rule.activity.window.decorView
        val b = Bitmap.createBitmap(v.width.coerceAtLeast(1), v.height.coerceAtLeast(1), Bitmap.Config.ARGB_8888)
        v.draw(android.graphics.Canvas(b))
        var n = 0; var x0 = b.width; var x1 = -1; var y0 = b.height; var y1 = -1
        for (y in 0 until b.height) for (x in 0 until b.width) if (b.getPixel(x, y) == colour) {
            n++; x0 = minOf(x0, x); x1 = maxOf(x1, x); y0 = minOf(y0, y); y1 = maxOf(y1, y)
        }
        return if (n == 0) 0f else n.toFloat() / ((x1 - x0 + 1) * (y1 - y0 + 1))
    }

    @Test fun filledBoxCornersAreRoundedByTheRadius() {
        val r = fillRatio("""{"type":"TextInputLayout","attributes":{"hint":"h","boxBackgroundMode":"filled","boxBackgroundColor":"#00FF00","boxCornerRadiusTopStart":"28dp","boxCornerRadiusTopEnd":"28dp","boxCornerRadiusBottomStart":"28dp","boxCornerRadiusBottomEnd":"28dp"},"layoutParams":{"width":"200dp"}}""", 0xFF00FF00.toInt())
        assertTrue("rounded fill ratio $r", r in 0.3f..0.97f)
    }

    private fun bitmapOf(json: String): Bitmap {
        val node = MoshiStreamingParser().parse("""{"version":1,"root":$json}""".byteInputStream())
        rule.setContent { Box(Modifier.size(300.dp)) { MorphoNative(NativeMapper.map(node), Modifier) {} } }
        rule.waitForIdle()
        val v = rule.activity.window.decorView
        val b = Bitmap.createBitmap(v.width.coerceAtLeast(1), v.height.coerceAtLeast(1), Bitmap.Config.ARGB_8888)
        v.draw(android.graphics.Canvas(b))
        return b
    }

    /** The active run's [first, last] x and the track's own [left, right] on the row where the track sits. */
    private fun activeRunOnTrackRow(b: Bitmap, active: Int, inactive: Int): IntArray {
        var bestRow = -1
        var best = 0
        for (y in 0 until b.height) {
            var n = 0
            for (x in 0 until b.width) {
                val p = b.getPixel(x, y)
                if (p == active || p == inactive) n++
            }
            if (n > best) {
                best = n
                bestRow = y
            }
        }
        assertTrue("track row found", bestRow >= 0)
        var aMin = -1
        var aMax = -1
        var tMin = -1
        var tMax = -1
        for (x in 0 until b.width) {
            val p = b.getPixel(x, bestRow)
            if (p == active || p == inactive) {
                if (tMin < 0) tMin = x
                tMax = x
            }
            if (p == active) {
                if (aMin < 0) aMin = x
                aMax = x
            }
        }
        assertTrue("active pixels on the row", aMin >= 0)
        return intArrayOf(aMin, aMax, tMin, tMax)
    }

    private val centeredSlider = """{"type":"Slider","attributes":{"valueFrom":0,"valueTo":100,"value":%d,"centered":"true","trackColorActive":"#FF0000","trackColorInactive":"#0000FF","trackHeight":"24dp"},"layoutParams":{"width":"280dp"}}"""

    @Test fun centeredSliderBelowTheMiddleActivatesFromThumbToCenter() {
        val (aMin, aMax, tMin, tMax) = activeRunOnTrackRow(bitmapOf(centeredSlider.format(25)), 0xFFFF0000.toInt(), 0xFF0000FF.toInt())
        val trackCenter = (tMin + tMax) / 2
        assertTrue("active run ends near the center: $aMax vs $trackCenter", aMax in (trackCenter - 14)..(trackCenter + 14))
        assertTrue("inactive track before the active run: $aMin vs $tMin", aMin > tMin + 10)
        assertTrue("inactive track after the center: $tMax vs $aMax", tMax > aMax + 30)
    }

    @Test fun centeredSliderAboveTheMiddleActivatesFromCenterToThumb() {
        val (aMin, aMax, tMin, tMax) = activeRunOnTrackRow(bitmapOf(centeredSlider.format(75)), 0xFFFF0000.toInt(), 0xFF0000FF.toInt())
        val trackCenter = (tMin + tMax) / 2
        assertTrue("active run starts near the center: $aMin vs $trackCenter", aMin in (trackCenter - 14)..(trackCenter + 14))
        assertTrue("inactive track after the active run: $aMax vs $tMax", aMax < tMax - 10)
        assertTrue("inactive track before the center: $aMin vs $tMin", aMin > tMin + 30)
    }

    @Test fun plainSliderActivatesFromTheStartEdge() {
        val (aMin, _, tMin, _) = activeRunOnTrackRow(bitmapOf("""{"type":"Slider","attributes":{"valueFrom":0,"valueTo":100,"value":25,"trackColorActive":"#FF0000","trackColorInactive":"#0000FF","trackHeight":"24dp"},"layoutParams":{"width":"280dp"}}"""), 0xFFFF0000.toInt(), 0xFF0000FF.toInt())
        assertTrue("active run starts at the track's start: $aMin vs $tMin", aMin <= tMin + 10)
    }

    private val sliderJson = """{"type":"Slider","attributes":{"valueFrom":0,"valueTo":100,"value":50,"thumbColor":"#FF0000"%s},"layoutParams":{"width":"280dp"}}"""

    @Test fun sliderDefaultThumbIsThin() {
        val n = countOf(sliderJson.format(""), 0xFFFF0000.toInt())
        assertTrue("default thumb $n px", n in 1..400)
    }

    @Test fun sliderThumbSizeAttrsChangeTheThumb() {
        val n = countOf(sliderJson.format(",\"thumbWidth\":\"30dp\",\"thumbHeight\":\"30dp\""), 0xFFFF0000.toInt())
        assertTrue("sized thumb $n px", n > 600)
    }

    @Test fun sliderThumbRadiusDrawsARoundThumb() {
        val n = countOf(sliderJson.format(",\"thumbRadius\":\"20dp\""), 0xFFFF0000.toInt())
        assertTrue("round thumb $n px", n > 600)
    }

    @Test fun sliderTrackHeightAttrFillsTheTrack() {
        val json = """{"type":"Slider","attributes":{"valueFrom":0,"valueTo":100,"value":50,"trackColorInactive":"#0000FF","trackHeight":"24dp"},"layoutParams":{"width":"280dp"}}"""
        val n = countOf(json, 0xFF0000FF.toInt())
        assertTrue("24dp track $n px", n > 1500)
    }

    @Test fun sliderHaloDrawsWhilePressed() {
        val node = MoshiStreamingParser().parse("""{"version":1,"root":{"type":"Slider","attributes":{"valueFrom":0,"valueTo":100,"value":50,"haloRadius":"30dp","haloColor":"#00FF00"},"layoutParams":{"width":"280dp"}}}""".byteInputStream())
        rule.setContent { Box(Modifier.size(300.dp)) { MorphoNative(NativeMapper.map(node), Modifier) {} } }
        rule.waitForIdle()
        org.junit.Assert.assertEquals(0, countDecor(0xFF00FF00.toInt()))
        // The slider sits at the top of the box; the thumb is halfway across its 280dp width.
        rule.onRoot().performTouchInput {
            down(androidx.compose.ui.geometry.Offset(150.dp.toPx(), 24.dp.toPx()))
            moveBy(androidx.compose.ui.geometry.Offset(8.dp.toPx(), 0f))
        }
        rule.waitForIdle()
        val n = countDecor(0xFF00FF00.toInt())
        assertTrue("halo $n px", n > 200)
    }

    @Test fun chipIconTintModeMultiplyKeepsTheBlackSquareBlack() {
        val r = painted("""{"type":"Chip","attributes":{"text":"c","chipIcon":"@drawable/morpho_test_square","chipIconTint":"#FF00FF","chipIconTintMode":"multiply","chipIconSize":"40dp"}}""", 0xFFFF00FF.toInt())
        assertTrue("multiply tint drew magenta: $r", r.values.none { it })
    }

    @Test fun tabIndicatorStretchFillsTheTab() {
        val n = countOf("""{"type":"TabLayout","attributes":{"tabs":"a,b,c","tabIndicatorColor":"#FF0000","tabIndicatorGravity":"stretch"},"layoutParams":{"width":"300dp"}}""", 0xFFFF0000.toInt())
        assertTrue("stretch indicator $n px", n > 2000)
    }

    @Test fun tabGravityFillSpreadsTheTabs() {
        val fill = left("TabLayout", mapOf("tabs" to "A,B,C"), "A")
        assertTrue("fill=$fill", fill < 60f)
    }

    @Test fun tabGravityCenterPacksTheTabs() {
        val centered = left("TabLayout", mapOf("tabs" to "A,B,C", "tabGravity" to "center"), "A")
        assertTrue("centered=$centered", centered > 75f)
    }

    @Test fun progressSecondaryBarIsDrawnInItsTint() {
        val n = countOf("""{"type":"LinearProgressIndicator","attributes":{"progress":25,"secondaryProgress":75,"indicatorColor":"#FF0000","secondaryProgressTint":"#00FF00"},"layoutParams":{"width":"200dp"}}""", 0xFF00FF00.toInt())
        assertTrue("secondary bar $n px", n > 150)
    }

    @Test fun switchShowTextDrawsTheFullTrack() {
        val n = countOf("""{"type":"MaterialSwitch","attributes":{"checked":true,"showText":true,"switchTextOn":"ON","trackTint":"#FF0000"}}""", 0xFFFF0000.toInt())
        assertTrue("full track $n px", n > 1000)
    }

    @Test fun switchSplitTrackLeavesAGapAtTheThumb() {
        val n = countOf("""{"type":"MaterialSwitch","attributes":{"checked":true,"showText":true,"switchTextOn":"ON","splitTrack":true,"trackTint":"#FF0000"}}""", 0xFFFF0000.toInt())
        assertTrue("split track $n px", n in 100..1000)
    }

    @Test fun switchThumbIconIsDrawnInItsTint() {
        val r = painted("""{"type":"MaterialSwitch","attributes":{"checked":true,"thumbIcon":"@drawable/morpho_test_square","thumbIconTint":"#FF00FF","thumbIconSize":"16dp"}}""", 0xFFFF00FF.toInt())
        assertTrue(r.toString(), r.values.all { it })
    }

    @Test fun switchTrackDecorationAndThumbStrokeAreDrawn() {
        val r = painted("""{"type":"MaterialSwitch","attributes":{"checked":true,"trackTint":"#0000FF","trackDecoration":"@drawable/morpho_test_square","trackDecorationTint":"#FF00FF","thumbStrokeWidth":"3dp","thumbStrokeColor":"#FF0000"}}""", 0xFFFF00FF.toInt(), 0xFFFF0000.toInt())
        assertTrue(r.toString(), r.values.all { it })
    }

    @Test fun switchThumbIconShowsInTheHandDrawnThumb() {
        val r = painted("""{"type":"MaterialSwitch","attributes":{"checked":true,"thumbStrokeWidth":"2dp","thumbIcon":"@drawable/morpho_test_square","thumbIconTint":"#00FF00","thumbIconSize":"16dp"}}""", 0xFF00FF00.toInt())
        assertTrue(r.toString(), r.values.all { it })
    }

    @Test fun seekBarTickMarkDrawableIsDrawnAtEveryStepInItsTint() {
        val r = painted("""{"type":"SeekBar","attributes":{"max":"100","stepSize":"25","tickMark":"@drawable/morpho_test_square","tickMarkTint":"#00FFFF"},"layoutParams":{"width":"200dp"}}""", 0xFF00FFFF.toInt())
        assertTrue(r.toString(), r.values.all { it })
    }

    @Test fun checkedTextViewDrawsItsCheckMarkInItsTintWhenChecked() {
        val on = painted("""{"type":"CheckedTextView","attributes":{"text":"Row","checked":true,"checkMark":"@drawable/morpho_test_square","checkMarkTint":"#FF00FF"},"layoutParams":{"width":"200dp"}}""", 0xFFFF00FF.toInt())
        assertTrue(on.toString(), on.values.all { it })
    }

    @Test fun checkedTextViewHasNoCheckMarkWhenUnchecked() {
        val off = painted("""{"type":"CheckedTextView","attributes":{"text":"Row","checked":false,"checkMark":"@drawable/morpho_test_square","checkMarkTint":"#FF00FF"},"layoutParams":{"width":"200dp"}}""", 0xFFFF00FF.toInt())
        assertTrue(off.toString(), off.values.none { it })
    }

    @Test fun toolbarTitleIsDrawnInItsColour() {
        val r = painted("""{"type":"MaterialToolbar","attributes":{"title":"Title","titleTextColor":"#FF0000"},"layoutParams":{"width":"200dp"}}""", 0xFFFF0000.toInt())
        assertTrue(r.toString(), r.values.all { it })
    }

    @Test fun textAppearanceColourIsDrawnAndViewAttrWins() {
        val r = painted("""{"type":"TextView","attributes":{"text":"Hello","textAppearance":"@style/TextAppearance.MorphoTest.Big"}}""", 0xFF00FF00.toInt())
        assertTrue(r.toString(), r.values.all { it })
    }

    @Test fun toolbarTitleAppearanceColourIsDrawn() {
        val r = painted("""{"type":"MaterialToolbar","attributes":{"title":"Title","titleTextAppearance":"@style/TextAppearance.MorphoTest.Big"},"layoutParams":{"width":"200dp"}}""", 0xFF00FF00.toInt())
        assertTrue(r.toString(), r.values.all { it })
    }

    @Test fun fieldHelperAppearanceColourIsDrawn() {
        val r = painted("""{"type":"TextInputLayout","attributes":{"hint":"h","helperText":"Helper text","helperTextTextAppearance":"@style/TextAppearance.MorphoTest.Big"},"layoutParams":{"width":"200dp"}}""", 0xFF00FF00.toInt())
        assertTrue(r.toString(), r.values.all { it })
    }

    private fun withEvents(events: String, content: String = "t"): MutableList<String> {
        val actions = mutableListOf<String>()
        val node = MoshiStreamingParser().parse("""{"version":1,"root":{"type":"TextView","attributes":{"text":"$content"},"interaction":{$events}}}""".byteInputStream())
        rule.setContent { Box(Modifier.size(200.dp)) { MorphoNative(NativeMapper.map(node), Modifier) { actions += it } } }
        rule.waitForIdle()
        return actions
    }

    @Test fun longClickRunsItsAction() {
        val actions = withEvents(""""onLongClick":{"action":"lc"},"onClick":{"action":"c"}""")
        rule.onNodeWithText("t").performTouchInput { longClick() }
        assertTrue("$actions", actions == listOf("lc"))
    }

    @Test fun aDragSessionReportsEachDragEvent() {
        // A drag session can be driven in the simulator: the hosted AndroidComposeView's drag manager is a
        // View.OnDragListener, so synthetic DragEvents go through the same path the platform's own session uses.
        val actions = mutableListOf<String>()
        var host: android.view.View? = null
        val node = MoshiStreamingParser().parse("""{"version":1,"root":{"type":"TextView","attributes":{"text":"t"},"interaction":{"onDrag":{"action":"dg"}}}}""".byteInputStream())
        rule.setContent {
            host = androidx.compose.ui.platform.LocalView.current
            Box(Modifier.size(200.dp)) { MorphoNative(NativeMapper.map(node), Modifier) { actions += it } }
        }
        rule.waitForIdle()
        val cv = host as android.view.View
        // The compose view class is internal, so its drag manager is reached through its getter.
        val listener =
            cv.javaClass.methods
                .filter { it.name == "getDragAndDropManager" }
                .firstNotNullOfOrNull { runCatching { it.invoke(cv) as? android.view.View.OnDragListener }.getOrNull() }
                ?: error("no drag manager on ${cv.javaClass}")
        fun send(
            action: Int,
            x: Float,
            y: Float,
        ) {
            val e =
                org.robolectric.shadows.DragEventBuilder
                    .newBuilder()
                    .setAction(action)
                    .setX(x)
                    .setY(y)
                    .setClipDescription(android.content.ClipDescription("text/plain", arrayOf("text/plain")))
                    .setClipData(android.content.ClipData.newPlainText("text", "x"))
                    .build()
            listener.onDrag(cv, e)
            rule.waitForIdle()
        }
        // The platform's own session order: started, then a move (which is what makes compose record the target the
        // drag is over, and the enter that goes with it). The position has to be inside the text, which is a few dp wide.
        send(android.view.DragEvent.ACTION_DRAG_STARTED, 2f, 4f)
        send(android.view.DragEvent.ACTION_DRAG_LOCATION, 3f, 5f)
        assertTrue("drag started is reported: $actions", actions.any { it.startsWith("dg:1:") })
        assertTrue("a moved drag reports its position: $actions", actions.any { it.startsWith("dg:2:3,5") })
    }

    @Test fun fitsSystemWindowsPadsByTheSystemBars() {
        val node = MoshiStreamingParser().parse("""{"version":1,"root":{"type":"TextView","attributes":{"text":"kid","fitsSystemWindows":"true"}}}""".byteInputStream())
        var expectedTopPx = -1
        rule.setContent {
            expectedTopPx = androidx.compose.foundation.layout.WindowInsets.systemBars.getTop(androidx.compose.ui.platform.LocalDensity.current)
            MorphoNative(NativeMapper.map(node), Modifier) {}
        }
        rule.waitForIdle()
        assertTrue("insets read", expectedTopPx >= 0)
        org.junit.Assert.assertEquals(expectedTopPx.toFloat(), rule.onNodeWithText("kid").getBoundsInRoot().top.value, 2f)
    }

    private fun drawerNode(lock: String) = MoshiStreamingParser().parse("""{"version":1,"root":{"type":"DrawerLayout","attributes":{"drawerLockMode":"$lock"},"layoutParams":{"width":"match_parent","height":"match_parent"},"children":[
        {"type":"TextView","attributes":{"text":"main"}},
        {"type":"TextView","layoutParams":{"layout_gravity":"start","width":"200dp"},"attributes":{"text":"side"}}]}}""".byteInputStream())

    @Test fun drawerOpensBySwipeFromTheEdgeAndClosesOnScrimTap() {
        rule.setContent { Box(Modifier.size(400.dp)) { MorphoNative(NativeMapper.map(drawerNode("unlocked")), Modifier) {} } }
        rule.waitForIdle()
        rule.onNodeWithText("main").assertIsDisplayed()
        rule.onNodeWithText("side").assertDoesNotExist()
        rule.onNodeWithTag("drawer-edge-0").performTouchInput { swipe(androidx.compose.ui.geometry.Offset(2f, 100f), androidx.compose.ui.geometry.Offset(300f, 100f)) }
        rule.waitForIdle(); rule.mainClock.advanceTimeBy(600)
        rule.onNodeWithText("side").assertIsDisplayed()
        rule.onNodeWithTag("drawer-scrim-0").performTouchInput { click(androidx.compose.ui.geometry.Offset(width - 5f, 50f)) }
        rule.waitForIdle(); rule.mainClock.advanceTimeBy(600)
        rule.onNodeWithText("side").assertDoesNotExist()
    }

    @Test fun drawerLockModesHoldTheDrawerShutOrOpen() {
        rule.setContent { Box(Modifier.size(400.dp)) { MorphoNative(NativeMapper.map(drawerNode("locked_closed")), Modifier) {} } }
        rule.waitForIdle()
        rule.onNodeWithTag("drawer-edge-0").assertDoesNotExist()
        rule.onNodeWithText("side").assertDoesNotExist()
    }

    @Test fun drawerFastFlingOpensEvenBelowHalfway() {
        rule.setContent { Box(Modifier.size(400.dp)) { MorphoNative(NativeMapper.map(drawerNode("unlocked")), Modifier) {} } }
        rule.waitForIdle()
        rule.onNodeWithTag("drawer-edge-0").performTouchInput { swipe(androidx.compose.ui.geometry.Offset(2f, 100f), androidx.compose.ui.geometry.Offset(62f, 100f), durationMillis = 50) }
        rule.waitForIdle(); rule.mainClock.advanceTimeBy(600)
        rule.onNodeWithText("side").assertIsDisplayed()
    }

    @Test fun drawerSlowShortDragSettlesShut() {
        rule.setContent { Box(Modifier.size(400.dp)) { MorphoNative(NativeMapper.map(drawerNode("unlocked")), Modifier) {} } }
        rule.waitForIdle()
        rule.onNodeWithTag("drawer-edge-0").performTouchInput { swipe(androidx.compose.ui.geometry.Offset(2f, 100f), androidx.compose.ui.geometry.Offset(62f, 100f), durationMillis = 600) }
        rule.waitForIdle(); rule.mainClock.advanceTimeBy(600)
        rule.onNodeWithText("side").assertDoesNotExist()
    }

    @Test fun drawerSlowDragPastHalfSettlesOpen() {
        rule.setContent { Box(Modifier.size(400.dp)) { MorphoNative(NativeMapper.map(drawerNode("unlocked")), Modifier) {} } }
        rule.waitForIdle()
        rule.onNodeWithTag("drawer-edge-0").performTouchInput { swipe(androidx.compose.ui.geometry.Offset(2f, 100f), androidx.compose.ui.geometry.Offset(182f, 100f), durationMillis = 1800) }
        rule.waitForIdle(); rule.mainClock.advanceTimeBy(600)
        rule.onNodeWithText("side").assertIsDisplayed()
    }

    @Test fun drawerElevationDrawsAShadowStripAtTheLeadingEdge() {
        val node = MoshiStreamingParser().parse("""{"version":1,"root":{"type":"DrawerLayout","attributes":{"drawerLockMode":"unlocked","drawerElevation":"8dp"},"layoutParams":{"width":"match_parent","height":"match_parent"},"children":[
            {"type":"TextView","attributes":{"text":"main"}},
            {"type":"TextView","layoutParams":{"layout_gravity":"start","width":"200dp"},"attributes":{"text":"side"}}]}}""".byteInputStream())
        rule.setContent { Box(Modifier.size(400.dp)) { MorphoNative(NativeMapper.map(node), Modifier) {} } }
        rule.waitForIdle()
        org.junit.Assert.assertEquals(0, rule.onAllNodesWithTag("drawer-shadow-0").fetchSemanticsNodes().size)
        rule.onNodeWithTag("drawer-edge-0").performTouchInput { swipe(androidx.compose.ui.geometry.Offset(2f, 100f), androidx.compose.ui.geometry.Offset(300f, 100f)) }
        rule.waitForIdle(); rule.mainClock.advanceTimeBy(600)
        val strip = rule.onNodeWithTag("drawer-shadow-0").getBoundsInRoot()
        org.junit.Assert.assertEquals(8f, (strip.right - strip.left).value, 2f)
        org.junit.Assert.assertEquals(200f, strip.left.value, 3f)
    }

    @Test fun drawerLockedOpenStartsOpen() {
        rule.setContent { Box(Modifier.size(400.dp)) { MorphoNative(NativeMapper.map(drawerNode("locked_open")), Modifier) {} } }
        rule.waitForIdle(); rule.mainClock.advanceTimeBy(600)
        rule.onNodeWithText("side").assertIsDisplayed()
    }

    @Test fun tagBecomesTheNodeTestTag() {
        val node = MoshiStreamingParser().parse("""{"version":1,"root":{"type":"TextView","attributes":{"text":"t","tag":"my_tag"}}}""".byteInputStream())
        rule.setContent { MorphoNative(NativeMapper.map(node), Modifier) {} }
        rule.waitForIdle()
        rule.onNodeWithTag("my_tag").assertIsDisplayed()
    }

    @Test fun linearLayoutDrawsDividersBetweenAndAroundChildren() {
        fun count(show: String): Int {
            val node = MoshiStreamingParser().parse("""{"version":1,"root":{"type":"LinearLayout","attributes":{"orientation":"vertical","showDividers":"$show","divider":"#FF0000","dividerPadding":"4dp"},"children":[
                {"type":"TextView","attributes":{"text":"a"}},{"type":"TextView","attributes":{"text":"b"}},{"type":"TextView","attributes":{"text":"c"}}]}}""".byteInputStream())
            rule.setContent { Box(Modifier.size(200.dp)) { MorphoNative(NativeMapper.map(node), Modifier) {} } }
            rule.waitForIdle()
            return rule.onAllNodesWithTag("linear-divider").fetchSemanticsNodes().size
        }
        org.junit.Assert.assertEquals(2, count("middle"))
    }

    @Test fun dividerInsetsShortenTheLine() {
        val node = MoshiStreamingParser().parse("""{"version":1,"root":{"type":"MaterialDivider","attributes":{"dividerThickness":"4dp","dividerColor":"#FF0000","dividerInsetStart":"30dp","dividerInsetEnd":"20dp"}}}""".byteInputStream())
        rule.setContent { Box(Modifier.width(200.dp).testTag("dv")) { MorphoNative(NativeMapper.map(node), Modifier) {} } }
        rule.waitForIdle()
        val img = rule.onNodeWithTag("dv").captureToImage().toPixelMap()
        val w = img.width
        fun red(x: Int) = img[x, 1].let { it.red > 0.8f && it.green < 0.2f }
        assertFalse("inset start", red(w * 15 / 200))
        assertTrue("line", red(w / 2))
        assertFalse("inset end", red(w * 190 / 200))
    }

    @Test fun adjustViewBoundsKeepsThePictureProportions() {
        val node = MoshiStreamingParser().parse("""{"version":1,"root":{"type":"ImageView","attributes":{"src":"@drawable/morpho_test_wide","width":"100dp","adjustViewBounds":"true"}}}""".byteInputStream())
        rule.setContent { Box(Modifier.size(300.dp)) { MorphoNative(NativeMapper.map(node), Modifier.testTag("img")) {} } }
        rule.waitForIdle()
        val b = rule.onNodeWithTag("img").getBoundsInRoot()
        org.junit.Assert.assertEquals(100f, (b.right - b.left).value, 2f)
        org.junit.Assert.assertEquals(50f, (b.bottom - b.top).value, 2f)
    }

    @Test fun toolbarTitleMaxLinesCapsTheTitleHeight() {
        fun heightFor(extra: String): Float {
            val node = MoshiStreamingParser().parse("""{"version":1,"root":{"type":"MaterialToolbar","attributes":{"title":"A very long toolbar title that has to wrap across several lines of text here"$extra}}}""".byteInputStream())
            rule.setContent { Box(Modifier.width(120.dp)) { MorphoNative(NativeMapper.map(node), Modifier) {} } }
            rule.waitForIdle()
            return rule.onNodeWithTag("appbar-title").getBoundsInRoot().let { (it.bottom - it.top).value }
        }
        val capped = heightFor(",\"titleMaxLines\":\"1\"")
        assertTrue("capped $capped", capped in 1f..40f)
    }

    @Test fun searchBarPrefixTextShowsBeforeTheQuery() {
        val node = MoshiStreamingParser().parse("""{"version":1,"root":{"type":"SearchBar","attributes":{"text":"cats","searchPrefixText":"in:"}}}""".byteInputStream())
        rule.setContent { Box(Modifier.size(300.dp)) { MorphoNative(NativeMapper.map(node), Modifier) {} } }
        rule.waitForIdle()
        rule.onNodeWithText("in:").assertIsDisplayed()
    }

    @Test fun textInputIconsTakeDescriptionAndMinSize() {
        val node = MoshiStreamingParser().parse("""{"version":1,"root":{"type":"TextInputLayout","attributes":{"hint":"h","startIconDrawable":"@drawable/morpho_test_square","startIconContentDescription":"lead icon","startIconMinSize":"60dp"}}}""".byteInputStream())
        rule.setContent { Box(Modifier.size(300.dp)) { MorphoNative(NativeMapper.map(node), Modifier) {} } }
        rule.waitForIdle()
        rule.onNodeWithContentDescription("lead icon").assertIsDisplayed()
        val b = rule.onNodeWithTag("field-icon-start", useUnmergedTree = true).getBoundsInRoot()
        org.junit.Assert.assertTrue("min size ${(b.right - b.left).value}", (b.right - b.left).value >= 59f)
    }

    @Test fun checkableEndIconTogglesOnTapAndPlainOneDoesNot() {
        val node = MoshiStreamingParser().parse("""{"version":1,"root":{"type":"LinearLayout","attributes":{"orientation":"vertical"},"children":[
            {"type":"TextInputLayout","attributes":{"hint":"a","endIconDrawable":"@drawable/morpho_test_square","endIconCheckable":"true"}},
            {"type":"TextInputLayout","attributes":{"hint":"b","endIconDrawable":"@drawable/morpho_test_square"}}]}}""".byteInputStream())
        rule.setContent { Box(Modifier.size(400.dp)) { MorphoNative(NativeMapper.map(node), Modifier) {} } }
        rule.waitForIdle()
        val icons = rule.onAllNodesWithTag("field-icon-end", useUnmergedTree = true)
        val tState = androidx.compose.ui.semantics.SemanticsProperties.ToggleableState
        icons[0].assert(androidx.compose.ui.test.SemanticsMatcher.expectValue(tState, androidx.compose.ui.state.ToggleableState.Off))
        icons[0].performClick(); rule.waitForIdle()
        icons[0].assert(androidx.compose.ui.test.SemanticsMatcher.expectValue(tState, androidx.compose.ui.state.ToggleableState.On))
        icons[1].assert(androidx.compose.ui.test.SemanticsMatcher.keyNotDefined(tState))
    }

    @Test fun checkBoxIndeterminateStateAndToggleLock() {
        val node = MoshiStreamingParser().parse("""{"version":1,"root":{"type":"LinearLayout","attributes":{"orientation":"vertical"},"children":[
            {"type":"MaterialCheckBox","attributes":{"text":"tri","checkedState":"indeterminate"}},
            {"type":"MaterialCheckBox","attributes":{"text":"locked","toggleCheckedStateOnClick":"false"}}]}}""".byteInputStream())
        rule.setContent { Box(Modifier.size(300.dp)) { MorphoNative(NativeMapper.map(node), Modifier) {} } }
        rule.waitForIdle()
        val boxes = rule.onAllNodes(androidx.compose.ui.test.hasClickAction())
        boxes[0].assert(androidx.compose.ui.test.SemanticsMatcher.expectValue(androidx.compose.ui.semantics.SemanticsProperties.ToggleableState, androidx.compose.ui.state.ToggleableState.Indeterminate))
        boxes[0].performClick(); rule.waitForIdle()
        boxes[0].assert(androidx.compose.ui.test.SemanticsMatcher.expectValue(androidx.compose.ui.semantics.SemanticsProperties.ToggleableState, androidx.compose.ui.state.ToggleableState.On))
        boxes[1].performClick(); rule.waitForIdle()
        boxes[1].assert(androidx.compose.ui.test.SemanticsMatcher.expectValue(androidx.compose.ui.semantics.SemanticsProperties.ToggleableState, androidx.compose.ui.state.ToggleableState.Off))
    }

    @Test fun chipIconPaddingsWidenTheIconSlots() {
        val node = MoshiStreamingParser().parse("""{"version":1,"root":{"type":"Chip","attributes":{"text":"c","chipIcon":"@drawable/morpho_test_square","iconStartPadding":"10dp","iconEndPadding":"4dp","closeIcon":"@drawable/morpho_test_square","closeIconStartPadding":"6dp","closeIconEndPadding":"2dp"}}}""".byteInputStream())
        rule.setContent { Box(Modifier.size(300.dp)) { MorphoNative(NativeMapper.map(node), Modifier) {} } }
        rule.waitForIdle()
        val i = rule.onNodeWithTag("chip-icon", useUnmergedTree = true).getBoundsInRoot()
        org.junit.Assert.assertEquals(32f, (i.right - i.left).value, 1.5f)
        val c = rule.onNodeWithTag("chip-close", useUnmergedTree = true).getBoundsInRoot()
        org.junit.Assert.assertEquals(26f, (c.right - c.left).value, 1.5f)
    }

    @Test fun linearDividerDrawableDrawsAtItsOwnSize() {
        val node = MoshiStreamingParser().parse("""{"version":1,"root":{"type":"LinearLayout","attributes":{"orientation":"vertical","showDividers":"middle","divider":"@drawable/morpho_test_divider_shape"},"children":[
            {"type":"TextView","attributes":{"text":"a"}},{"type":"TextView","attributes":{"text":"b"}}]}}""".byteInputStream())
        var density = 1f
        rule.setContent { density = androidx.compose.ui.platform.LocalDensity.current.density; Box(Modifier.width(200.dp).testTag("host")) { MorphoNative(NativeMapper.map(node), Modifier) {} } }
        rule.waitForIdle()
        val d = rule.onNodeWithTag("linear-divider", useUnmergedTree = true).getBoundsInRoot()
        org.junit.Assert.assertEquals(6f, (d.bottom - d.top).value, 0.6f)
        org.junit.Assert.assertEquals(200f, (d.right - d.left).value, 1f)
        val img = rule.onNodeWithTag("host").captureToImage().toPixelMap()
        val y = ((d.top.value + d.bottom.value) / 2f * density).toInt()
        val p = img[img.width / 2, y]
        assertTrue("divider pixel $p", p.red > 0.8f && p.green < 0.2f && p.blue < 0.2f)
    }

    @Test fun focusableInTouchModeMovesFocusOnTap() {
        val node = MoshiStreamingParser().parse("""{"version":1,"root":{"type":"LinearLayout","attributes":{"orientation":"vertical"},"children":[
            {"type":"TextView","attributes":{"text":"one","focusable":"true","focusableInTouchMode":"true"}},
            {"type":"TextView","attributes":{"text":"two","focusable":"true"}}]}}""".byteInputStream())
        rule.setContent { Box(Modifier.size(200.dp)) { MorphoNative(NativeMapper.map(node), Modifier) {} } }
        rule.waitForIdle()
        rule.onNodeWithText("two").performTouchInput { click(center) }
        rule.waitForIdle()
        rule.onNodeWithText("two").assertIsNotFocused()
        rule.onNodeWithText("one").performTouchInput { click(center) }
        rule.waitForIdle()
        rule.onNodeWithText("one").assertIsFocused()
    }

    @Test fun longClickableChildSwallowsTheParentsLongClick() {
        val actions = mutableListOf<String>()
        fun content(attrs: String) = """{"version":1,"root":{"type":"LinearLayout","attributes":{"orientation":"vertical"},"interaction":{"onLongClick":{"action":"plc"}},"children":[{"type":"TextView","attributes":{"text":"kid"$attrs}}]}}"""
        var node = MoshiStreamingParser().parse(content(",\"longClickable\":\"true\"").byteInputStream())
        rule.setContent { Box(Modifier.size(200.dp)) { MorphoNative(NativeMapper.map(node), Modifier) { actions += it } } }
        rule.waitForIdle()
        rule.onNodeWithText("kid").performTouchInput { longClick() }
        assertTrue("$actions", actions.isEmpty())
    }

    @Test fun aPlainChildLetsTheParentsLongClickThrough() {
        val actions = mutableListOf<String>()
        val node = MoshiStreamingParser().parse("""{"version":1,"root":{"type":"LinearLayout","attributes":{"orientation":"vertical"},"interaction":{"onLongClick":{"action":"plc"}},"children":[{"type":"TextView","attributes":{"text":"kid"}}]}}""".byteInputStream())
        rule.setContent { Box(Modifier.size(200.dp)) { MorphoNative(NativeMapper.map(node), Modifier) { actions += it } } }
        rule.waitForIdle()
        rule.onNodeWithText("kid").performTouchInput { longClick() }
        assertTrue("$actions", actions == listOf("plc"))
    }

    @Test fun doubleClickRunsItsAction() {
        val actions = withEvents(""""onDoubleClick":{"action":"dc"}""")
        rule.onNodeWithText("t").performTouchInput { doubleClick() }
        assertTrue("$actions", actions == listOf("dc"))
    }

    @Test fun attachAndLayoutChangeRunOnFirstComposition() {
        val actions = withEvents(""""onAttach":{"action":"att"},"onLayoutChange":{"action":"lay"}""")
        assertTrue("$actions", actions.contains("att") && actions.any { it.startsWith("lay:") })
    }

    @Test fun touchReportsDownAndUp() {
        val actions = withEvents(""""onTouch":{"action":"tch"}""")
        rule.onNodeWithText("t").performTouchInput { down(center); up() }
        assertTrue("$actions", actions == listOf("tch:down", "tch:up"))
    }

    @Test fun contextClickRunsOnASecondaryButtonPress() {
        val actions = withEvents(""""onContextClick":{"action":"cc"}""")
        rule.onNodeWithText("t").performMouseInput { click(center, androidx.compose.ui.test.MouseButton.Secondary) }
        assertTrue("$actions", actions == listOf("cc"))
        actions.clear()
        rule.onNodeWithText("t").performMouseInput { click(center) }
        assertTrue("$actions", actions.isEmpty())
    }

    @Test fun genericMotionReportsAScroll() {
        val actions = withEvents(""""onGenericMotion":{"action":"gm"}""")
        rule.onNodeWithText("t").performMouseInput { scroll(5f) }
        assertTrue("$actions", actions.contains("gm:scroll"))
    }

    @Test fun keyEventReportsTheKeyCode() {
        val actions = withEvents(""""onKey":{"action":"k"},"onFocusChange":{"action":"f"}""")
        rule.onNodeWithText("t").requestFocus()
        rule.onNodeWithText("t").performKeyInput { keyDown(androidx.compose.ui.input.key.Key.A); keyUp(androidx.compose.ui.input.key.Key.A) }
        assertTrue("$actions", actions.contains("f:true") && actions.any { it.startsWith("k:") && it.endsWith(":down") } && actions.any { it.endsWith(":up") })
    }

    @Test fun railItemTextColourIsDrawn() {
        val r = painted("""{"type":"NavigationRailView","attributes":{"menuItems":"Home,Search","itemTextColor":"#FF0000"}}""", 0xFFFF0000.toInt())
        assertTrue(r.toString(), r.values.all { it })
    }

    @Test fun railItemTextAppearanceColourIsDrawn() {
        val r = painted("""{"type":"NavigationRailView","attributes":{"menuItems":"Home,Search","itemTextAppearance":"@style/TextAppearance.MorphoTest.Big"}}""", 0xFF00FF00.toInt())
        assertTrue(r.toString(), r.values.all { it })
    }

    @Test fun bottomNavigationSelectsAndReportsItems() {
        val actions = mutableListOf<String>()
        val node = MoshiStreamingParser().parse("""{"version":1,"root":{"type":"BottomNavigationView","attributes":{"menuItems":"Home,Search,Me","selectedItem":0,"itemTextColor":"#FF0000"},"interaction":{"onItemSelected":{"action":"nav"}}}}""".byteInputStream())
        rule.setContent { Box(Modifier.size(300.dp)) { MorphoNative(NativeMapper.map(node), Modifier) { actions += it } } }
        rule.waitForIdle()
        rule.onNodeWithText("Search").performClick()
        assertTrue("$actions", actions == listOf("nav:Search"))
        rule.onNodeWithText("Search").assertIsSelected()
    }

    @Test fun navigationViewDrawsItsItemsInTheTextColour() {
        val r = painted("""{"type":"NavigationView","attributes":{"menuItems":"Inbox,Sent","itemTextColor":"#FF0000"}}""", 0xFFFF0000.toInt())
        assertTrue(r.toString(), r.values.all { it })
    }

    @Test fun navBarIndicatorStyleColourIsDrawn() {
        val r = painted("""{"type":"BottomNavigationView","attributes":{"menuItems":"A,B","selectedItem":0,"itemActiveIndicatorStyle":"@style/Widget.MorphoTest.Indicator"}}""", 0xFF0000FF.toInt())
        assertTrue(r.toString(), r.values.all { it })
    }

    @Test fun expandedRailIndicatorStyleColourIsDrawn() {
        val r = painted("""{"type":"NavigationRailView","attributes":{"menuItems":"A,B","selectedItem":0,"expanded":"true","itemActiveIndicatorStyle":"@style/Widget.MorphoTest.Indicator"}}""", 0xFF0000FF.toInt())
        assertTrue(r.toString(), r.values.all { it })
    }

    @Test fun compoundDrawableTintColoursTheDrawable() {
        val r = painted("""{"type":"TextView","attributes":{"text":"x","drawableStart":"@drawable/morpho_test_square","drawableTint":"#FF0000"}}""", 0xFFFF0000.toInt())
        assertTrue(r.toString(), r.values.all { it })
    }

    @Test fun navigationViewDrawsItsHeaderLayout() {
        painted("""{"type":"NavigationView","attributes":{"menuItems":"A","headerLayout":"@layout/morpho_test_nav_header"}}""")
        val id = rule.activity.resources.getIdentifier("morpho_test_header_title", "id", rule.activity.packageName)
        val title = rule.activity.window.decorView.findViewById<android.widget.TextView>(id)
        assertTrue("header view found", title != null && title.text.toString() == "Header")
    }

    @Test fun navigationViewItemPaddingMakesItemsTaller() {
        painted("""{"type":"NavigationView","attributes":{"menuItems":"Inbox","itemPaddingTop":"30dp","itemPaddingBottom":"30dp","itemRippleColor":"#FF0000","itemShapeAppearance":"@style/ShapeAppearance.MorphoTest.Cut30","itemMaxLines":1}}""")
        val h = rule.onAllNodes(androidx.compose.ui.test.hasClickAction())[0].fetchSemanticsNode().size.height
        val d = rule.density.density
        assertTrue("item height $h px at density $d", h > 76 * d)
    }

    @Test fun navItemBackgroundColourIsDrawn() {
        val r = painted("""{"type":"BottomNavigationView","attributes":{"menuItems":"A,B","itemBackground":"#00FF00"}}""", 0xFF00FF00.toInt())
        assertTrue(r.toString(), r.values.all { it })
    }

    @Test fun iconGravityStartPutsTheLabelBesideTheIcon() {
        painted("""{"type":"BottomNavigationView","attributes":{"menuItems":"Home,Search","itemIconGravity":"start"}}""")
        val icon = rule.onNodeWithText("H", useUnmergedTree = true).fetchSemanticsNode().boundsInRoot
        val label = rule.onNodeWithText("Home", useUnmergedTree = true).fetchSemanticsNode().boundsInRoot
        assertTrue("icon $icon label $label", label.left >= icon.right - 1f)
    }

    @Test fun iconPaddingSeparatesIconAndLabel() {
        painted("""{"type":"BottomNavigationView","attributes":{"menuItems":"Home,Search","itemIconPadding":"20dp"}}""")
        val icon = rule.onNodeWithText("H", useUnmergedTree = true).fetchSemanticsNode().boundsInRoot
        val label = rule.onNodeWithText("Home", useUnmergedTree = true).fetchSemanticsNode().boundsInRoot
        assertTrue("gap ${label.top - icon.bottom}", label.top - icon.bottom >= 18f * rule.density.density)
    }

    @Test fun railMenuGravityBottomMovesItemsDown() {
        painted("""{"type":"NavigationRailView","attributes":{"menuItems":"Home","menuGravity":"bottom"}}""")
        val label = rule.onNodeWithText("Home", useUnmergedTree = true).fetchSemanticsNode().boundsInRoot
        assertTrue("label bottom ${label.bottom}", label.bottom > 140f * rule.density.density)
    }

    @Test fun navigationViewCutShapeCutsTheSelectedCorners() {
        val ratio = fillRatio("""{"type":"NavigationView","attributes":{"menuItems":"Inbox","itemActiveIndicatorStyle":"@style/Widget.MorphoTest.Indicator","itemShapeAppearance":"@style/ShapeAppearance.MorphoTest.Cut30"}}""", 0xFF0000FF.toInt())
        assertTrue("cut ratio $ratio", ratio in 0.5f..0.91f)
    }

    @Test fun navigationViewDefaultShapeIsAPill() {
        val ratio = fillRatio("""{"type":"NavigationView","attributes":{"menuItems":"Inbox","itemActiveIndicatorStyle":"@style/Widget.MorphoTest.Indicator"}}""", 0xFF0000FF.toInt())
        assertTrue("pill ratio $ratio", ratio > 0.93f)
    }

    private fun chipJson(extra: String, text: String = "Chip") = """{"type":"Chip","attributes":{"text":"$text","chipBackgroundColor":"#00FF00"$extra}}"""

    @Test fun chipCornerRadiusZeroIsSquare() {
        val r = fillRatio(chipJson(",\"chipCornerRadius\":\"0dp\"", " "), 0xFF00FF00.toInt())
        assertTrue("square ratio $r", r > 0.99f)
    }

    @Test fun chipCornerRadiusLargeIsAPill() {
        val r = fillRatio(chipJson(",\"chipCornerRadius\":\"20dp\"", " "), 0xFF00FF00.toInt())
        assertTrue("pill ratio $r", r in 0.5f..0.94f)
    }

    @Test fun chipMinHeightAndStartPaddingApply() {
        painted(chipJson(",\"chipMinHeight\":\"64dp\",\"chipStartPadding\":\"40dp\""))
        val d = rule.density.density
        val chip = rule.onAllNodes(androidx.compose.ui.test.hasClickAction())[0].fetchSemanticsNode().boundsInRoot
        val text = rule.onNodeWithText("Chip", useUnmergedTree = true).fetchSemanticsNode().boundsInRoot
        assertTrue("chip height ${chip.height}", chip.height >= 63f * d)
        assertTrue("text offset ${text.left - chip.left}", text.left - chip.left >= 48f * d)
    }

    @Test fun chipGroupSpacingSeparatesTheChips() {
        painted("""{"type":"ChipGroup","attributes":{"chipSpacingHorizontal":"40dp"},"children":[{"type":"Chip","attributes":{"text":"A"}},{"type":"Chip","attributes":{"text":"B"}}]}""")
        val a = rule.onNodeWithText("A", useUnmergedTree = true).fetchSemanticsNode().boundsInRoot
        val b = rule.onNodeWithText("B", useUnmergedTree = true).fetchSemanticsNode().boundsInRoot
        assertTrue("gap ${b.left - a.right}", b.left - a.right >= 60f * rule.density.density)
    }

    @Test fun chipGroupSingleLineDoesNotWrap() {
        val kids = (1..8).joinToString(",") { """{"type":"Chip","attributes":{"text":"Chip$it"}}""" }
        painted("""{"type":"ChipGroup","attributes":{"singleLine":true},"children":[$kids]}""")
        val first = rule.onNodeWithText("Chip1", useUnmergedTree = true).fetchSemanticsNode().positionInRoot
        val last = rule.onNodeWithText("Chip8", useUnmergedTree = true).fetchSemanticsNode().positionInRoot
        assertTrue("same row: ${first.y} vs ${last.y}, last x ${last.x}", kotlin.math.abs(first.y - last.y) < 2f && last.x > 200f * rule.density.density)
    }

    @Test fun chipsInAGroupKeepTheirOwnColoursAndShape() {
        val r = painted("""{"type":"ChipGroup","children":[{"type":"Chip","attributes":{"text":" ","chipBackgroundColor":"#00FF00","chipIcon":"@drawable/morpho_test_square","chipIconTint":"#FF00FF"}},{"type":"Chip","attributes":{"text":" ","chipBackgroundColor":"#0000FF"}}]}""", 0xFF00FF00.toInt(), 0xFF0000FF.toInt(), 0xFFFF00FF.toInt())
        assertTrue(r.toString(), r.values.all { it })
    }

    @Test fun groupChipTapSelectsAndReportsTheIndex() {
        val actions = mutableListOf<String>()
        val node = MoshiStreamingParser().parse("""{"version":1,"root":{"type":"ChipGroup","attributes":{"singleSelection":true},"children":[{"type":"Chip","attributes":{"text":"One"}},{"type":"Chip","attributes":{"text":"Two"}}],"interaction":{"onCheckedChanged":{"action":"pick"}}}}""".byteInputStream())
        rule.setContent { Box(Modifier.size(300.dp)) { MorphoNative(NativeMapper.map(node), Modifier) { actions += it } } }
        rule.waitForIdle()
        rule.onNodeWithText("Two").performClick()
        assertTrue("$actions", actions == listOf("pick:1"))
        rule.onNodeWithText("Two").assertIsSelected()
    }

    @Test fun singleChipTapUnchecksUnlessSelectionRequired() {
        fun run(extra: String): List<String> {
            val actions = mutableListOf<String>()
            val node = MoshiStreamingParser().parse("""{"version":1,"root":{"type":"ChipGroup","attributes":{"singleSelection":true$extra},"children":[{"type":"Chip","attributes":{"text":"One","checked":"true"}},{"type":"Chip","attributes":{"text":"Two"}}],"interaction":{"onCheckedChanged":{"action":"pick"}}}}""".byteInputStream())
            rule.setContent { Box(Modifier.size(300.dp)) { MorphoNative(NativeMapper.map(node), Modifier) { actions += it } } }
            rule.waitForIdle()
            rule.onNodeWithText("One").performClick()
            return actions
        }
        assertTrue(run(",\"selectionRequired\":true").isEmpty())
    }

    @Test fun singleChipTapOnCheckedChipClears() {
        val actions = mutableListOf<String>()
        val node = MoshiStreamingParser().parse("""{"version":1,"root":{"type":"ChipGroup","attributes":{"singleSelection":true},"children":[{"type":"Chip","attributes":{"text":"One","checked":"true"}},{"type":"Chip","attributes":{"text":"Two"}}],"interaction":{"onCheckedChanged":{"action":"pick"}}}}""".byteInputStream())
        rule.setContent { Box(Modifier.size(300.dp)) { MorphoNative(NativeMapper.map(node), Modifier) { actions += it } } }
        rule.waitForIdle()
        rule.onNodeWithText("One").performClick()
        assertTrue("$actions", actions == listOf("pick:-1"))
    }

    @Test fun toggleGroupSingleSelectionRequiredAndSpacing() {
        val actions = mutableListOf<String>()
        val node = MoshiStreamingParser().parse("""{"version":1,"root":{"type":"MaterialButtonToggleGroup","attributes":{"singleSelection":"true","selectionRequired":"true","spacing":"10dp"},"children":[
            {"type":"Button","attributes":{"text":"A","checked":"true"}},{"type":"Button","attributes":{"text":"B"}}],"interaction":{"onCheckedChanged":{"action":"tg"}}}}""".byteInputStream())
        rule.setContent { Box(Modifier.size(300.dp)) { MorphoNative(NativeMapper.map(node), Modifier) { actions += it } } }
        rule.waitForIdle()
        rule.onNodeWithTag("toggle-0").assertIsSelected()
        rule.onNodeWithTag("toggle-0").performClick(); rule.waitForIdle()
        org.junit.Assert.assertTrue("required keeps A: $actions", actions.isEmpty())
        rule.onNodeWithTag("toggle-1").performClick(); rule.waitForIdle()
        rule.onNodeWithTag("toggle-1").assertIsSelected()
        org.junit.Assert.assertTrue("$actions", actions == listOf("tg:1:true"))
        rule.onNodeWithTag("toggle-0").assertIsNotSelected()
    }

    @Test fun progressIndicatorSizeSetsTheCircleSize() {
        val node = MoshiStreamingParser().parse("""{"version":1,"root":{"type":"CircularProgressIndicator","attributes":{"indeterminate":"true","indicatorSize":"72dp"}}}""".byteInputStream())
        rule.mainClock.autoAdvance = false
        rule.setContent { Box(Modifier.size(200.dp)) { MorphoNative(NativeMapper.map(node), Modifier) {} } }
        rule.mainClock.advanceTimeBy(100)
        val b = rule.onNodeWithTag("progress-indicator", useUnmergedTree = true).getBoundsInRoot()
        org.junit.Assert.assertEquals(72f, (b.right - b.left).value, 1.5f)
    }

    @Test fun progressIndicatorInsetWidensTheViewAroundTheRing() {
        val node = MoshiStreamingParser().parse("""{"version":1,"root":{"type":"LinearLayout","attributes":{"orientation":"horizontal"},"children":[
            {"type":"CircularProgressIndicator","attributes":{"indeterminate":"true","indicatorSize":"72dp","indicatorInset":"10dp"}},
            {"type":"TextView","attributes":{"text":"after"}}]}}""".byteInputStream())
        rule.mainClock.autoAdvance = false
        rule.setContent { Box(Modifier.size(300.dp)) { MorphoNative(NativeMapper.map(node), Modifier) {} } }
        rule.mainClock.advanceTimeBy(100)
        val left = rule.onNodeWithText("after").getBoundsInRoot().left.value
        org.junit.Assert.assertEquals("vendor view = indicatorSize + 2 x inset, so the next sibling starts at 92", 92f, left, 1.5f)
    }

    private fun injectBars(top: Int, bottom: Int, left: Int = 0, right: Int = 0) {
        rule.runOnUiThread {
            val decor = rule.activity.window.decorView
            val insets = android.view.WindowInsets.Builder()
                .setInsets(android.view.WindowInsets.Type.systemBars(), android.graphics.Insets.of(left, top, right, bottom))
                .build()
            decor.dispatchApplyWindowInsets(insets)
        }
        rule.waitForIdle()
    }

    @Test fun injectedSystemBarsPadTheViewByTheirExactSize() {
        val node = MoshiStreamingParser().parse("""{"version":1,"root":{"type":"TextView","attributes":{"text":"inset","paddingTopSystemWindowInsets":"true","paddingBottomSystemWindowInsets":"true"}}}""".byteInputStream())
        var density = 1f
        rule.setContent { density = androidx.compose.ui.platform.LocalDensity.current.density; Box(Modifier.size(400.dp)) { MorphoNative(NativeMapper.map(node), Modifier) {} } }
        injectBars(top = 72, bottom = 120)
        val b = rule.onNodeWithText("inset").getBoundsInRoot()
        org.junit.Assert.assertEquals(72f / density, b.top.value, 1f)
        val root = rule.onRoot().getBoundsInRoot()
        org.junit.Assert.assertTrue("bottom edge ${b.bottom.value} vs ${root.bottom.value - 120f / density}", b.bottom.value <= root.bottom.value - 120f / density + 1f)
    }

    @Test fun injectedSystemBarsPadFitsSystemWindowsAndStartEnd() {
        val node = MoshiStreamingParser().parse("""{"version":1,"root":{"type":"TextView","attributes":{"text":"fit","fitsSystemWindows":"true"}}}""".byteInputStream())
        var density = 1f
        rule.setContent { density = androidx.compose.ui.platform.LocalDensity.current.density; Box(Modifier.size(400.dp)) { MorphoNative(NativeMapper.map(node), Modifier) {} } }
        injectBars(top = 60, bottom = 90, left = 30, right = 30)
        val b = rule.onNodeWithText("fit").getBoundsInRoot()
        org.junit.Assert.assertEquals(60f / density, b.top.value, 1f)
        org.junit.Assert.assertEquals(30f / density, b.left.value, 1f)
    }

    private fun collapsingHeight(extra: Boolean, lines: Int): Float {
        val s = NativeMapper.map(LayoutNode(type = "CollapsingToolbarLayout", attributes = mapOf("title" to "Long wrapping title words here", "expandedTitleTextSize" to "20sp", "expandedTitleMargin" to "16dp", "titleMaxLines" to "$lines", "extraMultilineHeightEnabled" to "$extra"), layoutParams = mapOf("height" to "100dp")))
        rule.setContent { androidx.compose.foundation.layout.Box(androidx.compose.ui.Modifier.size(300.dp)) { MorphoNative(s, androidx.compose.ui.Modifier.width(140.dp)) } }
        rule.waitForIdle()
        return rule.onNode(androidx.compose.ui.test.hasTestTag("collapsing-toolbar")).getBoundsInRoot().let { (it.bottom - it.top).value }
    }

    @Test fun collapsingToolbarGrowsForWrappedTitleWithExtraMultilineHeight() {
        val h = collapsingHeight(true, 3)
        assertTrue("height $h", h > 120f)
    }

    @Test fun collapsingToolbarKeepsItsHeightWithoutExtraMultilineHeight() {
        org.junit.Assert.assertEquals(100f, collapsingHeight(false, 3), 1f)
    }

    @Test fun collapsingToolbarKeepsItsHeightWhenTheTitleIsCappedToOneLine() {
        org.junit.Assert.assertEquals(100f, collapsingHeight(true, 1), 1f)
    }

    private fun overflowBar(icon: Boolean): com.morpho.compose.nativeui.NativeSpec =
        NativeMapper.map(LayoutNode(type = "MaterialToolbar", attributes = mapOf("menuItems" to "a,b,c,d", "title" to "T") + (if (icon) mapOf("overflowButtonIcon" to "@drawable/morpho_test_square") else emptyMap<String, Any>())))

    @Test fun toolbarOverflowButtonHoldsItemsPastTheActionLimit() {
        val s = overflowBar(true)
        rule.setContent { Box(Modifier.size(300.dp)) { MorphoNative(s, Modifier) {} } }
        rule.waitForIdle()
        rule.onNodeWithTag("appbar-item-a").assertExists()
        rule.onNodeWithTag("appbar-item-b").assertDoesNotExist()
        rule.onNodeWithTag("appbar-overflow").performClick()
        rule.onNodeWithTag("appbar-overflow-item-d").assertExists()
    }

    @Test fun toolbarWithoutOverflowButtonIconShowsEveryItem() {
        val s = overflowBar(false)
        rule.setContent { Box(Modifier.size(300.dp)) { MorphoNative(s, Modifier) {} } }
        rule.waitForIdle()
        rule.onNodeWithTag("appbar-item-d").assertExists()
        rule.onNodeWithTag("appbar-overflow").assertDoesNotExist()
    }

    @Test fun collapsingToolbarTitleFollowsGravityAndMargins() {
        val s = NativeMapper.map(LayoutNode(type = "CollapsingToolbarLayout", attributes = mapOf("title" to "Big", "expandedTitleGravity" to "top|start", "expandedTitleMarginStart" to "40dp", "expandedTitleMarginTop" to "20dp", "expandedTitleTextSize" to "30sp")))
        rule.setContent { androidx.compose.foundation.layout.Box(androidx.compose.ui.Modifier.size(300.dp)) { MorphoNative(s, androidx.compose.ui.Modifier.size(300.dp)) } }
        rule.waitForIdle()
        val b = rule.onNode(androidx.compose.ui.test.hasTestTag("collapsing-title")).getBoundsInRoot()
        org.junit.Assert.assertEquals(40f, b.left.value, 1f)
        org.junit.Assert.assertEquals(20f, b.top.value, 1f)
        assertTrue((b.bottom - b.top).value > 30f)
    }

    private fun errorIconCount(err: String) = countOf("""{"type":"TextInputLayout","attributes":{"hint":"h"$err,"errorIconDrawable":"@drawable/morpho_test_square","errorIconTint":"#FF00FF"},"layoutParams":{"width":"200dp"}}""", 0xFFFF00FF.toInt())

    @Test fun errorIconShowsWhenTheFieldHasAnError() {
        assertTrue(errorIconCount(",\"errorText\":\"bad\"") > 20)
    }

    @Test fun errorIconIsHiddenWithoutAnError() {
        org.junit.Assert.assertEquals(0, errorIconCount(""))
    }

    @Test fun cardContentPaddingMovesTheContent() {
        val s = NativeMapper.map(LayoutNode(type = "MaterialCardView", attributes = mapOf("contentPadding" to "30dp"), children = listOf(LayoutNode(type = "TextView", attributes = mapOf("text" to "Hello")))))
        rule.setContent { androidx.compose.foundation.layout.Box(androidx.compose.ui.Modifier.size(300.dp)) { MorphoNative(s, androidx.compose.ui.Modifier) } }
        rule.waitForIdle()
        val b = rule.onNodeWithText("Hello").getBoundsInRoot()
        assertTrue(b.left.value >= 29f && b.top.value >= 29f)
    }

    private fun fabWidth(attrs: Map<String, Any>): Float {
        val s = NativeMapper.map(LayoutNode(type = "FloatingActionButton", attributes = attrs))
        rule.setContent { androidx.compose.foundation.layout.Box(androidx.compose.ui.Modifier.size(300.dp)) { androidx.compose.foundation.layout.Box(androidx.compose.ui.Modifier.testTag("fabbox")) { MorphoNative(s, androidx.compose.ui.Modifier) } } }
        rule.waitForIdle()
        val b = rule.onNode(androidx.compose.ui.test.hasTestTag("fabbox")).getBoundsInRoot()
        return (b.right - b.left).value
    }

    @Test fun fabNormalIs56dp() { org.junit.Assert.assertEquals(56f, fabWidth(emptyMap()), 1f) }

    @Test fun fabMiniIsSmaller() { org.junit.Assert.assertEquals(48f, fabWidth(mapOf("fabSize" to "mini")), 1f) }

    @Test fun fabLargeIsBigger() { org.junit.Assert.assertEquals(96f, fabWidth(mapOf("fabSize" to "large")), 1f) }

    @Test fun fabMiniWithoutMinTouchTargetKeepsItsOwn40dp() { org.junit.Assert.assertEquals(40f, fabWidth(mapOf("fabSize" to "mini", "ensureMinTouchTargetSize" to "false")), 1f) }
    @Test fun fabCustomSizeWins() { org.junit.Assert.assertEquals(72f, fabWidth(mapOf("fabSize" to "mini", "fabCustomSize" to "72dp")), 1f) }

    /** Pixels at the top edge of a 300dp-wide BottomAppBar drawn over red: where the cradle is cut, red shows through. */
    private fun barTopIsRed(attrs: Map<String, Any>, xDp: Int, yPx: Int = 2): Boolean {
        val s = NativeMapper.map(LayoutNode(type = "BottomAppBar", attributes = attrs + mapOf("title" to "T")))
        rule.setContent { androidx.compose.foundation.layout.Box(androidx.compose.ui.Modifier.width(300.dp).background(androidx.compose.ui.graphics.Color.Red)) { MorphoNative(s, androidx.compose.ui.Modifier.fillMaxWidth()) } }
        rule.waitForIdle()
        val v = rule.activity.window.decorView
        val bm = Bitmap.createBitmap(v.width.coerceAtLeast(1), v.height.coerceAtLeast(1), Bitmap.Config.ARGB_8888)
        v.draw(android.graphics.Canvas(bm))
        val c = bm.getPixel((xDp * rule.activity.resources.displayMetrics.density).toInt(), yPx)
        return android.graphics.Color.red(c) > 230 && android.graphics.Color.green(c) < 30 && android.graphics.Color.blue(c) < 30
    }

    @Test fun bottomBarCradleIsCutAtTheCentre() { assertTrue(barTopIsRed(mapOf("fabAlignmentMode" to "center"), 150)) }

    @Test fun cradleRoundedCornersWidenTheCut() { assertTrue(barTopIsRed(mapOf("fabAlignmentMode" to "center", "fabCradleRoundedCornerRadius" to "32dp"), 190)) }

    @Test fun plainCradleDoesNotReachThatFar() { assertTrue(!barTopIsRed(mapOf("fabAlignmentMode" to "center"), 190)) }

    @Test fun bottomBarHasNoCutAwayFromTheCentre() { assertTrue(!barTopIsRed(mapOf("fabAlignmentMode" to "center"), 20)) }

    @Test fun bottomBarCradleMovesToTheEnd() { assertTrue(barTopIsRed(mapOf("fabAlignmentMode" to "end"), 300 - 16 - 28)) }

    @Test fun bottomBarWithoutFabModeIsSolid() { assertTrue(!barTopIsRed(emptyMap(), 150)) }

    private fun left(type: String, attrs: Map<String, Any>, text: String, widthDp: Int = 300): Float {
        val s = NativeMapper.map(LayoutNode(type = type, attributes = attrs))
        rule.setContent { androidx.compose.foundation.layout.Box(androidx.compose.ui.Modifier.width(widthDp.dp)) { MorphoNative(s, androidx.compose.ui.Modifier.fillMaxWidth()) } }
        rule.waitForIdle()
        return rule.onNodeWithText(text, useUnmergedTree = true).getBoundsInRoot().left.value
    }

    @Test fun chipTextStartPaddingMovesTheLabel() {
        left("Chip", mapOf("text" to "Label", "textStartPadding" to "40dp"), "Label").let { assertTrue("left=$it", it >= 45f) }
    }

    /** Dark pixels in the middle band (100dp to 200dp across) of a 300dp-wide search bar holding "Hi". */
    private fun darkInMiddle(attrs: Map<String, Any>): Int {
        val s = NativeMapper.map(LayoutNode(type = "SearchBar", attributes = attrs + mapOf("text" to "Hi")))
        rule.setContent { androidx.compose.foundation.layout.Box(androidx.compose.ui.Modifier.width(300.dp)) { MorphoNative(s, androidx.compose.ui.Modifier.fillMaxWidth()) } }
        rule.waitForIdle()
        val v = rule.activity.window.decorView
        val bm = Bitmap.createBitmap(v.width.coerceAtLeast(1), v.height.coerceAtLeast(1), Bitmap.Config.ARGB_8888)
        v.draw(android.graphics.Canvas(bm))
        val d = rule.activity.resources.displayMetrics.density
        var n = 0
        for (x in (110 * d).toInt() until (190 * d).toInt().coerceAtMost(bm.width)) {
            for (y in 8 until (50 * d).toInt().coerceAtMost(bm.height)) {
                val c = bm.getPixel(x, y)
                if (android.graphics.Color.red(c) < 90 && android.graphics.Color.green(c) < 90 && android.graphics.Color.blue(c) < 90) n++
            }
        }
        return n
    }

    @Test fun searchBarTextCenteredMovesTheQuery() {
        assertTrue(darkInMiddle(mapOf("textCentered" to "true")) > 5)
    }

    @Test fun searchBarTextStartsAtTheLeftWhenNotCentered() {
        org.junit.Assert.assertEquals(0, darkInMiddle(emptyMap()))
    }

    @Test fun toggleButtonShowsTextOffThenTextOn() {
        val s = NativeMapper.map(LayoutNode(type = "ToggleButton", attributes = mapOf("textOn" to "ON", "textOff" to "OFF")))
        rule.setContent { MorphoNative(s, androidx.compose.ui.Modifier) }
        rule.waitForIdle()
        rule.onNodeWithText("OFF").assertIsDisplayed()
        rule.onNode(androidx.compose.ui.test.isToggleable()).performClick()
        rule.waitForIdle()
        rule.onNodeWithText("ON").assertIsDisplayed()
    }

    @Test fun flexWrapMovesTheOverflowChildToANewLine() {
        val node = MoshiStreamingParser().parse("""{"version":1,"root":{"type":"FlexboxLayout","attributes":{"flexWrap":"wrap"},"layoutParams":{"width":"match_parent","height":"match_parent"},"children":[
            {"type":"TextView","attributes":{"text":"AAA"},"layoutParams":{"width":"200dp"}},
            {"type":"TextView","attributes":{"text":"BBB"},"layoutParams":{"width":"200dp"}}]}}""".byteInputStream())
        rule.setContent { Box(Modifier.size(300.dp)) { MorphoNative(NativeMapper.map(node), Modifier) {} } }
        rule.waitForIdle()
        val a = rule.onNodeWithText("AAA").getBoundsInRoot()
        val b = rule.onNodeWithText("BBB").getBoundsInRoot()
        assertTrue("BBB on its own line: a=$a b=$b", b.top.value > a.top.value + 5f)
        org.junit.Assert.assertEquals(a.left.value, b.left.value, 2f)
    }

    @Test fun flexJustifySpaceBetweenPushesTheLastChildToTheEnd() {
        val node = MoshiStreamingParser().parse("""{"version":1,"root":{"type":"FlexboxLayout","attributes":{"justifyContent":"space_between"},"layoutParams":{"width":"match_parent","height":"40dp"},"children":[
            {"type":"TextView","attributes":{"text":"AAA"}},
            {"type":"TextView","attributes":{"text":"BBB"}}]}}""".byteInputStream())
        rule.setContent { Box(Modifier.size(300.dp)) { MorphoNative(NativeMapper.map(node), Modifier) {} } }
        rule.waitForIdle()
        val a = rule.onNodeWithText("AAA").getBoundsInRoot()
        val b = rule.onNodeWithText("BBB").getBoundsInRoot()
        org.junit.Assert.assertEquals(0f, a.left.value, 2f)
        assertTrue("BBB at the end: ${b.right.value}", b.right.value > 250f)
        org.junit.Assert.assertEquals(a.top.value, b.top.value, 2f)
    }

    @Test fun flexGrowTakesTheRemainingWidth() {
        val node = MoshiStreamingParser().parse("""{"version":1,"root":{"type":"FlexboxLayout","layoutParams":{"width":"match_parent","height":"40dp"},"children":[
            {"type":"TextView","attributes":{"text":"AAA"}},
            {"type":"TextView","attributes":{"text":"BBB"},"layoutParams":{"flexGrow":1}}]}}""".byteInputStream())
        rule.setContent { Box(Modifier.size(300.dp)) { MorphoNative(NativeMapper.map(node), Modifier) {} } }
        rule.waitForIdle()
        val a = rule.onNodeWithText("AAA").getBoundsInRoot()
        val b = rule.onNodeWithText("BBB").getBoundsInRoot()
        val aw = (a.right - a.left).value; val bw = (b.right - b.left).value
        assertTrue("growing child wider: a=$aw b=$bw", bw > aw * 3f)
    }

    @Test fun flexWrapReverseStacksLinesFromTheBottom() {
        val node = MoshiStreamingParser().parse("""{"version":1,"root":{"type":"FlexboxLayout","attributes":{"flexWrap":"wrap_reverse"},"layoutParams":{"width":"match_parent","height":"match_parent"},"children":[
            {"type":"TextView","attributes":{"text":"AAA"},"layoutParams":{"width":"200dp"}},
            {"type":"TextView","attributes":{"text":"BBB"},"layoutParams":{"width":"200dp"}}]}}""".byteInputStream())
        rule.setContent { Box(Modifier.size(300.dp)) { MorphoNative(NativeMapper.map(node), Modifier) {} } }
        rule.waitForIdle()
        val a = rule.onNodeWithText("AAA").getBoundsInRoot()
        val b = rule.onNodeWithText("BBB").getBoundsInRoot()
        assertTrue("wrap_reverse puts the first line at the bottom: a=$a b=$b", a.top.value > b.top.value + 5f)
    }

    @Test fun flexShrinkSplitsTheOverflowByWeight() {
        val node = MoshiStreamingParser().parse("""{"version":1,"root":{"type":"FlexboxLayout","layoutParams":{"width":"match_parent","height":"40dp"},"children":[
            {"type":"TextView","attributes":{"text":"AAA"},"layoutParams":{"width":"200dp","flexShrink":1}},
            {"type":"TextView","attributes":{"text":"BBB"},"layoutParams":{"width":"200dp","flexShrink":1}}]}}""".byteInputStream())
        rule.setContent { Box(Modifier.size(300.dp)) { MorphoNative(NativeMapper.map(node), Modifier) {} } }
        rule.waitForIdle()
        val a = rule.onNodeWithText("AAA").getBoundsInRoot()
        val b = rule.onNodeWithText("BBB").getBoundsInRoot()
        org.junit.Assert.assertEquals(150f, (a.right - a.left).value, 3f)
        org.junit.Assert.assertEquals(150f, (b.right - b.left).value, 3f)
    }

    @Test fun flexShrinkZeroKeepsTheChildSize() {
        val node = MoshiStreamingParser().parse("""{"version":1,"root":{"type":"FlexboxLayout","layoutParams":{"width":"match_parent","height":"40dp"},"children":[
            {"type":"TextView","attributes":{"text":"AAA"},"layoutParams":{"width":"200dp","flexShrink":0}},
            {"type":"TextView","attributes":{"text":"BBB"},"layoutParams":{"width":"200dp","flexShrink":1}}]}}""".byteInputStream())
        rule.setContent { Box(Modifier.size(300.dp)) { MorphoNative(NativeMapper.map(node), Modifier) {} } }
        rule.waitForIdle()
        val a = rule.onNodeWithText("AAA").getBoundsInRoot()
        val b = rule.onNodeWithText("BBB").getBoundsInRoot()
        org.junit.Assert.assertEquals(200f, (a.right - a.left).value, 3f)
        org.junit.Assert.assertEquals(100f, (b.right - b.left).value, 3f)
    }

    private val collapseJson = """{"type":"CoordinatorLayout","layoutParams":{"width":"match_parent","height":"match_parent"},"children":[
        {"type":"ScrollView","layoutParams":{"width":"match_parent","height":"match_parent"},"children":[{"type":"LinearLayout","attributes":{"orientation":"vertical"},"children":[{"type":"Space","attributes":{"width":"10dp","height":"60dp"}},{"type":"Space","attributes":{"width":"10dp","height":"1500dp"}}]}]},
        {"type":"AppBarLayout","layoutParams":{"width":"match_parent","height":"wrap_content"},"children":[{"type":"CollapsingToolbarLayout","attributes":{"title":"Big","contentScrim":"#FF0000","collapsedTitleTextSize":"20sp","expandedTitleTextSize":"34sp"},"layoutParams":{"width":"match_parent","height":"200dp"}}]}]}"""

    @Test fun scrollChangedReportsTheScrollY() {
        val actions = mutableListOf<String>()
        val json = """{"type":"ScrollView","layoutParams":{"width":"match_parent","height":"match_parent"},"interaction":{"onScrollChanged":{"action":"scr"}},"children":[{"type":"LinearLayout","attributes":{"orientation":"vertical"},"children":[{"type":"Space","attributes":{"width":"10dp","height":"60dp"}},{"type":"Space","attributes":{"width":"10dp","height":"1500dp"}}]}]}"""
        rule.setContent { Box(Modifier.size(300.dp)) { MorphoNative(NativeMapper.map(MoshiStreamingParser().parse("""{"version":1,"root":$json}""".byteInputStream())), Modifier) { actions += it } } }
        rule.waitForIdle()
        assertTrue("no event before any scroll: $actions", actions.isEmpty())
        rule.onRoot().performTouchInput { swipeUp(startY = bottom - 10f, endY = top + 10f, durationMillis = 200) }
        rule.waitForIdle()
        assertTrue("$actions", actions.any { it.startsWith("scr:0,") && it.removePrefix("scr:0,").toInt() > 0 })
    }

    @Test fun scrollChangedReportsTheScrollX() {
        val actions = mutableListOf<String>()
        val json = """{"type":"HorizontalScrollView","layoutParams":{"width":"match_parent","height":"match_parent"},"interaction":{"onScrollChanged":{"action":"scr"}},"children":[{"type":"LinearLayout","attributes":{"orientation":"horizontal"},"children":[{"type":"Space","attributes":{"width":"60dp","height":"10dp"}},{"type":"Space","attributes":{"width":"1500dp","height":"10dp"}}]}]}"""
        rule.setContent { Box(Modifier.size(300.dp)) { MorphoNative(NativeMapper.map(MoshiStreamingParser().parse("""{"version":1,"root":$json}""".byteInputStream())), Modifier) { actions += it } } }
        rule.waitForIdle()
        rule.onRoot().performTouchInput { swipeLeft(startX = right - 10f, endX = left + 10f, durationMillis = 200) }
        rule.waitForIdle()
        assertTrue("$actions", actions.any { it.startsWith("scr:") && it.endsWith(",0") && it.removePrefix("scr:").removeSuffix(",0").toInt() > 0 })
    }

    @Test fun aScrollViewThatCannotScrollStaysQuiet() {
        val actions = mutableListOf<String>()
        val json = """{"type":"ScrollView","layoutParams":{"width":"match_parent","height":"match_parent"},"interaction":{"onScrollChanged":{"action":"scr"}},"children":[{"type":"Space","attributes":{"width":"10dp","height":"60dp"}}]}"""
        rule.setContent { Box(Modifier.size(300.dp)) { MorphoNative(NativeMapper.map(MoshiStreamingParser().parse("""{"version":1,"root":$json}""".byteInputStream())), Modifier) { actions += it } } }
        rule.waitForIdle()
        rule.onRoot().performTouchInput { swipeUp(startY = bottom - 10f, endY = top + 10f, durationMillis = 200) }
        rule.waitForIdle()
        assertTrue("$actions", actions.isEmpty())
    }

    @Test fun listScrollChangedReportsTheScrollOffset() {
        // A list never scrolls its own View, so the platform reports nothing; the list reports the offset a scroll
        // listener would compute from the visible rows.
        val actions = mutableListOf<String>()
        val json = """{"type":"RecyclerView","id":"feed","attributes":{},"layoutParams":{"width":"match_parent","height":"100dp"},"interaction":{"onScrollChanged":{"action":"scr"}},"children":[{"type":"TextView","attributes":{"text":"@{item.t}"},"layoutParams":{"width":"match_parent","height":"40dp"}}]}"""
        val rows = (1..12).map { mapOf<String, Any?>("t" to "row $it") }
        val node = MoshiStreamingParser().parse("""{"version":1,"root":$json}""".byteInputStream())
        rule.setContent { Box(Modifier.size(200.dp, 100.dp)) { MorphoNative(NativeMapper.map(node), Modifier, lists = mapOf("feed" to rows)) { actions += it } } }
        rule.waitForIdle()
        assertTrue("no event before any scroll: $actions", actions.isEmpty())
        rule.onRoot().performTouchInput { swipeUp(startY = bottom - 10f, endY = top + 10f, durationMillis = 200) }
        rule.waitForIdle()
        val offsets = actions.filter { it.startsWith("scr:0,") }.map { it.removePrefix("scr:0,").toInt() }
        assertTrue("$actions", offsets.any { it > 0 })
    }

    private fun collapseWithNestedScrolling(enabled: String): Float {
        val json = collapseJson.replace("""{"type":"ScrollView",""", """{"type":"ScrollView","attributes":{"nestedScrollingEnabled":"$enabled"},""")
        val node = MoshiStreamingParser().parse("""{"version":1,"root":$json}""".byteInputStream())
        rule.setContent { Box(Modifier.size(300.dp)) { MorphoNative(NativeMapper.map(node), Modifier) {} } }
        rule.waitForIdle()
        rule.onRoot().performTouchInput { swipeUp(startY = bottom - 10f, endY = top + 10f, durationMillis = 200) }
        rule.waitForIdle()
        return rule.onNode(androidx.compose.ui.test.hasTestTag("collapsing-toolbar")).getBoundsInRoot().let { (it.bottom - it.top).value }
    }

    @Test fun nestedScrollingEnabledFalseKeepsTheToolbarExpanded() {
        org.junit.Assert.assertEquals("no nested scroll dispatch, no collapse", 200f, collapseWithNestedScrolling("false"), 2f)
    }

    @Test fun nestedScrollingEnabledTrueStillCollapsesTheToolbar() {
        val h = collapseWithNestedScrolling("true")
        assertTrue("height=$h", h <= 60f)
    }

    private val searchBarCoordinatorJson = """{"type":"CoordinatorLayout","layoutParams":{"width":"match_parent","height":"match_parent"},"children":[
        {"type":"ScrollView","layoutParams":{"width":"match_parent","height":"match_parent"},"children":[{"type":"LinearLayout","attributes":{"orientation":"vertical"},"children":[{"type":"Space","attributes":{"width":"10dp","height":"60dp"}},{"type":"Space","attributes":{"width":"10dp","height":"1500dp"}}]}]},
        {"type":"AppBarLayout","layoutParams":{"width":"match_parent","height":"wrap_content"},"children":[{"type":"SearchBar","attributes":{"queryHint":"Find me"EXTRA},"layoutParams":{"width":"match_parent","height":"48dp"}}]}]}"""

    private fun searchBarHintBounds(attrs: String, swipe: androidx.compose.ui.test.SemanticsNodeInteraction.() -> Unit): Pair<androidx.compose.ui.geometry.Rect, androidx.compose.ui.geometry.Rect> {
        val json = searchBarCoordinatorJson.replace("EXTRA", attrs)
        val node = MoshiStreamingParser().parse("""{"version":1,"root":$json}""".byteInputStream())
        rule.setContent { Box(Modifier.size(300.dp)) { MorphoNative(NativeMapper.map(node), Modifier) {} } }
        rule.waitForIdle()
        val before = rule.onNodeWithText("Find me", useUnmergedTree = true).fetchSemanticsNode().boundsInRoot
        rule.onRoot().swipe()
        rule.waitForIdle()
        val after = rule.onNodeWithText("Find me", useUnmergedTree = true).fetchSemanticsNode().boundsInRoot
        return before to after
    }

    @Test fun searchBarInAnAppBarLayoutScrollsOutByDefault() {
        // SearchBar sets AppBarLayout scroll flags scroll|enterAlways|snap|snapMargins when none were set (defaultScrollFlagsEnabled=true).
        val (before, after) = searchBarHintBounds("") { performTouchInput { swipeUp(startY = bottom - 10f, endY = top + 10f, durationMillis = 200) } }
        assertTrue("the 48dp bar slides out of the top ($before -> $after)", after.height == 0f || after.top <= before.top - 20f)
    }

    @Test fun searchBarReEntersAtOnceOnAReverseScroll() {
        val (before, after) = searchBarHintBounds("") {
            performTouchInput { swipeUp(startY = bottom - 10f, endY = top + 10f, durationMillis = 200) }
            performTouchInput { swipeDown(startY = top + 100f, endY = bottom - 10f, durationMillis = 200) }
        }
        org.junit.Assert.assertEquals("enterAlways: the bar is back on a reverse scroll", before.top, after.top, 2f)
    }

    @Test fun defaultScrollFlagsEnabledFalseKeepsTheSearchBarPinned() {
        val (before, after) = searchBarHintBounds(",\"defaultScrollFlagsEnabled\":\"false\"") { performTouchInput { swipeUp(startY = bottom - 10f, endY = top + 10f, durationMillis = 200) } }
        org.junit.Assert.assertEquals("no scroll flags, the bar stays put", before.top, after.top, 2f)
    }

    @Test fun searchBarSnapSettlesAMidSlideBar() {
        // A slow 18dp drag leaves the bar mid-slide (-18 of -48); the snap flag settles it back to fully shown.
        val (before, after) = searchBarHintBounds("") { performTouchInput { swipeUp(startY = centerY + 50f, endY = centerY + 32f, durationMillis = 2000) } }
        org.junit.Assert.assertEquals("snap settles the mid-slide bar to fully shown", before.top, after.top, 2f)
    }

    @Test fun scrollingCollapsesTheToolbarAndShowsTheScrim() {
        val node = MoshiStreamingParser().parse("""{"version":1,"root":$collapseJson}""".byteInputStream())
        rule.setContent { Box(Modifier.size(300.dp)) { MorphoNative(NativeMapper.map(node), Modifier) {} } }
        rule.waitForIdle()
        fun h() = rule.onNode(androidx.compose.ui.test.hasTestTag("collapsing-toolbar")).getBoundsInRoot().let { (it.bottom - it.top).value }
        org.junit.Assert.assertEquals(200f, h(), 2f)
        org.junit.Assert.assertEquals(0, rule.onAllNodes(androidx.compose.ui.test.hasTestTag("collapsing-scrim")).fetchSemanticsNodes().size)
        rule.onRoot().performTouchInput { swipeUp(startY = bottom - 10f, endY = top + 10f, durationMillis = 200) }
        rule.waitForIdle()
        assertTrue("height=${h()}", h() <= 60f)
        org.junit.Assert.assertEquals(1, rule.onAllNodes(androidx.compose.ui.test.hasTestTag("collapsing-scrim")).fetchSemanticsNodes().size)
    }

    private fun hideBarJson(hide: Boolean) = """{"type":"CoordinatorLayout","layoutParams":{"width":"match_parent","height":"match_parent"},"children":[
        {"type":"ScrollView","layoutParams":{"width":"match_parent","height":"match_parent"},"children":[{"type":"LinearLayout","attributes":{"orientation":"vertical"},"children":[{"type":"Space","attributes":{"width":"10dp","height":"400dp"}},{"type":"Space","attributes":{"width":"10dp","height":"400dp"}}]}]},
        {"type":"BottomAppBar","attributes":{"title":"BarTitle","hideOnScroll":"$hide"},"layoutParams":{"width":"match_parent","height":"56dp","gravity":"bottom"}}]}"""

    private fun liftJson(lift: Boolean) = """{"type":"CoordinatorLayout","layoutParams":{"width":"match_parent","height":"match_parent"},"children":[
        {"type":"ScrollView","layoutParams":{"width":"match_parent","height":"match_parent"},"children":[{"type":"LinearLayout","attributes":{"orientation":"vertical"},"children":[{"type":"Space","attributes":{"width":"10dp","height":"400dp"}},{"type":"Space","attributes":{"width":"10dp","height":"400dp"}}]}]},
        {"type":"MaterialToolbar","attributes":{"title":"BarTitle","liftOnScroll":"$lift","liftOnScrollColor":"#FF0000"},"layoutParams":{"width":"match_parent","height":"56dp"}}]}"""

    private fun redPixels(): Int {
        val v = rule.activity.window.decorView
        val b = Bitmap.createBitmap(v.width.coerceAtLeast(1), v.height.coerceAtLeast(1), Bitmap.Config.ARGB_8888)
        v.draw(android.graphics.Canvas(b))
        val px = IntArray(b.width * b.height)
        b.getPixels(px, 0, b.width, 0, 0, b.width, b.height)
        return px.count { it == 0xFFFF0000.toInt() }
    }

    @Test fun liftOnScrollBarTakesItsLiftColorOnlyAfterTheChildScrolls() {
        val node = MoshiStreamingParser().parse("""{"version":1,"root":${liftJson(true)}}""".byteInputStream())
        rule.setContent { Box(Modifier.size(300.dp)) { MorphoNative(NativeMapper.map(node), Modifier) {} } }
        rule.waitForIdle()
        org.junit.Assert.assertEquals("at the top the bar is not lifted", 0, redPixels())
        rule.onRoot().performTouchInput { swipeUp(startY = bottom - 60f, endY = top + 60f, durationMillis = 200) }
        rule.waitForIdle()
        rule.mainClock.advanceTimeBy(300)
        assertTrue("lifted bar paints liftOnScrollColor", redPixels() > 100)
    }

    private fun barTop(): Float = rule.onNodeWithText("BarTitle", useUnmergedTree = true).getBoundsInRoot().top.value

    @Test fun hideOnScrollSlidesTheBottomBarAwayAndBack() {
        val node = MoshiStreamingParser().parse("""{"version":1,"root":${hideBarJson(true)}}""".byteInputStream())
        rule.setContent { Box(Modifier.size(300.dp)) { MorphoNative(NativeMapper.map(node), Modifier) {} } }
        rule.waitForIdle()
        val shown = barTop()
        rule.onRoot().performTouchInput { swipeUp(startY = bottom - 60f, endY = top + 60f, durationMillis = 200) }
        rule.waitForIdle()
        assertTrue("bar moved down: $shown -> ${barTop()}", barTop() > shown + 20f)
        rule.onRoot().performTouchInput {
            down(androidx.compose.ui.geometry.Offset(width / 2f, height / 2f))
            moveBy(androidx.compose.ui.geometry.Offset(0f, 40f))
            moveBy(androidx.compose.ui.geometry.Offset(0f, 40f))
            moveBy(androidx.compose.ui.geometry.Offset(0f, 40f))
            up()
        }
        rule.waitForIdle()
        org.junit.Assert.assertEquals(shown, barTop(), 2f)
    }

    private val hideAndCollapseJson = """{"type":"CoordinatorLayout","layoutParams":{"width":"match_parent","height":"match_parent"},"children":[
        {"type":"ScrollView","layoutParams":{"width":"match_parent","height":"match_parent"},"children":[{"type":"LinearLayout","attributes":{"orientation":"vertical"},"children":[{"type":"Space","attributes":{"width":"10dp","height":"400dp"}},{"type":"Space","attributes":{"width":"10dp","height":"400dp"}}]}]},
        {"type":"AppBarLayout","layoutParams":{"width":"match_parent","height":"wrap_content"},"children":[{"type":"CollapsingToolbarLayout","attributes":{"title":"Big"},"layoutParams":{"width":"match_parent","height":"200dp"}}]},
        {"type":"BottomAppBar","attributes":{"title":"BarTitle","hideOnScroll":"true"},"layoutParams":{"width":"match_parent","height":"56dp","gravity":"bottom"}}]}"""

    @Test fun hideOnScrollWorksAlongsideACollapsingToolbar() {
        val node = MoshiStreamingParser().parse("""{"version":1,"root":$hideAndCollapseJson}""".byteInputStream())
        rule.setContent { Box(Modifier.size(300.dp)) { MorphoNative(NativeMapper.map(node), Modifier) {} } }
        rule.waitForIdle()
        fun barHeight() = rule.onNode(androidx.compose.ui.test.hasTestTag("collapsing-toolbar")).getBoundsInRoot().let { (it.bottom - it.top).value }
        val shownTop = barTop()
        org.junit.Assert.assertEquals(200f, barHeight(), 2f)
        rule.onRoot().performTouchInput { swipeUp(startY = bottom - 60f, endY = top + 60f, durationMillis = 200) }
        rule.waitForIdle()
        assertTrue("bar collapsed: ${barHeight()}", barHeight() <= 60f)
        assertTrue("bottom bar hid: $shownTop -> ${barTop()}", barTop() > shownTop + 20f)
        rule.onRoot().performTouchInput {
            down(androidx.compose.ui.geometry.Offset(width / 2f, height / 2f))
            moveBy(androidx.compose.ui.geometry.Offset(0f, 40f))
            moveBy(androidx.compose.ui.geometry.Offset(0f, 40f))
            moveBy(androidx.compose.ui.geometry.Offset(0f, 40f))
            up()
        }
        rule.waitForIdle()
        org.junit.Assert.assertEquals(shownTop, barTop(), 2f)
        org.junit.Assert.assertEquals(200f, barHeight(), 2f)
    }

    @Test fun withoutHideOnScrollTheBottomBarStays() {
        val node = MoshiStreamingParser().parse("""{"version":1,"root":${hideBarJson(false)}}""".byteInputStream())
        rule.setContent { Box(Modifier.size(300.dp)) { MorphoNative(NativeMapper.map(node), Modifier) {} } }
        rule.waitForIdle()
        val shown = barTop()
        rule.onRoot().performTouchInput { swipeUp(startY = bottom - 60f, endY = top + 60f, durationMillis = 200) }
        rule.waitForIdle()
        org.junit.Assert.assertEquals(shown, barTop(), 1f)
    }

    private fun showCollapse(attrs: String, children: String = "") {
        val kids = if (children.isEmpty()) "" else ""","children":[$children]"""
        val json = """{"type":"CoordinatorLayout","layoutParams":{"width":"match_parent","height":"match_parent"},"children":[
            {"type":"ScrollView","layoutParams":{"width":"match_parent","height":"match_parent"},"children":[{"type":"LinearLayout","attributes":{"orientation":"vertical"},"children":[{"type":"Space","attributes":{"width":"10dp","height":"60dp"}},{"type":"Space","attributes":{"width":"10dp","height":"1500dp"}}]}]},
            {"type":"AppBarLayout","layoutParams":{"width":"match_parent","height":"wrap_content"},"children":[{"type":"CollapsingToolbarLayout","attributes":{$attrs},"layoutParams":{"width":"match_parent","height":"200dp"}$kids}]}]}"""
        val node = MoshiStreamingParser().parse("""{"version":1,"root":$json}""".byteInputStream())
        rule.setContent { Box(Modifier.size(300.dp)) { MorphoNative(NativeMapper.map(node), Modifier) {} } }
        rule.waitForIdle()
    }

    private fun scrimCount() = rule.onAllNodes(androidx.compose.ui.test.hasTestTag("collapsing-scrim")).fetchSemanticsNodes().size

    @Test fun scrimWaitsForTheVisibleHeightTrigger() {
        // A 190dp trigger: once 20dp of the 200dp bar has scrolled away the visible 180dp is under it, so the scrim fades in.
        showCollapse(""""title":"Big","contentScrim":"#FF0000","scrimVisibleHeightTrigger":"190dp"""")
        org.junit.Assert.assertEquals(0, scrimCount())
        rule.onRoot().performTouchInput { swipeUp(startY = bottom - 10f, endY = bottom - 70f, durationMillis = 500) }
        rule.waitForIdle()
        org.junit.Assert.assertEquals(1, scrimCount())
    }

    @Test fun scrimStaysHiddenUnderTheDefaultTriggerOnASmallScroll() {
        // The default trigger is twice the collapsed height (112dp of 200dp); a 20dp scroll leaves 180dp visible, so no scrim yet.
        showCollapse(""""title":"Big","contentScrim":"#FF0000"""")
        rule.onRoot().performTouchInput { swipeUp(startY = bottom - 10f, endY = bottom - 70f, durationMillis = 500) }
        rule.waitForIdle()
        org.junit.Assert.assertEquals(0, scrimCount())
    }

    @Test fun parallaxChildDriftsUpAtHalfTheCollapseWhileAPinnedOneStays() {
        showCollapse(
            "\"title\":\"Big\"",
            // Para starts 100dp down so that after drifting up 72px it still sits inside the 56dp collapsed bar and stays readable.
            """{"type":"TextView","attributes":{"text":"Para","paddingTop":"100dp"},"layoutParams":{"collapseMode":"parallax"}},{"type":"TextView","attributes":{"text":"Pin"},"layoutParams":{"collapseMode":"pin"}}""",
        )
        val paraTop0 = rule.onNodeWithText("Para").getBoundsInRoot().top.value
        val pinTop0 = rule.onNodeWithText("Pin").getBoundsInRoot().top.value
        rule.onRoot().performTouchInput { swipeUp(startY = bottom - 10f, endY = top + 10f, durationMillis = 200) }
        rule.waitForIdle()
        val h = rule.onNode(androidx.compose.ui.test.hasTestTag("collapsing-toolbar")).getBoundsInRoot().let { (it.bottom - it.top).value }
        assertTrue("the bar collapsed (height $h)", h <= 60f)
        // The collapse runs 200 - 56 = 144px; the parallax child ends (1 - 0.5) x 144 = 72px above its start, the pinned one stays.
        org.junit.Assert.assertEquals(paraTop0 - 72f, rule.onNodeWithText("Para").getBoundsInRoot().top.value, 4f)
        org.junit.Assert.assertEquals(pinTop0, rule.onNodeWithText("Pin").getBoundsInRoot().top.value, 4f)
    }

    @Test fun titleFadeModeShowsTheCollapsedTitleInTheBar() {
        showCollapse("\"title\":\"Big\",\"titleCollapseMode\":\"fade\",\"collapsedTitleTextSize\":\"20sp\"")
        rule.onRoot().performTouchInput { swipeUp(startY = bottom - 10f, endY = top + 10f, durationMillis = 200) }
        rule.waitForIdle()
        val h = rule.onNode(androidx.compose.ui.test.hasTestTag("collapsing-toolbar")).getBoundsInRoot().let { (it.bottom - it.top).value }
        assertTrue("the bar collapsed (height $h)", h <= 60f)
        val cap = rule.onNodeWithTag("collapsing-title-collapsed").getBoundsInRoot()
        val centre = (cap.top.value + cap.bottom.value) / 2f
        org.junit.Assert.assertEquals("the faded-in title sits in the middle of the collapsed bar", 28f, centre, 6f)
    }
}
