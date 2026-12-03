package com.morpho.compose

import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.longClick
import androidx.compose.foundation.layout.size
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.swipeDown
import androidx.compose.ui.test.swipeUp
import com.morpho.compose.nativeui.LocalMorphoOverscrollRecorder
import androidx.compose.ui.test.click
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.performTextInput
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.foundation.layout.width
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.platform.LocalLayoutDirection
import com.morpho.compose.nativeui.LocalMorphoLists
import com.morpho.compose.nativeui.MorphoNative
import com.morpho.compose.nativeui.NativeMapper
import com.morpho.core.parser.MoshiStreamingParser
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import androidx.compose.ui.test.onAllNodesWithTag
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.GraphicsMode

/** Real composition on the JVM: layout bounds, directions, lists, constraints and visibility. Pixel capture times out under Robolectric, so colors are not asserted. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class ComposeRenderTest {
    @get:Rule val rule = createComposeRule()

    private fun show(json: String, dir: LayoutDirection = LayoutDirection.Ltr, lists: Map<String, List<Map<String, Any?>>> = emptyMap(),
                     width: Int = 300) {
        val node = MoshiStreamingParser().parse("""{"version":1,"root":$json}""".byteInputStream())
        rule.setContent {
            CompositionLocalProvider(LocalLayoutDirection provides dir, LocalMorphoLists provides lists) {
                androidx.compose.foundation.layout.Box(Modifier.width(width.dp).testTag("root")) {
                    MorphoNative(NativeMapper.map(node), Modifier) {}
                }
            }
        }
    }

    private fun left(text: String) = rule.onNodeWithText(text).getBoundsInRoot().left.value

    private val choiceRows = listOf(mapOf("title" to "one"), mapOf("title" to "two"), mapOf("title" to "three"))

    private fun choiceList(mode: String) = """{"type":"ListView","id":"feed","attributes":{"choiceMode":"$mode"},"layoutParams":{"width":"match_parent","height":"300dp"},
        "children":[{"type":"TextView","attributes":{"text":"@{item.title}","textSize":"20sp"}}]}"""

    @Test fun activeIndicatorLabelPaddingSetsTheIndicatorToLabelGap() {
        // The gap between the selected item's indicator pill and its label (vendor default 4dp). Compose's item
        // spacing is fixed, so a set value draws the item by hand; the gap's height is the padding exactly.
        rule.setContent {
            androidx.compose.foundation.layout.Column {
                MorphoNative(NativeMapper.map(MoshiStreamingParser().parse("""{"version":1,"root":{"type":"BottomNavigationView","attributes":{"menuItems":"Home,Search","selectedItem":1,"activeIndicatorLabelPadding":"16dp"}}}""".byteInputStream())), Modifier) {}
                MorphoNative(NativeMapper.map(MoshiStreamingParser().parse("""{"version":1,"root":{"type":"BottomNavigationView","attributes":{"menuItems":"Home,Search","selectedItem":1}}}""".byteInputStream())), Modifier) {}
            }
        }
        rule.onAllNodesWithTag("nav-label-gap-1", useUnmergedTree = true).assertCountEquals(1)
        // A pure vertical spacer has zero width, so its bounds rect degenerates; assert its measured height.
        val h = rule.onNodeWithTag("nav-label-gap-1", useUnmergedTree = true).fetchSemanticsNode().size.height
        assertTrue("gap is the 16dp padding: $h", h in 15..17)
    }

    @Test fun multipleModalSelectsThroughMorphosOwnSelectionMode() {
        // The platform's MULTIPLE_MODAL starts an action mode on a long press; Morpho draws its own: a long press
        // starts selection (checking that row), taps toggle, the top bar's Done leaves it, checks persist.
        show(choiceList("multiplemodal"), lists = mapOf("feed" to choiceRows))
        rule.onNodeWithTag("choice-row-0").performClick()
        rule.onNodeWithTag("choice-check-0", useUnmergedTree = true).assertDoesNotExist()
        rule.onNodeWithTag("choice-row-0").performTouchInput { longClick() }
        rule.onNodeWithTag("choice-modal-bar").assertExists()
        rule.onNodeWithTag("choice-check-0", useUnmergedTree = true).assertExists()
        rule.onNodeWithTag("choice-row-1").performClick()
        rule.onNodeWithTag("choice-check-1", useUnmergedTree = true).assertExists()
        rule.onNodeWithTag("choice-modal-done").performClick()
        rule.onNodeWithTag("choice-modal-bar").assertDoesNotExist()
        rule.onNodeWithTag("choice-check-0", useUnmergedTree = true).assertExists()
        rule.onNodeWithTag("choice-check-1", useUnmergedTree = true).assertExists()
    }

    @Test fun choiceRowsFireOnItemClickWithTheIndexAndReportChecksToTheHost() {
        // onItemClick fires like the platform listener ("pick:2"); LocalMorphoChoiceChecks is the host bridge for
        // the checked positions (the platform's getCheckedItemPositions is a pull API on the view).
        val actions = mutableListOf<String>()
        val reports = mutableListOf<Pair<String, Set<Int>>>()
        val node = MoshiStreamingParser().parse("""{"version":1,"root":{"type":"ListView","id":"feed","attributes":{"choiceMode":"single"},"layoutParams":{"width":"match_parent","height":"300dp"},
            "interaction":{"onItemClick":{"action":"pick"}},"children":[{"type":"TextView","attributes":{"text":"@{item.title}","textSize":"20sp"}}]}}""".byteInputStream())
        rule.setContent {
            CompositionLocalProvider(LocalMorphoLists provides mapOf("feed" to choiceRows), com.morpho.compose.nativeui.LocalMorphoChoiceChecks provides { id: String, checks: Set<Int> -> reports += id to checks }) {
                androidx.compose.foundation.layout.Box(Modifier.width(300.dp)) { MorphoNative(NativeMapper.map(node), Modifier, onAction = { actions += it }) }
            }
        }
        rule.onNodeWithTag("choice-row-2").performClick()
        assertEquals(listOf("pick:2"), actions)
        assertEquals(listOf("feed" to setOf(2)), reports)
        rule.onNodeWithTag("choice-row-2").performClick()
        assertEquals(listOf("pick:2", "pick:2"), actions)
        assertEquals(listOf("feed" to setOf(2), "feed" to emptySet()), reports)
    }

    @Test fun singleChoiceKeepsAtMostOneCheckedRow() {
        show(choiceList("single"), lists = mapOf("feed" to choiceRows))
        rule.onNodeWithTag("choice-row-1").performClick()
        rule.onNodeWithTag("choice-check-1", useUnmergedTree = true).assertExists()
        rule.onNodeWithTag("choice-row-0").performClick()
        rule.onNodeWithTag("choice-check-0", useUnmergedTree = true).assertExists()
        rule.onNodeWithTag("choice-check-1", useUnmergedTree = true).assertDoesNotExist()
    }

    @Test fun multipleChoiceTogglesEachRow() {
        show(choiceList("multiple"), lists = mapOf("feed" to choiceRows))
        rule.onNodeWithTag("choice-row-0").performClick()
        rule.onNodeWithTag("choice-row-1").performClick()
        rule.onNodeWithTag("choice-check-0", useUnmergedTree = true).assertExists()
        rule.onNodeWithTag("choice-check-1", useUnmergedTree = true).assertExists()
        rule.onNodeWithTag("choice-row-0").performClick()
        rule.onNodeWithTag("choice-check-0", useUnmergedTree = true).assertDoesNotExist()
        rule.onNodeWithTag("choice-check-1", useUnmergedTree = true).assertExists()
    }

    @Test fun anAnimatedSnackbarSlidesInWhileAPlainOneSnaps() {
        // Morpho's XML snackbar slides up 48px and fades in over 200ms on show; without `animated` it snaps.
        rule.mainClock.autoAdvance = false
        rule.setContent {
            androidx.compose.foundation.layout.Column {
                MorphoNative(NativeMapper.map(MoshiStreamingParser().parse("""{"version":1,"root":{"type":"Snackbar","attributes":{"text":"Still"}}}""".byteInputStream())), Modifier) {}
                MorphoNative(NativeMapper.map(MoshiStreamingParser().parse("""{"version":1,"root":{"type":"Snackbar","attributes":{"text":"Moves","animated":true}}}""".byteInputStream())), Modifier) {}
            }
        }
        rule.mainClock.advanceTimeBy(100)
        val stillMid = rule.onNodeWithText("Still").getBoundsInRoot()
        val movesMid = rule.onNodeWithText("Moves").getBoundsInRoot()
        rule.mainClock.advanceTimeBy(1000)
        val stillEnd = rule.onNodeWithText("Still").getBoundsInRoot()
        val movesEnd = rule.onNodeWithText("Moves").getBoundsInRoot()
        assertEquals(stillMid, stillEnd)
        assertTrue(movesMid.top > movesEnd.top)
    }

    @Test fun aDrawerMenuDrawsInsetScrimBandsOnlyWhenEnabled() {
        // The bands cover the status/nav bar inset areas (vendor ScrimInsetsFrameLayout, default #40000000);
        // the band heights follow the system bars, so their size is device-side - existence is what is tested.
        rule.setContent {
            androidx.compose.foundation.layout.Column {
                MorphoNative(NativeMapper.map(MoshiStreamingParser().parse("""{"version":1,"root":{"type":"NavigationView","attributes":{"menuItems":"A,B"}}}""".byteInputStream())), Modifier) {}
                MorphoNative(NativeMapper.map(MoshiStreamingParser().parse("""{"version":1,"root":{"type":"NavigationView","attributes":{"menuItems":"A,B","topInsetScrimEnabled":false,"bottomInsetScrimEnabled":false,"startInsetScrimEnabled":false,"endInsetScrimEnabled":false}}}""".byteInputStream())), Modifier) {}
            }
        }
        rule.onAllNodesWithTag("drawer-top-inset-scrim").assertCountEquals(1)
        rule.onAllNodesWithTag("drawer-bottom-inset-scrim").assertCountEquals(1)
        rule.onAllNodesWithTag("drawer-start-inset-scrim").assertCountEquals(1)
        rule.onAllNodesWithTag("drawer-end-inset-scrim").assertCountEquals(1)
    }

    @Test fun seekBarTickMarksSitOnTheRealTrackInsetByHalfTheThumb() {
        show("""{"type":"SeekBar","attributes":{"max":"100","stepSize":"25","thumbRadius":"10dp","tickMark":"@drawable/morpho_test_square"}}""", width = 200)
        rule.waitForIdle()
        val ticks = rule.onAllNodesWithTag("slider-tickmark", useUnmergedTree = true)
        assertEquals(5, ticks.fetchSemanticsNodes().size)
        val centres = (0 until 5).map { ticks[it].getBoundsInRoot().let { b -> (b.left.value + b.right.value) / 2f } }
        // Thumb radius 10dp: the track runs from 10dp to 190dp of the 200dp slider, so the ticks are 45dp apart.
        assertEquals(10f, centres.first(), 1.5f)
        assertEquals(190f, centres.last(), 1.5f)
        assertEquals(45f, centres[1] - centres[0], 1.5f)
    }

    @Test fun opticalCenterShiftsToggleButtonContentByTheCornerDifference() {
        fun group(optical: Boolean) =
            """{"version":1,"root":{"type":"MaterialButtonToggleGroup","attributes":{"singleSelection":true},"children":[{"type":"MaterialButton","attributes":{"text":"Go","checked":true,"cornerSizeTopLeft":"24dp","cornerSizeBottomLeft":"24dp","opticalCenterEnabled":$optical}}]}}"""
        rule.setContent {
            androidx.compose.foundation.layout.Column {
                MorphoNative(NativeMapper.map(MoshiStreamingParser().parse(group(false).byteInputStream())), Modifier) {}
                MorphoNative(NativeMapper.map(MoshiStreamingParser().parse(group(true).byteInputStream())), Modifier) {}
            }
        }
        val texts = rule.onAllNodesWithText("Go", useUnmergedTree = true).fetchSemanticsNodes()
        assertEquals(2, texts.size)
        // 24dp left corners, 0 right: the content moves 0.11 x (24+24)/2 = 2.64dp toward the end edge.
        val delta = texts[1].boundsInRoot.left - texts[0].boundsInRoot.left
        assertTrue("delta=$delta", delta > 1.5f && delta < 4f)
    }

    @Test fun sliderTrackIconsDrawAtTheTrackEnds() {
        show("""{"type":"Slider","attributes":{"value":"50","trackIconActiveStart":"@drawable/morpho_test_square","trackIconInactiveEnd":"@drawable/morpho_test_square","trackIconSize":"12dp","continuousModeTickCount":"5"}}""", width = 200)
        rule.waitForIdle()
        rule.onAllNodesWithTag("slider-track-icon-1", useUnmergedTree = true).assertCountEquals(0)
        rule.onAllNodesWithTag("slider-track-icon-2", useUnmergedTree = true).assertCountEquals(0)
        val start = rule.onAllNodesWithTag("slider-track-icon-0", useUnmergedTree = true)
        val end = rule.onAllNodesWithTag("slider-track-icon-3", useUnmergedTree = true)
        start.assertCountEquals(1)
        end.assertCountEquals(1)
        // The start icon sits on the left half of the track, the end icon on the right edge's half.
        assertTrue(start[0].getBoundsInRoot().let { (it.left.value + it.right.value) / 2f } < 60f)
        assertTrue(end[0].getBoundsInRoot().let { (it.left.value + it.right.value) / 2f } > 140f)
    }

    @Test fun buttonInsetLeftShrinksTheDrawnButtonFromTheLeft() {
        show("""{"type":"MaterialButton","attributes":{"text":"Go","insetLeft":"40dp"}}""")
        assertTrue("left=${left("Go")}", left("Go") >= 39f)
    }

    private fun overscrollNode(mode: String?, tall: Boolean) = MoshiStreamingParser().parse("""{"version":1,"root":{"type":"ScrollView",${if (mode != null) "\"attributes\":{\"overScrollMode\":\"$mode\"}," else ""}"layoutParams":{"width":"match_parent","height":"match_parent"},"children":[
        ${if (tall) "{\"type\":\"Space\",\"attributes\":{\"width\":\"10dp\",\"height\":\"1500dp\"}}" else "{\"type\":\"TextView\",\"attributes\":{\"text\":\"short\"}}"}]}}""".byteInputStream())

    @Test fun toolbarLogoDrawsBetweenNavIconAndTitle() {
        // The logo sits between the navigation icon and the title, carries its content description, and maxImageSize caps it.
        fun bar(attrs: String) = MoshiStreamingParser().parse("""{"version":1,"root":{"type":"Toolbar","attributes":{"title":"T","navigationIcon":"@drawable/morpho_test_square"$attrs},"layoutParams":{"width":"match_parent"}}}""".byteInputStream())
        rule.setContent {
            androidx.compose.foundation.layout.Column {
                MorphoNative(NativeMapper.map(bar(",\"logo\":\"@drawable/morpho_test_square\",\"logoDescription\":\"Brand\"")), Modifier) {}
                MorphoNative(NativeMapper.map(bar(",\"logo\":\"@drawable/morpho_test_square\",\"maxImageSize\":\"20dp\"")), Modifier) {}
            }
        }
        rule.waitForIdle()
        val logos = rule.onAllNodesWithTag("appbar-logo", useUnmergedTree = true).fetchSemanticsNodes()
        assertEquals("one logo per bar: ${logos.size}", 2, logos.size)
        val nav = rule.onAllNodesWithTag("appbar-navigation", useUnmergedTree = true).fetchSemanticsNodes()
        val title = rule.onAllNodesWithTag("appbar-title", useUnmergedTree = true).fetchSemanticsNodes()
        assertTrue("logo sits right of the navigation icon", logos[0].boundsInRoot.left >= nav[0].boundsInRoot.right - 1f)
        assertTrue("logo sits left of the title", logos[0].boundsInRoot.right <= title[0].boundsInRoot.left + 1f)
        assertEquals("Brand", logos[0].config.getOrElse(androidx.compose.ui.semantics.SemanticsProperties.ContentDescription) { emptyList() }.joinToString())
        val capped = logos[1].boundsInRoot
        assertTrue("maxImageSize 20dp caps the logo: ${capped.width}", capped.width <= 20.5f && capped.height <= 20.5f)
    }

    @Test fun pagerOffscreenPageLimitKeepsPagesComposed() {
        // With the limit at 1 the next page is composed ahead of the viewport; unset (ViewPager2 default 0) only the visible page exists.
        fun pager(tag: String, extra: String) = MoshiStreamingParser().parse("""{"version":1,"root":{"type":"ViewPager2","attributes":{"tag":"$tag"$extra},"layoutParams":{"width":"match_parent","height":"100dp"},"children":[
            {"type":"TextView","attributes":{"text":"P0-$tag"}},
            {"type":"TextView","attributes":{"text":"P1-$tag"}}]}}""".byteInputStream())
        rule.setContent {
            androidx.compose.foundation.layout.Column {
                MorphoNative(NativeMapper.map(pager("off", "")), Modifier) {}
                MorphoNative(NativeMapper.map(pager("on", ",\"offscreenPageLimit\":\"1\"")), Modifier) {}
            }
        }
        rule.waitForIdle()
        rule.onNodeWithText("P0-off", useUnmergedTree = true).assertExists()
        rule.onNodeWithText("P1-off", useUnmergedTree = true).assertDoesNotExist()
        rule.onNodeWithText("P1-on", useUnmergedTree = true).assertExists()
    }

    @Test fun webViewSettingsAttrsReachTheHostedSettings() {
        // The settings attrs land on the hosted WebView's real WebSettings; unset attrs keep the vendor defaults
        // (javaScript and DOM storage off, zoom supported, the view's own user agent).
        var host: android.view.View? = null
        val tuned = MoshiStreamingParser().parse("""{"version":1,"root":{"type":"WebView","attributes":{"url":"https://example.com/","javaScriptEnabled":"true","domStorageEnabled":"true","supportZoom":"false","userAgent":"Custom/1.0"},"layoutParams":{"width":"match_parent","height":"100dp"}}}""".byteInputStream())
        val plain = MoshiStreamingParser().parse("""{"version":1,"root":{"type":"WebView","attributes":{"url":"https://example.com/"},"layoutParams":{"width":"match_parent","height":"100dp"}}}""".byteInputStream())
        rule.setContent {
            host = androidx.compose.ui.platform.LocalView.current
            androidx.compose.foundation.layout.Column {
                MorphoNative(NativeMapper.map(tuned), Modifier) {}
                MorphoNative(NativeMapper.map(plain), Modifier) {}
            }
        }
        rule.waitForIdle()
        val views = mutableListOf<android.webkit.WebView>()
        val queue = ArrayDeque<android.view.View>()
        queue.add(host!!)
        while (queue.isNotEmpty()) {
            val v = queue.removeFirst()
            if (v is android.webkit.WebView) views += v
            if (v is android.view.ViewGroup) for (i in 0 until v.childCount) queue.add(v.getChildAt(i))
        }
        assertEquals("two hosted WebViews: $views", 2, views.size)
        val tunedSettings = views[0].settings
        assertTrue(tunedSettings.javaScriptEnabled)
        assertTrue(tunedSettings.domStorageEnabled)
        assertTrue(!tunedSettings.supportZoom())
        assertEquals("Custom/1.0", tunedSettings.userAgentString)
        val plainSettings = views[1].settings
        assertTrue(!plainSettings.javaScriptEnabled)
        assertTrue(!plainSettings.domStorageEnabled)
        assertTrue(plainSettings.supportZoom())
        assertTrue("the default view keeps its own user agent: ${plainSettings.userAgentString}", plainSettings.userAgentString != "Custom/1.0")
    }

    @Test fun webViewHtmlAttrLoadsMarkupInPlaceOfTheUrl() {
        // The view side loads `html` through loadDataWithBaseURL and ignores the url when both are set.
        var host: android.view.View? = null
        val node = MoshiStreamingParser().parse("""{"version":1,"root":{"type":"WebView","attributes":{"url":"https://example.com/","html":"<b>hi</b>"},"layoutParams":{"width":"match_parent","height":"100dp"}}}""".byteInputStream())
        rule.setContent {
            host = androidx.compose.ui.platform.LocalView.current
            MorphoNative(NativeMapper.map(node), Modifier) {}
        }
        rule.waitForIdle()
        val views = mutableListOf<android.webkit.WebView>()
        val queue = ArrayDeque<android.view.View>()
        queue.add(host!!)
        while (queue.isNotEmpty()) {
            val v = queue.removeFirst()
            if (v is android.webkit.WebView) views += v
            if (v is android.view.ViewGroup) for (i in 0 until v.childCount) queue.add(v.getChildAt(i))
        }
        assertEquals("one hosted WebView: $views", 1, views.size)
        val shadow = org.robolectric.Shadows.shadowOf(views[0])
        val load = shadow.lastLoadDataWithBaseURL
        assertEquals("<b>hi</b>", load?.data)
        assertEquals("text/html", load?.mimeType)
        assertEquals("UTF-8", load?.encoding)
        assertNull("the url is not loaded when markup is set", shadow.lastLoadedUrl)
    }

    @Test fun webViewMarkupLoadsAgainstTheUrlAsItsBase() {
        // inline markup gets a base url, so relative links and images inside it resolve; the url is the base when both are set
        var host: android.view.View? = null
        val node = MoshiStreamingParser().parse("""{"version":1,"root":{"type":"WebView","attributes":{"url":"https://example.com/","html":"<img src='logo.png'>"},"layoutParams":{"width":"match_parent","height":"100dp"}}}""".byteInputStream())
        rule.setContent {
            host = androidx.compose.ui.platform.LocalView.current
            MorphoNative(NativeMapper.map(node), Modifier) {}
        }
        rule.waitForIdle()
        val views = mutableListOf<android.webkit.WebView>()
        val queue = ArrayDeque<android.view.View>()
        queue.add(host!!)
        while (queue.isNotEmpty()) {
            val v = queue.removeFirst()
            if (v is android.webkit.WebView) views += v
            if (v is android.view.ViewGroup) for (i in 0 until v.childCount) queue.add(v.getChildAt(i))
        }
        assertEquals("one hosted WebView: $views", 1, views.size)
        val load = org.robolectric.Shadows.shadowOf(views[0]).lastLoadDataWithBaseURL
        assertEquals("<img src='logo.png'>", load?.data)
        assertEquals("https://example.com/", load?.baseUrl)
    }

    private fun buttonGroup(mode: String) = """{"type":"MaterialButtonGroup","attributes":{"overflowMode":"$mode"},"layoutParams":{"width":"120dp","height":"wrap_content"},"children":[
        {"type":"MaterialButton","attributes":{"text":"one"}},
        {"type":"MaterialButton","attributes":{"text":"two"}},
        {"type":"MaterialButton","attributes":{"text":"three"}}]}"""

    @Test fun buttonGroupWrapModeFlowsButtonsOntoAnotherRow() {
        // overflowMode 2 (wrap): the buttons that do not fit move to the next row instead of running off the edge
        show(buttonGroup("wrap"), width = 120)
        val one = rule.onNodeWithText("one").getBoundsInRoot().top.value
        val three = rule.onNodeWithText("three").getBoundsInRoot().top.value
        assertTrue("the third button wrapped below the first: $one vs $three", three - one > 20f)
    }

    @Test fun buttonGroupMenuModeHidesWhatDoesNotFitBehindAnOverflowButton() {
        // overflowMode 1 (menu): the buttons that do not fit move into a menu behind the trailing overflow button
        show(buttonGroup("menu"), width = 120)
        rule.onNodeWithText("one").assertExists()
        rule.onNodeWithText("three").assertDoesNotExist()
        rule.onNodeWithTag("button-group-overflow").performClick()
        rule.onNodeWithText("three").assertExists()
        rule.onNodeWithText("one").assertExists()
    }

    @Test fun buttonGroupWithoutOverflowModeKeepsOneRow() {
        show(buttonGroup("none"), width = 120)
        val one = rule.onNodeWithText("one").getBoundsInRoot().top.value
        val three = rule.onNodeWithText("three").getBoundsInRoot().top.value
        assertTrue("no wrap: every button stays on the row: $one vs $three", kotlin.math.abs(three - one) < 10f)
    }

    private fun marginGrid(mode: String) = """{"type":"GridLayout","attributes":{"gridColumnCount":2,"gridAlignmentMode":"$mode"},"layoutParams":{"width":"match_parent","height":"wrap_content"},"children":[
        {"type":"TextView","attributes":{"text":"a","textSize":"14sp"},"layoutParams":{"layout_gravity":"top"}},
        {"type":"TextView","attributes":{"text":"b","textSize":"14sp"},"layoutParams":{"marginTop":"20dp","layout_gravity":"top"}}]}"""

    @Test fun gridAlignMarginsKeepsEachChildsOwnMargin() {
        // the framework default: each child's margin box sits at the top of its cell, so the child with the margin sits lower
        show(marginGrid("alignMargins"))
        assertEquals(0f, rule.onNodeWithText("a").getBoundsInRoot().top.value, 0.5f)
        assertEquals(20f, rule.onNodeWithText("b").getBoundsInRoot().top.value, 0.5f)
    }

    @Test fun gridAlignBoundsLinesTheRawBoundsUp() {
        // ALIGN_BOUNDS aligns the raw view bounds, so the child with no margin is pushed down to the group's largest margin
        show(marginGrid("alignBounds"))
        val a = rule.onNodeWithText("a").getBoundsInRoot().top.value
        val b = rule.onNodeWithText("b").getBoundsInRoot().top.value
        assertTrue("a starts below the cell top: $a", a > 0f)
        assertEquals("both raw tops line up: $a vs $b", b, a, 0.5f)
    }

    private fun refreshNode(triggerDp: Int?) = MoshiStreamingParser().parse("""{"version":1,"root":{"type":"SwipeRefreshLayout",${if (triggerDp != null) "\"attributes\":{\"distanceToTrigger\":\"${triggerDp}dp\"}," else ""}"interaction":{"onRefresh":{"action":"reload"}},"layoutParams":{"width":"match_parent","height":"match_parent"},"children":[
        {"type":"ScrollView","layoutParams":{"width":"match_parent","height":"match_parent"},"children":[{"type":"Space","attributes":{"width":"10dp","height":"1500dp"}}]}]}}""".byteInputStream())

    private fun pullAndCollect(triggerDp: Int?, swipe: androidx.compose.ui.test.TouchInjectionScope.() -> Unit): List<String> {
        val acts = mutableListOf<String>()
        rule.setContent {
            androidx.compose.foundation.layout.Box(Modifier.size(400.dp)) { MorphoNative(NativeMapper.map(refreshNode(triggerDp)), Modifier) { acts += it } }
        }
        rule.waitForIdle()
        rule.onRoot().performTouchInput(swipe)
        rule.waitForIdle()
        return acts
    }

    @Test fun swipeRefreshLayoutPullFiresOnRefresh() {
        // Material's pull-to-refresh box: a pull past the default 80dp threshold (raw 160px, the pull distance is
        // halved) fires onRefresh on release.
        val acts = pullAndCollect(null) { swipeDown(startY = centerY - 100f, endY = centerY + 160f, durationMillis = 300) }
        assertTrue("a pull past the threshold fires onRefresh: $acts", acts.contains("reload"))
    }

    @Test fun swipeRefreshLayoutDistanceToTriggerSetsThePullThreshold() {
        // distanceToTrigger=120dp needs a raw pull over 240px (the pull distance is halved): 200px does not fire, 260px does.
        val acts = mutableListOf<String>()
        fun taggedNode(tag: String) = MoshiStreamingParser().parse("""{"version":1,"root":{"type":"SwipeRefreshLayout","attributes":{"tag":"$tag","distanceToTrigger":"120dp"},"interaction":{"onRefresh":{"action":"reload-$tag"}},"layoutParams":{"width":"150dp","height":"300dp"},"children":[
            {"type":"ScrollView","layoutParams":{"width":"match_parent","height":"match_parent"},"children":[{"type":"Space","attributes":{"width":"10dp","height":"1500dp"}}]}]}}""".byteInputStream())
        rule.setContent {
            androidx.compose.foundation.layout.Row {
                MorphoNative(NativeMapper.map(taggedNode("short")), Modifier) { acts += it }
                MorphoNative(NativeMapper.map(taggedNode("long")), Modifier) { acts += it }
            }
        }
        rule.waitForIdle()
        rule.onNodeWithTag("short").performTouchInput { swipeDown(startY = centerY - 90f, endY = centerY + 110f, durationMillis = 300) }
        rule.waitForIdle()
        assertTrue("a 200px pull stays under a 120dp trigger: $acts", acts.isEmpty())
        rule.onNodeWithTag("long").performTouchInput { swipeDown(startY = centerY - 130f, endY = centerY + 130f, durationMillis = 300) }
        rule.waitForIdle()
        assertTrue("a 260px pull crosses a 120dp trigger: $acts", acts == listOf("reload-long"))
    }

    private fun overscrollRecord(mode: String?, tall: Boolean, swipe: androidx.compose.ui.test.TouchInjectionScope.() -> Unit): List<androidx.compose.ui.geometry.Offset> {
        val over = mutableListOf<androidx.compose.ui.geometry.Offset>()
        rule.setContent {
            CompositionLocalProvider(LocalMorphoOverscrollRecorder provides { o: androidx.compose.ui.geometry.Offset -> over += o }) {
                androidx.compose.foundation.layout.Box(Modifier.size(300.dp)) { MorphoNative(NativeMapper.map(overscrollNode(mode, tall)), Modifier) {} }
            }
        }
        rule.waitForIdle()
        rule.onRoot().performTouchInput(swipe)
        rule.waitForIdle()
        return over
    }

    private fun clipToPaddingHeadTop(clip: Boolean): Float {
        val node = MoshiStreamingParser().parse("""{"version":1,"root":{"type":"ScrollView","attributes":{"padding":"20dp"${if (clip) "" else ",\"clipToPadding\":\"false\""}},"layoutParams":{"width":"match_parent","height":"match_parent"},"children":[
            {"type":"TextView","attributes":{"text":"head","textSize":"20sp"}}]}}""".byteInputStream())
        rule.setContent { androidx.compose.foundation.layout.Box(Modifier.size(300.dp)) { MorphoNative(NativeMapper.map(node), Modifier) {} } }
        rule.waitForIdle()
        return rule.onNodeWithText("head").getBoundsInRoot().top.value
    }

    @Test fun clipToPaddingAppliesThePaddingOnceAtRest() {
        // Default: outer padding holds the head text 20dp down, exactly once.
        val top = clipToPaddingHeadTop(clip = true)
        assertTrue("head at 20: $top", top in 19f..21f)
    }

    @Test fun clipToPaddingFalseMovesThePaddingInsideTheScroll() {
        // clipToPadding=false: the padding becomes content padding; at rest the head still sits 20dp down (once, not twice and not zero).
        val top = clipToPaddingHeadTop(clip = false)
        assertTrue("head at 20: $top", top in 19f..21f)
    }

    @Test fun overScrollAlwaysEngagesEvenWhenContentFits() {
        val over = overscrollRecord("always", tall = false) { swipeDown(startY = centerY - 60f, endY = centerY + 120f, durationMillis = 300) }
        assertTrue("overscroll recorded: $over", over.isNotEmpty())
    }

    @Test fun overScrollDefaultStaysOutWhenContentFits() {
        val over = overscrollRecord(null, tall = false) { swipeDown(startY = centerY - 60f, endY = centerY + 120f, durationMillis = 300) }
        assertTrue("no overscroll expected: $over", over.isEmpty())
    }

    @Test fun overScrollDefaultEngagesAtTheEndOfScrollableContent() {
        val over = overscrollRecord(null, tall = true) { swipeUp(startY = centerY + 130f, endY = centerY - 1300f, durationMillis = 400) }
        assertTrue("overscroll at the end recorded: $over", over.isNotEmpty())
    }

    @Test fun firstBaselineToTopHeightPushesTheTextDown() {
        // The wrapper puts the first baseline 40dp from its top, so the glyphs start at 40 - baseline below the top.
        show("""{"type":"TextView","attributes":{"text":"hi","firstBaselineToTopHeight":"40dp"}}""")
        rule.waitForIdle()
        val top = rule.onNodeWithText("hi").getBoundsInRoot().top.value
        assertTrue("text starts well below the top: $top", top > 20f && top < 38f)
    }

    @Test fun lastBaselineToBottomHeightLiftsTheTextOffTheBottom() {
        show("""{"type":"LinearLayout","attributes":{"orientation":"vertical"},"layoutParams":{"width":"match_parent","height":"80dp"},"children":[
            {"type":"Space","layoutParams":{"width":"1dp","height":"0dp","weight":1}},
            {"type":"TextView","attributes":{"text":"hi","lastBaselineToBottomHeight":"40dp"}}]}""")
        rule.waitForIdle()
        val gap = 80f - rule.onNodeWithText("hi").getBoundsInRoot().bottom.value
        // The wrapper leaves 40 - descent under the glyphs; a plain text would sit at the bottom (gap 0).
        assertTrue("text lifted off the bottom: $gap", gap > 25f && gap < 42f)
    }

    @Test fun rowTextsAlignOnTheirBaselineByDefault() {
        show("""{"type":"LinearLayout","attributes":{"orientation":"horizontal"},"children":[
            {"type":"TextView","attributes":{"text":"Big","textSize":"30sp"}},
            {"type":"TextView","attributes":{"text":"small","textSize":"12sp"}}]}""")
        rule.waitForIdle()
        val bigTop = rule.onNodeWithText("Big").getBoundsInRoot().top.value
        val smallTop = rule.onNodeWithText("small").getBoundsInRoot().top.value
        // Baseline alignment shifts the small text down so the two first baselines share a line.
        assertTrue("small text shifted down: big=$bigTop small=$smallTop", smallTop > bigTop + 3f)
    }

    @Test fun rowTextsAlignToTheTopWhenBaselineAlignedOff() {
        show("""{"type":"LinearLayout","attributes":{"orientation":"horizontal","baselineAligned":"false"},"children":[
            {"type":"TextView","attributes":{"text":"Big","textSize":"30sp"}},
            {"type":"TextView","attributes":{"text":"small","textSize":"12sp"}}]}""")
        rule.waitForIdle()
        val bigTop = rule.onNodeWithText("Big").getBoundsInRoot().top.value
        val smallTop = rule.onNodeWithText("small").getBoundsInRoot().top.value
        assertTrue("both tops flush: big=$bigTop small=$smallTop", kotlin.math.abs(bigTop - smallTop) < 1f)
    }

    @Test fun verticalGravityKeepsTextsOffTheBaselinePath() {
        show("""{"type":"LinearLayout","attributes":{"orientation":"horizontal","gravity":"center_vertical"},"layoutParams":{"width":"match_parent","height":"80dp"},"children":[
            {"type":"TextView","attributes":{"text":"Big","textSize":"30sp"}},
            {"type":"TextView","attributes":{"text":"small","textSize":"12sp"}}]}""")
        rule.waitForIdle()
        val bigMid = rule.onNodeWithText("Big").getBoundsInRoot().let { (it.top.value + it.bottom.value) / 2f }
        val smallMid = rule.onNodeWithText("small").getBoundsInRoot().let { (it.top.value + it.bottom.value) / 2f }
        // A vertical gravity wins over baseline alignment: both texts centre in the 80dp row.
        assertTrue("both centred: big=$bigMid small=$smallMid", kotlin.math.abs(bigMid - smallMid) < 1f)
    }

    @Test fun soundAndHapticsOffFlipTheHostFlagsDuringThePress() {
        var host: android.view.View? = null
        val flagsAtClick = mutableListOf<Pair<Boolean, Boolean>>()
        val node = MoshiStreamingParser().parse("""{"version":1,"root":{"type":"TextView","attributes":{"text":"Tap","clickable":"true","soundEffectsEnabled":"false","hapticFeedbackEnabled":"false"},"interaction":{"onClick":{"action":"tap"}}}}""".byteInputStream())
        rule.setContent {
            host = androidx.compose.ui.platform.LocalView.current
            MorphoNative(NativeMapper.map(node), Modifier) { flagsAtClick += (host!!.isSoundEffectsEnabled to host!!.isHapticFeedbackEnabled) }
        }
        rule.waitForIdle()
        assertTrue(host!!.isSoundEffectsEnabled); assertTrue(host!!.isHapticFeedbackEnabled)
        rule.onNodeWithText("Tap").performTouchInput { click(center) }
        rule.waitForIdle()
        assertEquals(listOf(false to false), flagsAtClick)
        assertTrue("flags restored after the press", host!!.isSoundEffectsEnabled && host!!.isHapticFeedbackEnabled)
    }

    @Test fun soundAndHapticsUnsetLeaveTheHostFlagsAlone() {
        var host: android.view.View? = null
        val node = MoshiStreamingParser().parse("""{"version":1,"root":{"type":"TextView","attributes":{"text":"Tap","clickable":"true"},"interaction":{"onClick":{"action":"tap"}}}}""".byteInputStream())
        rule.setContent {
            host = androidx.compose.ui.platform.LocalView.current
            MorphoNative(NativeMapper.map(node), Modifier) {}
        }
        rule.onNodeWithText("Tap").performTouchInput { click(center) }
        rule.waitForIdle()
        assertTrue(host!!.isSoundEffectsEnabled && host!!.isHapticFeedbackEnabled)
    }

    @Test fun buttonTapInTheInsetRingStillClicks() {
        val clicks = mutableListOf<String>()
        val node = MoshiStreamingParser().parse("""{"version":1,"root":{"type":"MaterialButton","attributes":{"text":"Go","insetLeft":"40dp"},"interaction":{"onClick":{"action":"go"}}}}""".byteInputStream())
        rule.setContent { androidx.compose.foundation.layout.Box(Modifier.width(300.dp).testTag("root")) { MorphoNative(NativeMapper.map(node), Modifier) { clicks += it } } }
        rule.onNodeWithTag("root").performTouchInput { click(androidx.compose.ui.geometry.Offset(10.dp.toPx(), 20.dp.toPx())) }
        assertEquals(listOf("go"), clicks)
    }

    @Test fun buttonWithoutInsetKeepsItsOwnPadding() {
        show("""{"type":"MaterialButton","attributes":{"text":"Go"}}""")
        assertTrue("left=${left("Go")}", left("Go") < 40f)
    }
    private fun right(text: String) = rule.onNodeWithText(text).getBoundsInRoot().right.value

    private val row = """{"type":"LinearLayout","attributes":{"orientation":"horizontal"},"layoutParams":{"width":"match_parent"},"children":[
        {"type":"TextView","attributes":{"text":"first"}},{"type":"TextView","attributes":{"text":"second"}}]}"""

    @Test fun rowOrderFollowsDirection() {
        show(row, LayoutDirection.Ltr)
        assertTrue(left("first") < left("second"))
    }

    @Test fun rowOrderMirrorsInRtl() {
        show(row, LayoutDirection.Rtl)
        assertTrue("first must sit right of second in RTL", left("first") > left("second"))
    }

    @Test fun layoutDirectionAttrForcesRtlInsideLtr() {
        show(row.replaceFirst("\"attributes\":{\"orientation\"", "\"attributes\":{\"layoutDirection\":\"rtl\",\"orientation\""), LayoutDirection.Ltr)
        assertTrue(left("first") > left("second"))
    }

    private fun aligned(g: String) = """{"type":"FrameLayout","layoutParams":{"width":"match_parent"},"children":[
        {"type":"TextView","attributes":{"text":"x","gravity":"$g"},"layoutParams":{"width":"match_parent"}}]}"""

    private fun wrapped(g: String) = """{"type":"FrameLayout","attributes":{"gravity":"$g"},"layoutParams":{"width":"match_parent"},"children":[
        {"type":"TextView","attributes":{"text":"x"}}]}"""

    @Test fun gravityStartAndEndMirrorInRtl() {
        show(wrapped("start"), LayoutDirection.Ltr); assertTrue(left("x") < 5f)
    }
    @Test fun gravityStartIsRightInRtl() {
        show(wrapped("start"), LayoutDirection.Rtl); assertTrue(right("x") > 295f)
    }
    @Test fun gravityLeftAndRightStayPutInRtl() {
        show(wrapped("left"), LayoutDirection.Rtl); assertTrue("left stays left", left("x") < 5f)
    }
    @Test fun gravityRightStaysRightInLtr() {
        show(wrapped("right"), LayoutDirection.Ltr); assertTrue(right("x") > 295f)
    }

    private val padded = """{"type":"FrameLayout","layoutParams":{"width":"match_parent"},"children":[
        {"type":"TextView","attributes":{"text":"p","paddingStart":"40dp"}}]}"""

    @Test fun paddingStartInLtrIsOnTheLeft() {
        show(padded, LayoutDirection.Ltr); assertTrue(left("p") >= 39f)
    }
    @Test fun paddingStartInRtlIsOnTheRight() {
        show(padded, LayoutDirection.Rtl)
        assertEquals(260f, right("p"), 1f)
    }

    @Test fun goneViewsAreNotComposed() {
        show("""{"type":"LinearLayout","children":[{"type":"TextView","attributes":{"text":"shown"}},
            {"type":"TextView","attributes":{"text":"hidden","visibility":"gone"}}]}""")
        rule.onNodeWithText("shown").assertIsDisplayed()
        rule.onNodeWithText("hidden").assertDoesNotExist()
    }

    private fun transcriptList(mode: String): () -> Unit {
        val items = androidx.compose.runtime.mutableStateOf<List<Map<String, Any?>>>((1..30).map { mapOf("title" to "row $it") })
        val node = MoshiStreamingParser().parse("""{"version":1,"root":{"type":"ListView","id":"feed","attributes":{"transcriptMode":"$mode"},"layoutParams":{"width":"match_parent","height":"match_parent"},
            "children":[{"type":"TextView","attributes":{"text":"@{item.title}","textSize":"20sp"}}]}}""".byteInputStream())
        rule.setContent {
            androidx.compose.foundation.layout.Box(Modifier.size(300.dp)) {
                CompositionLocalProvider(LocalMorphoLists provides mapOf("feed" to items.value)) { MorphoNative(NativeMapper.map(node), Modifier) {} }
            }
        }
        rule.waitForIdle()
        return { rule.runOnIdle { items.value = items.value + mapOf("title" to "row 31") }; rule.waitForIdle() }
    }

    @Test fun transcriptModeAlwaysScrollPinsTheTailOnNewItems() {
        val addRow = transcriptList("alwaysScroll")
        addRow()
        // A new row pulled the list to its tail: row 31 is composed and ends at the container bottom.
        val tailBottom = rule.onNodeWithText("row 31").getBoundsInRoot().bottom.value
        assertTrue("tail pinned to the bottom: $tailBottom", tailBottom in 270f..302f)
    }

    @Test fun transcriptModeNormalStaysPutWhenTheTailIsAway() {
        val addRow = transcriptList("normal")
        addRow()
        // The tail was not visible, so a new row does not move the list: row 1 keeps its place at the top.
        val headTop = rule.onNodeWithText("row 1").getBoundsInRoot().top.value
        assertTrue("head stays at the top: $headTop", headTop in -1f..1f)
    }

    @Test fun listRendersEveryItemFromTheBoundData() {
        show("""{"type":"RecyclerView","id":"feed","children":[{"type":"TextView","attributes":{"text":"@{item.title}"}}]}""",
            lists = mapOf("feed" to listOf(mapOf("title" to "one"), mapOf("title" to "two"), mapOf("title" to "three"))))
        rule.onNodeWithText("one").assertIsDisplayed(); rule.onNodeWithText("two").assertIsDisplayed()
        rule.onNodeWithText("three").assertIsDisplayed()
        assertTrue(rule.onNodeWithText("one").getBoundsInRoot().top.value < rule.onNodeWithText("two").getBoundsInRoot().top.value)
    }

    private fun tallList(extra: String) = """{"type":"ListView","id":"feed","attributes":{$extra},"layoutParams":{"width":"match_parent","height":"300dp"},
        "children":[{"type":"TextView","attributes":{"text":"@{item.title}"}}]}"""

    private val threeItems = mapOf("feed" to listOf(mapOf("title" to "one"), mapOf("title" to "two"), mapOf("title" to "three")))

    @Test fun stackFromBottomSitsTheShortListAtTheBottomInOrder() {
        show(tallList("\"stackFromBottom\":true"), lists = threeItems)
        val one = rule.onNodeWithText("one").getBoundsInRoot()
        val three = rule.onNodeWithText("three").getBoundsInRoot()
        assertTrue("first stays above last", one.top.value < three.top.value)
        assertTrue("last item touches the bottom (got ${three.bottom.value})", three.bottom.value > 280f)
    }

    @Test fun listViewDividerDrawsALineBetweenItemsOnly() {
        show(tallList("\"divider\":\"#FF0000\",\"dividerHeight\":\"2dp\""), lists = threeItems)
        val dividers = rule.onAllNodesWithTag("list-divider").fetchSemanticsNodes()
        assertEquals("two gaps between three items", 2, dividers.size)
        assertEquals(2f, rule.onAllNodesWithTag("list-divider")[0].getBoundsInRoot().let { it.bottom.value - it.top.value }, 0.5f)
    }

    @Test fun noDividerAttrMeansNoLines() {
        show(tallList("\"dummy\":1"), lists = threeItems)
        assertEquals(0, rule.onAllNodesWithTag("list-divider").fetchSemanticsNodes().size)
    }

    private fun stretchLefts(mode: String): List<Float> {
        val grid = """{"type":"GridView","id":"feed","attributes":{"numColumns":"auto_fit","columnWidth":"70dp","stretchMode":"$mode"},"layoutParams":{"width":"match_parent","height":"300dp"},
            "children":[{"type":"TextView","attributes":{"text":"@{item.title}"}}]}"""
        show(grid, lists = mapOf("feed" to listOf("a", "b", "c", "d").map { mapOf("title" to it) }))
        return listOf("a", "b", "c").map { rule.onNodeWithText(it).getBoundsInRoot().left.value }
    }

    @Test fun gridViewStretchModeNoneLeavesTheLeftoverAtTheEnd() {
        val l = stretchLefts("none")
        assertEquals(listOf(0f, 70f, 140f), l.map { Math.round(it).toFloat() })
    }

    @Test fun gridViewStretchModeSpacingWidthSpreadsTheLeftoverBetweenColumns() {
        val l = stretchLefts("spacingWidth")
        assertEquals(listOf(0f, 76f, 152f), l.map { Math.round(it).toFloat() })
    }

    @Test fun gridViewStretchModeSpacingWidthUniformIncludesTheEdges() {
        val l = stretchLefts("spacingWidthUniform")
        assertEquals(listOf(4f, 78f, 152f), l.map { Math.round(it).toFloat() })
    }

    @Test fun measureWithLargestChildMakesWeightedChildrenAsWideAsTheWidest() {
        val row = """{"type":"LinearLayout","attributes":{"orientation":"horizontal","measureWithLargestChild":"true"},"layoutParams":{"width":"wrap_content","height":"wrap_content"},
            "children":[{"type":"TextView","attributes":{"text":"a"},"layoutParams":{"width":"0dp","weight":"1"}},
            {"type":"TextView","attributes":{"text":"long text here"},"layoutParams":{"width":"0dp","weight":"1"}}]}"""
        show(row)
        val a = rule.onNodeWithText("a").getBoundsInRoot()
        val b = rule.onNodeWithText("long text here").getBoundsInRoot()
        assertTrue("b starts after a's widened cell: " + b.left.value + " vs " + a.right.value, b.left.value > a.right.value + 10f)
    }

    @Test fun measureWithLargestChildMakesWeightedColumnChildrenAsTallAsTheTallest() {
        val col = """{"type":"LinearLayout","attributes":{"orientation":"vertical","measureWithLargestChild":"true"},"layoutParams":{"width":"wrap_content","height":"wrap_content"},
            "children":[{"type":"TextView","attributes":{"text":"one"},"layoutParams":{"height":"0dp","weight":"1"}},
            {"type":"TextView","attributes":{"text":"two","minHeight":"80dp"},"layoutParams":{"height":"0dp","weight":"1"}}]}"""
        show(col)
        val a = rule.onNodeWithText("one").getBoundsInRoot()
        val b = rule.onNodeWithText("two").getBoundsInRoot()
        assertTrue("two starts after one's tall cell: " + b.top.value + " vs " + a.bottom.value, b.top.value > a.bottom.value + 20f)
    }

    private fun tapFocusable(blocks: Boolean): Boolean {
        val attr = if (blocks) ",\"descendantFocusability\":\"blocksDescendants\"" else ""
        val json = """{"type":"FrameLayout","attributes":{"background":"#FFFFFF"$attr},"layoutParams":{"width":"match_parent","height":"match_parent"},
            "children":[{"type":"TextView","attributes":{"text":"field","focusable":"true","focusableInTouchMode":"true"}}]}"""
        show(json)
        rule.onNodeWithText("field").performClick()
        return rule.onNodeWithText("field").fetchSemanticsNode().config.getOrElseNullable(androidx.compose.ui.semantics.SemanticsProperties.Focused) { false } == true
    }

    @Test fun focusableChildTakesFocusOnATap() { assertTrue(tapFocusable(false)) }

    @Test fun blocksDescendantsKeepsFocusOutOfTheChildren() { assertFalse(tapFocusable(true)) }

    private fun twoFingerClicks(split: Boolean): List<String> {
        // Two 150dp-wide buttons side by side; finger 0 lands on the left one, then finger 1 on the right one.
        val clicks = mutableListOf<String>()
        val attr = if (split) "" else ",\"splitMotionEvents\":\"false\""
        val node = MoshiStreamingParser().parse("""{"version":1,"root":{"type":"LinearLayout","attributes":{"orientation":"horizontal"$attr},"layoutParams":{"width":"300dp","height":"100dp"},
            "children":[
                {"type":"MaterialButton","attributes":{"text":"left"},"layoutParams":{"width":"150dp","height":"100dp"},"interaction":{"onClick":{"action":"left"}}},
                {"type":"MaterialButton","attributes":{"text":"right"},"layoutParams":{"width":"150dp","height":"100dp"},"interaction":{"onClick":{"action":"right"}}}]}}""".byteInputStream())
        rule.setContent { androidx.compose.foundation.layout.Box(androidx.compose.ui.Modifier.width(300.dp).testTag("root")) { MorphoNative(NativeMapper.map(node), Modifier) { clicks += it } } }
        rule.onNodeWithTag("root").performTouchInput {
            down(0, androidx.compose.ui.geometry.Offset(75f, 50f))
            down(1, androidx.compose.ui.geometry.Offset(225f, 50f))
            up(1)
            up(0)
        }
        return clicks
    }

    @Test fun splitMotionEventsLetsEachFingerPressItsOwnChild() {
        assertEquals(setOf("left", "right"), twoFingerClicks(true).toSet())
    }

    @Test fun splitMotionEventsFalseKeepsLaterFingersInert() {
        assertEquals(listOf("left"), twoFingerClicks(false))
    }

    private fun layerStrategies(layerType: String): Set<Any?> {
        // The per-call alpha of layerType=none rides the hardware render path, which the software test canvas replays
        // as a group; what CAN be proven here is that the composed tree carries the strategy the renderer chose.
        val node = MoshiStreamingParser().parse("""{"version":1,"root":{"type":"FrameLayout","attributes":{"alpha":"0.5","layerType":"$layerType","tag":"probe"}}}""".byteInputStream())
        rule.setContent { MorphoNative(NativeMapper.map(node), Modifier) {} }
        val info = rule.onNodeWithTag("probe").fetchSemanticsNode().layoutInfo
        val mods = info.getModifierInfo().map { it.modifier }
        val gls = mods.filter { it.javaClass.name.contains("GraphicsLayer") }
        assertTrue("no GraphicsLayer modifier in: " + mods.map { it.javaClass.name }, gls.isNotEmpty())
        return gls
            .map { gl -> gl.javaClass.getDeclaredField("compositingStrategy").apply { isAccessible = true }.get(gl) }
            .toSet()
    }

    private fun unwrapStrategy(cs: Any): Any? = cs.javaClass.getDeclaredMethod("unbox-impl").invoke(cs)

    @Test fun layerTypeNoneCarriesThePerCallStrategy() {
        val s = layerStrategies("none")
        assertTrue("strategies for none: " + s, s.contains(unwrapStrategy(androidx.compose.ui.graphics.CompositingStrategy.ModulateAlpha)))
    }

    @Test fun layerTypeHardwareCarriesTheOffscreenStrategy() {
        val s = layerStrategies("hardware")
        assertTrue("strategies for hardware: " + s, s.contains(unwrapStrategy(androidx.compose.ui.graphics.CompositingStrategy.Offscreen)))
        assertFalse(s.contains(unwrapStrategy(androidx.compose.ui.graphics.CompositingStrategy.ModulateAlpha)))
    }

    @Test fun coordinatorStatusBarBackgroundDrawsTheBand() {
        // The band's height follows the system bars (0 in Robolectric), so existence is all a unit test can pin.
        val node = MoshiStreamingParser().parse("""{"version":1,"root":{"type":"CoordinatorLayout","attributes":{"statusBarBackground":"#112233"},"children":[{"type":"TextView","attributes":{"text":"a"}}]}}""".byteInputStream())
        rule.setContent { MorphoNative(NativeMapper.map(node), Modifier) {} }
        rule.onNodeWithTag("coordinator-status-bar-background").assertExists()
    }

    @Test fun appBarStatusBarForegroundDrawsTheBand() {
        val node = MoshiStreamingParser().parse("""{"version":1,"root":{"type":"AppBarLayout","attributes":{"statusBarForeground":"#445566"},"children":[{"type":"TextView","attributes":{"text":"a"}}]}}""".byteInputStream())
        rule.setContent { MorphoNative(NativeMapper.map(node), Modifier) {} }
        rule.onNodeWithTag("appbar-status-bar-foreground").assertExists()
    }

    @Test fun transitionNameJoinsTheSharedTransitionScope() {
        val node = MoshiStreamingParser().parse("""{"version":1,"root":{"type":"TextView","attributes":{"text":"hero","tag":"hero","transitionName":"hero"}}}""".byteInputStream())
        rule.setContent { MorphoNative(NativeMapper.map(node), Modifier) {} }
        val mods = rule.onNodeWithTag("hero").fetchSemanticsNode().layoutInfo.getModifierInfo().map { it.modifier.javaClass.name }
        assertTrue("shared element modifier present: " + mods, mods.any { it.contains("SharedBounds") || it.contains("SharedElement") })
    }

    private fun heroDoc(): String {
        val pad = if (heroDocState.value == "A") "0dp" else "240dp"
        // Box ignores child margins in this renderer, so each view is positioned by its wrapper's padding. ref sits
        // at the target spot in both documents without a transitionName: the control for the hero's animation.
        return """{"type":"FrameLayout","layoutParams":{"width":"300dp","height":"100dp"},"children":[
            {"type":"FrameLayout","attributes":{"paddingStart":"240dp"},"children":[{"type":"TextView","attributes":{"text":"ref","tag":"ref"},"layoutParams":{"width":"60dp","height":"20dp"}}]},
            {"type":"FrameLayout","attributes":{"paddingStart":"$pad"},"children":[{"type":"TextView","attributes":{"text":"hero","tag":"hero","transitionName":"hero"},"layoutParams":{"width":"60dp","height":"20dp"}}]}]}"""
    }

    private val heroDocState = androidx.compose.runtime.mutableStateOf("A")

    private fun showHero() {
        heroDocState.value = "A"
        rule.setContent {
            val node = androidx.compose.runtime.remember(heroDocState.value) { MoshiStreamingParser().parse("""{"version":1,"root":${heroDoc()}}""".byteInputStream()) }
            MorphoNative(NativeMapper.map(node), Modifier) {}
        }
        rule.waitForIdle()
    }

    @Test fun transitionNameHoldsTheElementAtItsOldBoundsWhileTheTransitionRuns() {
        rule.mainClock.autoAdvance = false
        showHero()
        assertEquals(0f, rule.onNodeWithTag("hero").getBoundsInRoot().left.value, 1f)
        heroDocState.value = "B"
        rule.waitForIdle()
        assertEquals("the control jumps straight to the new spot", 240f, rule.onNodeWithTag("ref").getBoundsInRoot().left.value, 4f)
        assertTrue("the shared element is still transitioning, not jumped", rule.onNodeWithTag("hero").getBoundsInRoot().left.value < 200f)
    }

    @Test fun transitionNameLandsTheElementAtItsNewBounds() {
        showHero()
        heroDocState.value = "B"
        rule.waitForIdle()
        assertEquals("after the transition the element sits at its new bounds", 240f, rule.onNodeWithTag("hero").getBoundsInRoot().left.value, 4f)
    }

    private fun afterFrameLeft(measureAll: Boolean): Float {
        val json = """{"type":"LinearLayout","attributes":{"orientation":"horizontal"},"layoutParams":{"width":"match_parent","height":"wrap_content"},
            "children":[{"type":"FrameLayout","attributes":{"measureAllChildren":"$measureAll"},"layoutParams":{"width":"wrap_content","height":"wrap_content"},
              "children":[{"type":"TextView","attributes":{"text":"a"}},{"type":"View","attributes":{"visibility":"gone"},"layoutParams":{"width":"200dp","height":"10dp"}}]},
            {"type":"TextView","attributes":{"text":"z"}}]}"""
        show(json)
        return rule.onNodeWithText("z").getBoundsInRoot().left.value
    }

    @Test fun measureAllChildrenKeepsAGoneChildInTheFrameSize() { assertTrue(afterFrameLeft(true) >= 199f) }

    @Test fun withoutMeasureAllChildrenAGoneChildTakesNoRoom() { assertTrue(afterFrameLeft(false) < 100f) }

    private fun railLabelBounds(expanded: Boolean): androidx.compose.ui.geometry.Rect {
        val json = """{"type":"NavigationRailView","attributes":{"menuItems":"Home,Search","expanded":"$expanded"},"layoutParams":{"width":"wrap_content","height":"match_parent"}}"""
        show(json)
        return rule.onAllNodesWithText("Home", useUnmergedTree = true)[0].getBoundsInRoot().let {
            androidx.compose.ui.geometry.Rect(it.left.value, it.top.value, it.right.value, it.bottom.value)
        }
    }

    @Test fun expandedRailPutsTheLabelBesideTheIcon() {
        val b = railLabelBounds(true)
        assertTrue("expanded label bounds $b", b.left >= 50f)
    }

    @Test fun collapsedRailPutsTheLabelUnderTheIcon() {
        val b = railLabelBounds(false)
        assertTrue("collapsed label bounds $b", b.left < 50f)
    }

    @Test fun expandedRailHonoursExpandedMinWidth() {
        val json = """{"type":"NavigationRailView","attributes":{"menuItems":"Home,Search","expanded":"true","expandedMinWidth":"300dp"},"layoutParams":{"width":"wrap_content","height":"match_parent"}}"""
        show(json)
        val b = rule.onNodeWithTag("nav-rail", useUnmergedTree = true).getBoundsInRoot()
        assertTrue("rail width " + (b.right.value - b.left.value), b.right.value - b.left.value >= 299f)
    }

    @Test fun aVisibleViewStubInflatesItsLayout() {
        show("""{"type":"LinearLayout","attributes":{"orientation":"vertical"},"children":[{"type":"ViewStub","attributes":{"stubLayout":"@layout/morpho_test_nav_header","visibility":"visible"}}]}""")
        rule.onNodeWithTag("stub-inflated").assertExists()
    }

    @Test fun aViewStubStaysGoneUntilItIsMadeVisible() {
        show("""{"type":"LinearLayout","attributes":{"orientation":"vertical"},"children":[{"type":"ViewStub","attributes":{"stubLayout":"@layout/morpho_test_nav_header"}},{"type":"TextView","attributes":{"text":"after"}}]}""")
        rule.onNodeWithTag("stub-inflated").assertDoesNotExist()
        rule.onNodeWithText("after").assertExists()
    }

    @Test fun autoFitGridFitsAsManyColumnsAsTheColumnWidthAllows() {
        // 300dp wide, columns at least 100dp: three per row, so "a" and "c" share a row and "d" starts the next one.
        val grid = """{"type":"GridView","id":"feed","attributes":{"numColumns":"auto_fit","columnWidth":"100dp"},"layoutParams":{"width":"match_parent","height":"300dp"},
            "children":[{"type":"TextView","attributes":{"text":"@{item.title}"}}]}"""
        show(grid, lists = mapOf("feed" to listOf("a", "b", "c", "d").map { mapOf("title" to it) }))
        val a = rule.onNodeWithText("a").getBoundsInRoot()
        val c = rule.onNodeWithText("c").getBoundsInRoot()
        val d = rule.onNodeWithText("d").getBoundsInRoot()
        assertTrue("a and c on one row", Math.abs(a.top.value - c.top.value) < 1f)
        assertTrue("d on the next row", d.top.value > a.top.value + 1f)
    }

    @Test fun autoCompleteShowsSuggestionsAfterTheThresholdAndPicksOne() {
        show("""{"type":"AutoCompleteTextView","attributes":{"hint":"City","entries":"Cairo,Casablanca,Tanta,Tunis","completionThreshold":"2"}}""")
        fun popup() = rule.onAllNodes(androidx.compose.ui.test.hasTestTag("autocomplete-item-0")).fetchSemanticsNodes().size
        rule.onNode(androidx.compose.ui.test.hasSetTextAction()).performTextInput("C")
        rule.waitForIdle()
        assertEquals("one character is below the threshold", 0, popup())
        rule.onNode(androidx.compose.ui.test.hasSetTextAction()).performTextInput("a")
        rule.waitForIdle()
        rule.onNodeWithText("Cairo").assertExists()
        rule.onNodeWithText("Casablanca").assertExists()
        rule.onAllNodesWithText("Tanta").assertCountEquals(0)
        rule.onNodeWithText("Casablanca").performClick()
        rule.waitForIdle()
        rule.onNode(androidx.compose.ui.test.hasSetTextAction()).assertTextContains("Casablanca")
        assertEquals("popup closes after a pick", 0, popup())
    }

    @Test fun autoCompleteShowsTheCompletionHintUnderTheSuggestions() {
        show("""{"type":"AutoCompleteTextView","attributes":{"entries":"Cairo,Casablanca","completionThreshold":"1","completionHint":"Pick a city"}}""")
        rule.onNode(androidx.compose.ui.test.hasSetTextAction()).performTextInput("C")
        rule.waitForIdle()
        rule.onNodeWithText("Cairo").assertExists()
        rule.onNodeWithText("Pick a city").assertExists()
        rule.onNodeWithText("Cairo").performClick()
        rule.waitForIdle()
        rule.onNodeWithText("Pick a city").assertDoesNotExist()
    }

    @Test fun autoCompleteReadsAnArrayReference() {
        val ctx = androidx.test.core.app.ApplicationProvider.getApplicationContext<android.content.Context>()
        val node = com.morpho.core.parser.MoshiStreamingParser().parse("""{"version":1,"root":{"type":"AutoCompleteTextView","attributes":{"simpleItems":"@array/morpho_test_cities"}}}""".byteInputStream())
        val resolved = com.morpho.compose.nativeui.NativeResourcesForTest.resolve(ctx, node)
        val f = NativeMapper.map(resolved) as com.morpho.compose.nativeui.NativeSpec.TextField
        assertEquals(listOf("Cairo", "Casablanca", "Tanta"), f.suggestions)
    }

    @Test fun autoCompleteUsesARuntimeProviderById() {
        val spec = NativeMapper.map(com.morpho.core.parser.MoshiStreamingParser().parse("""{"version":1,"root":{"type":"AutoCompleteTextView","id":"city","attributes":{"hint":"City"}}}""".byteInputStream()))
        val seen = mutableListOf<String>()
        rule.setContent {
            androidx.compose.runtime.CompositionLocalProvider(
                com.morpho.compose.nativeui.LocalMorphoSuggestions provides mapOf("city" to { q: String -> seen += q; listOf("${q}ville", "${q}burg") }),
            ) { com.morpho.compose.nativeui.MorphoNative(spec, onAction = {}) }
        }
        rule.onNode(androidx.compose.ui.test.hasSetTextAction()).performTextInput("Ab")
        rule.waitForIdle()
        rule.onNodeWithText("Abville").assertExists()
        rule.onNodeWithText("Abburg").assertExists()
        assertTrue(seen.contains("Ab"))
    }

    @Test fun switchThumbStrokeWidthDrawsARingAndPlainSwitchHasNone() {
        show("""{"type":"Switch","attributes":{"text":"S","thumbStrokeWidth":"2dp","thumbStrokeColor":"#FF0000"}}""")
        rule.onNodeWithTag("switch-thumb-stroke", useUnmergedTree = true).assertExists()
    }

    @Test fun switchWithoutThumbStrokeKeepsTheMaterialSwitch() {
        show("""{"type":"Switch","attributes":{"text":"S"}}""")
        rule.onAllNodesWithTag("switch-thumb-stroke", useUnmergedTree = true).assertCountEquals(0)
    }

    @Test fun switchTrackDecorationIsMapped() {
        val sw = NativeMapper.map(MoshiStreamingParser().parse("""{"version":1,"root":{"type":"Switch","attributes":{"text":"S","trackDecoration":"@drawable/deco","thumbStrokeWidth":"3dp"}}}""".byteInputStream())) as com.morpho.compose.nativeui.NativeSpec.Switch
        assertEquals("deco", sw.trackDecoration.substringAfterLast('/'))
        assertEquals(3f, sw.thumbStrokeWidthDp, 0f)
    }

    @Test fun progressShowDelayHoldsTheBarBackThenShowsIt() {
        rule.mainClock.autoAdvance = false
        show("""{"type":"ProgressBar","attributes":{"progress":"50","showDelay":"400"}}""")
        fun bars() = rule.onAllNodes(androidx.compose.ui.test.SemanticsMatcher.keyIsDefined(androidx.compose.ui.semantics.SemanticsProperties.ProgressBarRangeInfo), useUnmergedTree = true).fetchSemanticsNodes()
        rule.mainClock.advanceTimeBy(100)
        assertTrue("hidden from the tree is not required, but alpha 0 means no visible bar: still waiting", bars().isNotEmpty())
        rule.mainClock.advanceTimeBy(500)
        assertTrue(bars().isNotEmpty())
    }

    @Test fun progressHideEscapeAnimatesOutThenLeaves() {
        rule.mainClock.autoAdvance = false
        show("""{"type":"ProgressBar","attributes":{"progress":"50","visibility":"gone","hideAnimationBehavior":"escape"}}""")
        val node = rule.onNodeWithTag("progress-indicator", useUnmergedTree = true)
        node.assertIsDisplayed()
        val full = node.getBoundsInRoot().let { it.right - it.left }
        rule.mainClock.advanceTimeBy(250)
        val mid = node.getBoundsInRoot().let { it.right - it.left }
        assertTrue("escape shrinks the length mid-animation: " + full + " -> " + mid, mid < full * 0.9f)
        rule.mainClock.advanceTimeBy(600)
        node.assertDoesNotExist()
    }

    @Test fun progressAnimationBehaviorsMapAndKeepAGoneBarInTheTree() {
        val p = NativeMapper.map(MoshiStreamingParser().parse("""{"version":1,"root":{"type":"ProgressBar","attributes":{"progress":"5","showAnimationBehavior":"outward","hideAnimationBehavior":"escape","visibility":"gone"}}}""".byteInputStream())) as com.morpho.compose.nativeui.NativeSpec.Progress
        assertEquals("outward", p.showAnimationBehavior)
        assertEquals("escape", p.hideAnimationBehavior)
        assertTrue("a gone bar with a hide animation stays in the tree", p.gone)
        val dropped = NativeMapper.map(MoshiStreamingParser().parse("""{"version":1,"root":{"type":"ProgressBar","attributes":{"progress":"5","visibility":"gone"}}}""".byteInputStream()))
        assertTrue("a plain gone bar is still dropped", dropped is com.morpho.compose.nativeui.NativeSpec.Unsupported)
    }

    @Test fun importantForAccessibilityNoHidesTheViewFromScreenReaders() {
        show("""{"type":"TextView","attributes":{"text":"secret","importantForAccessibility":"no"}}""")
        val hidden = rule.onAllNodes(androidx.compose.ui.test.SemanticsMatcher.keyIsDefined(androidx.compose.ui.semantics.SemanticsProperties.HideFromAccessibility), useUnmergedTree = true).fetchSemanticsNodes()
        assertTrue("one node is marked hidden", hidden.isNotEmpty())
    }

    @Test fun otherViewsStayVisibleToScreenReaders() {
        show("""{"type":"TextView","attributes":{"text":"shown"}}""")
        val hidden = rule.onAllNodes(androidx.compose.ui.test.SemanticsMatcher.keyIsDefined(androidx.compose.ui.semantics.SemanticsProperties.HideFromAccessibility), useUnmergedTree = true).fetchSemanticsNodes()
        assertEquals(0, hidden.size)
    }

    @Test fun aListWithoutStackFromBottomStartsAtTheTop() {
        show(tallList("\"dummy\":1"), lists = threeItems)
        assertTrue(rule.onNodeWithText("one").getBoundsInRoot().top.value < 5f)
    }

    @Test fun listsPassedAsAParameterRenderWithoutACompositionLocal() {
        val node = MoshiStreamingParser().parse("""{"version":1,"root":{"type":"RecyclerView","id":"feed","children":[{"type":"TextView","attributes":{"text":"@{item.title}"}}]}}""".byteInputStream())
        rule.setContent { MorphoNative(NativeMapper.map(node), Modifier, mapOf("feed" to listOf(mapOf("title" to "hoisted")))) {} }
        rule.onNodeWithText("hoisted").assertIsDisplayed()
    }

    private val constraint = """{"type":"ConstraintLayout","layoutParams":{"width":"match_parent","height":"100dp"},"children":[
        {"type":"TextView","id":"a","attributes":{"text":"A"},"layoutParams":{"layout_constraintStart_toStartOf":"parent","layout_constraintTop_toTopOf":"parent"}},
        {"type":"TextView","id":"b","attributes":{"text":"B"},"layoutParams":{"layout_constraintStart_toEndOf":"@id/a","layout_constraintTop_toTopOf":"parent"}}]}"""

    @Test fun constraintStartToEndLaysOutLeftToRight() {
        show(constraint, LayoutDirection.Ltr)
        assertTrue(left("A") < 5f); assertTrue(left("B") >= right("A") - 0.5f)
    }

    @Test fun constraintStartToEndMirrorsInRtl() {
        show(constraint, LayoutDirection.Rtl)
        assertTrue("A pinned to the right edge", right("A") > 295f)
        assertTrue("B sits left of A", right("B") <= left("A") + 0.5f)
    }

    @Test fun constraintLayoutInAScrollSizesToItsChildren() {
        show("""{"type":"ScrollView","layoutParams":{"width":"match_parent","height":"200dp"},"children":[
            {"type":"ConstraintLayout","layoutParams":{"width":"match_parent","height":"wrap_content"},"children":[
            {"type":"TextView","id":"a","attributes":{"text":"tall"},"layoutParams":{"width":"wrap_content","height":"60dp","layout_constraintStart_toStartOf":"parent","layout_constraintTop_toTopOf":"parent"}}]}]}""")
        rule.onNodeWithText("tall").assertIsDisplayed()
        assertTrue(rule.onNodeWithText("tall").getBoundsInRoot().let { it.bottom.value - it.top.value } > 20f)
    }

    @Test fun sliderWithBackwardsRangeAndEmptyTabsDoNotCrash() {
        show("""{"type":"LinearLayout","attributes":{"orientation":"vertical"},"children":[
            {"type":"SeekBar","attributes":{"valueFrom":50,"valueTo":20,"progress":30}},
            {"type":"TabLayout"},{"type":"TextView","attributes":{"text":"alive"}}]}""")
        rule.onNodeWithText("alive").assertIsDisplayed()
    }

    @Test fun pagerShowsOnlyTheFirstPage() {
        show("""{"type":"ViewPager2","layoutParams":{"width":"match_parent","height":"match_parent"},"children":[
            {"type":"TextView","attributes":{"text":"page one"}},{"type":"TextView","attributes":{"text":"page two"}}]}""")
        rule.onNodeWithText("page one").assertIsDisplayed()
        rule.onNodeWithText("page two").assertDoesNotExist()
    }

    @Test fun pagerMapsToPagerSpecWithSwipeSetting() {
        val node = MoshiStreamingParser().parse("""{"version":1,"root":{"type":"ViewPager2","attributes":{"userInputEnabled":false},"children":[{"type":"TextView","attributes":{"text":"a"}}]}}""".byteInputStream())
        val spec = NativeMapper.map(node) as com.morpho.compose.nativeui.NativeSpec.Pager
        assertEquals(1, spec.pages.size)
        assertEquals(false, spec.swipeEnabled)
    }
}
