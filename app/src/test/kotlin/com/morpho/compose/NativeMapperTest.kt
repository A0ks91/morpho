package com.morpho.compose

import com.morpho.compose.nativeui.StateSelector
import com.morpho.compose.nativeui.NativeMapper
import com.morpho.compose.nativeui.NativeItemBinder
import com.morpho.compose.nativeui.NativeSpec
import com.morpho.core.parser.MoshiStreamingParser
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class NativeMapperTest {
    private fun map(json: String, unsupported: MutableList<String> = mutableListOf()) =
        NativeMapper.map(MoshiStreamingParser().parse("""{"version":1,"root":$json}""".byteInputStream())) { unsupported += it }

    @Test fun verticalLinearLayoutBecomesColumnWithPaddingAndText() {
        val spec = map("""{"type":"LinearLayout","attributes":{"orientation":"vertical","padding":"16dp"},
            "children":[{"type":"TextView","attributes":{"text":"Hi","textSize":"18sp","textColor":"#FF0000"}}]}""")
        val col = spec as NativeSpec.Column
        assertEquals(16f, col.paddingDp)
        val text = col.children.single() as NativeSpec.Text
        assertEquals("Hi", text.text)
        assertEquals(18f, text.sizeSp)
        assertEquals(0xFFFF0000.toInt(), text.colorArgb)
    }

    @Test fun baselineHeightsMapToDpFields() {
        val t = map("""{"type":"TextView","attributes":{"text":"x","firstBaselineToTopHeight":"24dp","lastBaselineToBottomHeight":"12dp"}}""") as NativeSpec.Text
        assertEquals(24f, t.firstBaselineToTopHeightDp)
        assertEquals(12f, t.lastBaselineToBottomHeightDp)
    }

    @Test fun baselineAlignedDefaultsTrueAndMapsFalse() {
        val on = map("""{"type":"LinearLayout","attributes":{"orientation":"horizontal"},"children":[]}""") as NativeSpec.Row
        assertTrue(on.baselineAligned)
        val off = map("""{"type":"LinearLayout","attributes":{"orientation":"horizontal","baselineAligned":"false"},"children":[]}""") as NativeSpec.Row
        assertFalse(off.baselineAligned)
    }

    @Test fun clipToPaddingMapsOnScrollContainers() {
        val scrollOff = map("""{"type":"ScrollView","attributes":{"padding":"8dp","clipToPadding":"false"},"children":[{"type":"TextView","attributes":{"text":"x"}}]}""") as NativeSpec.Scroll
        assertFalse(scrollOff.clipToPadding)
        assertEquals(8f, scrollOff.paddingDp)
        val scrollOn = map("""{"type":"ScrollView","attributes":{"padding":"8dp"},"children":[{"type":"TextView","attributes":{"text":"x"}}]}""") as NativeSpec.Scroll
        assertTrue(scrollOn.clipToPadding)
        val hOff = map("""{"type":"HorizontalScrollView","attributes":{"clipToPadding":"false"},"children":[{"type":"TextView","attributes":{"text":"x"}}]}""") as NativeSpec.HScroll
        assertFalse(hOff.clipToPadding)
    }

    @Test fun fastScrollEnabledMapsOnLists() {
        val on = map("""{"type":"ListView","id":"l","attributes":{"fastScrollEnabled":"true"}}""") as NativeSpec.ItemList
        assertTrue(on.fastScroll)
        val off = map("""{"type":"ListView","id":"l"}""") as NativeSpec.ItemList
        assertFalse(off.fastScroll)
    }

    @Test fun transcriptModeMapsOnLists() {
        val on = map("""{"type":"ListView","id":"l","attributes":{"transcriptMode":"alwaysScroll"}}""") as NativeSpec.ItemList
        assertEquals("alwaysscroll", on.transcriptMode)
        val off = map("""{"type":"ListView","id":"l"}""") as NativeSpec.ItemList
        assertEquals("disabled", off.transcriptMode)
    }

    @Test fun horizontalBecomesRowAndButtonKeepsAction() {
        val spec = map("""{"type":"LinearLayout","attributes":{"orientation":"horizontal"},
            "children":[{"type":"Button","attributes":{"text":"Go"},"interaction":{"onClick":{"action":"navigate"}}}]}""")
        val btn = (spec as NativeSpec.Row).children.single() as NativeSpec.Button
        assertEquals("Go", btn.text)
        assertEquals("navigate", btn.action)
    }

    @Test fun scrollbarAttrsMapOnScrollContainers() {
        val spec = map("""{"type":"ScrollView","attributes":{"scrollbars":"vertical","scrollbarFadeDuration":"400","scrollbarStyle":"insideInset"},
            "children":[{"type":"TextView","attributes":{"text":"x"}}]}""") as NativeSpec.Scroll
        assertTrue(spec.scrollbars.verticalEnabled)
        org.junit.Assert.assertFalse(spec.scrollbars.horizontalEnabled)
        assertEquals(400, spec.scrollbars.fadeDurationMs)
        assertTrue(spec.scrollbars.inset)
        // A per-axis flag wins over the mask; defaults stay enabled with no attrs.
        val h = map("""{"type":"HorizontalScrollView","attributes":{"scrollbars":"none","horizontalScrollbarEnabled":"true"},
            "children":[{"type":"TextView","attributes":{"text":"x"}}]}""") as NativeSpec.HScroll
        assertTrue(h.scrollbars.horizontalEnabled)
        org.junit.Assert.assertFalse(h.scrollbars.verticalEnabled)
        val never = map("""{"type":"ScrollView","attributes":{"overScrollMode":"never"},"children":[{"type":"TextView","attributes":{"text":"x"}}]}""") as NativeSpec.Scroll
        assertTrue(never.scrollbars.overScrollNever)
        val always = map("""{"type":"ScrollView","attributes":{"overScrollMode":"always"},"children":[{"type":"TextView","attributes":{"text":"x"}}]}""") as NativeSpec.Scroll
        org.junit.Assert.assertFalse(always.scrollbars.overScrollNever)
        val d = map("""{"type":"ScrollView","children":[{"type":"TextView","attributes":{"text":"x"}}]}""") as NativeSpec.Scroll
        assertTrue(d.scrollbars.verticalEnabled)
        assertEquals(250, d.scrollbars.fadeDurationMs)
        org.junit.Assert.assertFalse(d.scrollbars.inset)
    }

    @Test fun weightSumFillViewportAndGridSpacingMap() {
        val col = map("""{"type":"LinearLayout","attributes":{"orientation":"vertical","weightSum":"4"},
            "children":[{"type":"TextView","attributes":{"text":"a"}}]}""") as NativeSpec.Column
        assertEquals(4f, col.weightSum)
        val sv = map("""{"type":"ScrollView","attributes":{"fillViewport":"true"},
            "children":[{"type":"TextView","attributes":{"text":"x"}}]}""") as NativeSpec.Scroll
        assertTrue(sv.fillViewport)
        val grid = map("""{"type":"GridView","attributes":{"numColumns":"2","horizontalSpacing":"8dp","verticalSpacing":"4dp"},
            "children":[{"type":"TextView","attributes":{"text":"@{item.t}"}}]}""") as NativeSpec.ItemList
        assertEquals(8f, grid.hSpacingDp)
        assertEquals(4f, grid.vSpacingDp)
    }

    @Test fun layoutAnimationRefMapsOnEveryContainer() {
        fun refOf(json: String) = when (val s = map(json)) {
            is NativeSpec.Column -> s.layoutAnimationRef
            is NativeSpec.Box -> s.layoutAnimationRef
            is NativeSpec.Table -> s.layoutAnimationRef
            is NativeSpec.Grid -> s.layoutAnimationRef
            is NativeSpec.Absolute -> s.layoutAnimationRef
            else -> "?"
        }
        assertEquals("@anim/x", refOf("""{"type":"TableLayout","attributes":{"layoutAnimation":"@anim/x"},"children":[{"type":"TableRow","children":[{"type":"TextView","attributes":{"text":"a"}}]}]}"""))
        assertEquals("@anim/x", refOf("""{"type":"GridLayout","attributes":{"layoutAnimation":"@anim/x"},"children":[{"type":"TextView","attributes":{"text":"a"}}]}"""))
        assertEquals("@anim/x", refOf("""{"type":"AbsoluteLayout","attributes":{"layoutAnimation":"@anim/x"},"children":[{"type":"TextView","attributes":{"text":"a"}}]}"""))
        assertEquals("@anim/x", refOf("""{"type":"CoordinatorLayout","attributes":{"layoutAnimation":"@anim/x"},"children":[{"type":"TextView","attributes":{"text":"a"}}]}"""))
    }

    @Test fun animateLayoutChangesMapsOnContainers() {
        fun flagOf(json: String) =
            when (val s = map(json)) {
                is NativeSpec.Column -> s.animateLayoutChanges
                is NativeSpec.Row -> s.animateLayoutChanges
                is NativeSpec.Box -> s.animateLayoutChanges
                is NativeSpec.Flex -> s.animateLayoutChanges
                is NativeSpec.Table -> s.animateLayoutChanges
                is NativeSpec.Grid -> s.animateLayoutChanges
                is NativeSpec.Absolute -> s.animateLayoutChanges
                is NativeSpec.ConstraintBox -> s.animateLayoutChanges
                else -> null
            }
        val kid = """{"type":"TextView","attributes":{"text":"a"}}"""
        val on = """"attributes":{"animateLayoutChanges":"true"}"""
        assertEquals(true, flagOf("""{"type":"LinearLayout",$on,"children":[$kid]}"""))
        assertEquals(true, flagOf("""{"type":"LinearLayout","attributes":{"orientation":"horizontal","animateLayoutChanges":"true"},"children":[$kid]}"""))
        assertEquals(true, flagOf("""{"type":"FrameLayout",$on,"children":[$kid]}"""))
        assertEquals(true, flagOf("""{"type":"CoordinatorLayout",$on,"children":[$kid]}"""))
        assertEquals(true, flagOf("""{"type":"ConstraintLayout",$on,"children":[$kid]}"""))
        assertEquals(true, flagOf("""{"type":"FlexboxLayout",$on,"children":[$kid]}"""))
        assertEquals(true, flagOf("""{"type":"GridLayout",$on,"children":[$kid]}"""))
        assertEquals(true, flagOf("""{"type":"AbsoluteLayout",$on,"children":[$kid]}"""))
        assertEquals(true, flagOf("""{"type":"TableLayout",$on,"children":[{"type":"TableRow","children":[$kid]}]}"""))
        assertEquals(true, flagOf("""{"type":"TableRow",$on,"children":[$kid]}"""))
        assertEquals(false, flagOf("""{"type":"LinearLayout","children":[$kid]}"""))
        assertEquals(false, flagOf("""{"type":"FrameLayout","children":[$kid]}"""))
    }

    @Test fun statusBarBandsMapOnCoordinatorLayoutAndAppBarLayout() {
        val kid = """{"type":"TextView","attributes":{"text":"a"}}"""
        val coord = map("""{"type":"CoordinatorLayout","attributes":{"statusBarBackground":"#112233"},"children":[$kid]}""") as NativeSpec.Box
        assertEquals(0xFF112233.toInt(), coord.statusBarBackgroundArgb)
        val plain = map("""{"type":"FrameLayout","attributes":{"statusBarBackground":"#112233"},"children":[$kid]}""") as NativeSpec.Box
        assertEquals(null, plain.statusBarBackgroundArgb)
        val bar = map("""{"type":"AppBarLayout","attributes":{"statusBarForeground":"#445566"},"children":[$kid]}""") as NativeSpec.Column
        assertEquals(0xFF445566.toInt(), bar.statusBarForegroundArgb)
        val horizontal = map("""{"type":"AppBarLayout","attributes":{"orientation":"horizontal","statusBarForeground":"#445566"},"children":[$kid]}""") as NativeSpec.Row
        assertEquals(0xFF445566.toInt(), horizontal.statusBarForegroundArgb)
        val unset = map("""{"type":"AppBarLayout","children":[$kid]}""") as NativeSpec.Column
        assertEquals(null, unset.statusBarForegroundArgb)
    }

    @Test fun unknownTypesAreReportedNotCrashed() {
        val seen = mutableListOf<String>()
        val spec = map("""{"type":"FrameLayout","children":[{"type":"ProgressBarX"}]}""", seen)
        assertTrue((spec as NativeSpec.Box).children.single() is NativeSpec.Unsupported)
        assertEquals(listOf("ProgressBarX"), seen)
    }

    @Test fun editTextCheckBoxSwitchSliderMap() {
        val spec = map("""{"type":"LinearLayout","children":[
            {"type":"EditText","attributes":{"text":"x","hint":"Name"},"interaction":{"onTextChanged":{"action":"typed"}}},
            {"type":"CheckBox","attributes":{"text":"Agree","checked":true},"interaction":{"onCheckedChanged":{"action":"toggled"}}},
            {"type":"Switch","attributes":{"checked":false}},
            {"type":"SeekBar","attributes":{"progress":30,"max":50},"interaction":{"onProgressChanged":{"action":"vol"}}}]}""") as NativeSpec.Column
        val tf = spec.children[0] as NativeSpec.TextField
        assertEquals("x", tf.text); assertEquals("Name", tf.hint); assertEquals("typed", tf.action)
        val cb = spec.children[1] as NativeSpec.CheckBox
        assertEquals(true, cb.checked); assertEquals("toggled", cb.action)
        val sw = spec.children[2] as NativeSpec.Switch
        assertEquals(false, sw.checked)
        val sl = spec.children[3] as NativeSpec.Slider
        assertEquals(30f, sl.value); assertEquals(50f, sl.valueTo); assertEquals("vol", sl.action)
    }

    @Test fun rangeSliderAndRailMap() {
        val spec = map("""{"type":"LinearLayout","children":[
            {"type":"RangeSlider","attributes":{"valueFrom":0,"valueTo":10,"values":[2,8]},"interaction":{"onValuesChanged":{"action":"r"}}},
            {"type":"RangeSlider","attributes":{"valueFrom":0,"valueTo":10,"values":"3,50"}},
            {"type":"NavigationRailView","attributes":{"menuItems":"Home, Search"}}]}""") as NativeSpec.Column
        val r = spec.children[0] as NativeSpec.RangeSlider
        assertEquals(2f, r.start); assertEquals(8f, r.end); assertEquals("r", r.action)
        val clamped = spec.children[1] as NativeSpec.RangeSlider
        assertEquals(3f, clamped.start); assertEquals(10f, clamped.end)
        assertEquals(listOf("Home", "Search"), (spec.children[2] as NativeSpec.Rail).items)
        assertEquals("@menu/rail", (map("""{"type":"NavigationRailView","attributes":{"menu":"@menu/rail"}}""") as NativeSpec.Rail).menu)
    }

    @Test fun pickersMap() {
        val spec = map("""{"type":"LinearLayout","children":[
            {"type":"DatePicker","attributes":{"date":"2026-01-02","minDate":"2025-01-01"},"interaction":{"onDateChanged":{"action":"d"}}},
            {"type":"CalendarView","attributes":{"firstDayOfWeek":2}},
            {"type":"TimePicker","attributes":{"hour":9,"minute":30,"is24HourView":"false"}},
            {"type":"NumberPicker","attributes":{"minValue":1,"maxValue":5,"value":9}}]}""") as NativeSpec.Column
        val d = spec.children[0] as NativeSpec.Picker
        assertEquals(NativeSpec.PickerKind.DATE, d.kind); assertEquals(1767312000000L, d.dateMillis); assertEquals("d", d.action)
        assertEquals(NativeSpec.PickerKind.DATE, (spec.children[1] as NativeSpec.Picker).kind)
        assertEquals(2, (spec.children[1] as NativeSpec.Picker).firstDayOfWeek)
        val t = spec.children[2] as NativeSpec.Picker
        assertEquals(9, t.hour); assertEquals(30, t.minute); assertEquals(false, t.is24Hour)
        val n = spec.children[3] as NativeSpec.Picker
        assertEquals(5, n.value); assertEquals(1, n.min)
    }

    @Test fun sheetsMediaSnackbarAndGroupsMap() {
        val spec = map("""{"type":"LinearLayout","children":[
            {"type":"MaterialButtonGroup","children":[{"type":"Button","attributes":{"text":"a"}}]},
            {"type":"BottomSheet","children":[{"type":"TextView","attributes":{"text":"in"}}]},
            {"type":"SearchBar","attributes":{"hint":"Find"}},
            {"type":"Snackbar","attributes":{"text":"Saved","actionText":"Undo"},"interaction":{"onActionClick":{"action":"undo"}}},
            {"type":"VideoView","attributes":{"videoUri":"https://x.test/a.mp4","loop":true}},
            {"type":"SurfaceView"},{"type":"TextureView"}]}""") as NativeSpec.Column
        assertEquals(1, (spec.children[0] as NativeSpec.Row).children.size)
        assertEquals(1, (spec.children[1] as NativeSpec.Sheet).children.size)
        val sh = map("""{"type":"BottomSheet","attributes":{"hideable":true,"hideFriction":0.25}}""") as NativeSpec.Sheet
        assertEquals(true, sh.hideable); assertEquals(0.25f, sh.hideFriction)
        val chipOff = map("""{"type":"Chip","attributes":{"text":"c","ensureMinTouchTargetSize":"false","chipMinTouchTargetSize":"60dp"}}""") as NativeSpec.Chip
        assertEquals(0f, chipOff.touchTargetDp)
        val sh2 = map("""{"type":"BottomSheet"}""") as NativeSpec.Sheet
        assertEquals(null, sh2.hideable); assertEquals(0.1f, sh2.hideFriction)
        assertEquals("Find", (spec.children[2] as NativeSpec.TextField).hint)
        val sn = spec.children[3] as NativeSpec.Snack
        assertEquals("Saved", sn.text); assertEquals("Undo", sn.actionText); assertEquals("undo", sn.action)
        assertEquals(false, sn.animated)
        assertTrue((map("""{"type":"Snackbar","attributes":{"text":"x","animated":true}}""") as NativeSpec.Snack).animated)
        val v = spec.children[4] as NativeSpec.Media
        assertEquals(NativeSpec.MediaKind.VIDEO, v.kind); assertEquals(true, v.loop)
        assertEquals(NativeSpec.MediaKind.SURFACE, (spec.children[5] as NativeSpec.Media).kind)
        assertEquals(NativeSpec.MediaKind.TEXTURE, (spec.children[6] as NativeSpec.Media).kind)
    }

    @Test fun imageAndSpacerMap() {
        val spec = map("""{"type":"LinearLayout","children":[
            {"type":"ImageView","attributes":{"src":"@drawable/logo","contentDescription":"Logo","width":"48dp","height":"48dp"}},
            {"type":"Space","attributes":{"width":"8dp","height":"16dp"}}]}""") as NativeSpec.Column
        val img = spec.children[0] as NativeSpec.Image
        assertEquals("logo", img.drawableName); assertEquals("Logo", img.contentDescription); assertEquals(48f, img.widthDp)
        val sp = spec.children[1] as NativeSpec.Spacer
        assertEquals(8f, sp.widthDp); assertEquals(16f, sp.heightDp)
    }

    @Test fun commonStyleBecomesAStyledWrapper() {
        val spec = map("""{"type":"LinearLayout","children":[
            {"type":"TextView","attributes":{"text":"a","background":"#112233","alpha":0.5,"visibility":"invisible"},
             "layoutParams":{"width":"match_parent","height":"48dp","weight":1,"margin":"8dp"}}]}""") as NativeSpec.Column
        val styled = spec.children.single() as NativeSpec.Styled
        assertTrue(styled.child is NativeSpec.Text)
        val st = styled.style
        assertEquals(0xFF112233.toInt(), st.backgroundArgb)
        assertEquals(0.5f, st.alpha); assertEquals(NativeSpec.Visibility.INVISIBLE, st.visibility)
        assertTrue(st.fillWidth); assertEquals(48f, st.heightDp); assertEquals(1f, st.weight); assertEquals(8f, st.marginDp)
    }

    @Test fun goneViewsAreDroppedAndPlainViewsAreNotWrapped() {
        val spec = map("""{"type":"LinearLayout","children":[
            {"type":"TextView","attributes":{"text":"hidden","visibility":"gone"}},
            {"type":"TextView","attributes":{"text":"plain"}}]}""") as NativeSpec.Column
        assertEquals(1, spec.children.size)
        assertTrue(spec.children.single() is NativeSpec.Text)
    }

    @Test fun textStyleProgressRadioAndDivider() {
        val spec = map("""{"type":"LinearLayout","children":[
            {"type":"TextView","attributes":{"text":"b","textStyle":"bold|italic","maxLines":2}},
            {"type":"ProgressBar","attributes":{"progress":40,"max":80}},
            {"type":"ProgressBar","attributes":{"indeterminate":true}},
            {"type":"RadioButton","attributes":{"text":"r","checked":true},"interaction":{"onCheckedChanged":{"action":"pick"}}},
            {"type":"View","attributes":{"height":"1dp","background":"#CCCCCC"}}]}""") as NativeSpec.Column
        val t = spec.children[0] as NativeSpec.Text
        assertTrue(t.bold); assertTrue(t.italic); assertEquals(2, t.maxLines)
        val p = spec.children[1] as NativeSpec.Progress
        assertEquals(0.5f, p.fraction); assertEquals(false, p.indeterminate)
        assertEquals(true, (spec.children[2] as NativeSpec.Progress).indeterminate)
        val r = spec.children[3] as NativeSpec.RadioButton
        assertEquals(true, r.checked); assertEquals("pick", r.action)
        assertTrue(spec.children[4] is NativeSpec.Styled)
    }

    @Test fun gravityAndPerSideInsetsMap() {
        val spec = map("""{"type":"LinearLayout","attributes":{"gravity":"center_horizontal|bottom"},"children":[
            {"type":"TextView","attributes":{"text":"t","gravity":"center","paddingStart":"4dp","paddingTop":"2dp"},
             "layoutParams":{"marginLeft":"6dp","marginBottom":"3dp"}}]}""") as NativeSpec.Column
        assertEquals("center_horizontal|bottom", spec.gravity)
        val styled = spec.children.single() as NativeSpec.Styled
        assertEquals(NativeSpec.Insets(6f, 0f, 0f, 3f), styled.style.margin)
        assertEquals(NativeSpec.Insets(0f, 2f, 0f, 0f, start = 4f), styled.style.padding)
        assertEquals("center", (styled.child as NativeSpec.Text).gravity)
    }

    @Test fun horizontalAndVerticalInsetsShorthands() {
        val spec = map("""{"type":"FrameLayout","children":[
            {"type":"TextView","attributes":{"text":"t","paddingHorizontal":"5dp","paddingVertical":"7dp"}}]}""") as NativeSpec.Box
        val st = (spec.children.single() as NativeSpec.Styled).style
        assertEquals(NativeSpec.Insets(5f, 7f, 5f, 7f), st.padding)
    }

    @Test fun itemAnimatorAttrDisablesItemAnimationsAtNull() {
        val on = map("{\"type\":\"RecyclerView\",\"id\":\"a\"}") as NativeSpec.ItemList
        val named = map("{\"type\":\"RecyclerView\",\"id\":\"b\",\"attributes\":{\"itemAnimator\":\"androidx.recyclerview.widget.DefaultItemAnimator\"}}") as NativeSpec.ItemList
        val off = map("{\"type\":\"RecyclerView\",\"id\":\"c\",\"attributes\":{\"itemAnimator\":\"@null\"}}") as NativeSpec.ItemList
        assertTrue(on.itemAnimator)
        assertTrue(named.itemAnimator)
        assertTrue(!off.itemAnimator)
    }

    @Test fun cacheLayerIsMapped() {
        val st = (map("{\"type\":\"FrameLayout\",\"attributes\":{\"cacheLayer\":\"true\"}}") as NativeSpec.Styled).style
        assertTrue(st.cacheLayer)
        val plain = map("{\"type\":\"FrameLayout\"}")
        assertFalse(plain is NativeSpec.Styled && plain.style.cacheLayer)
    }

    @Test fun layerTypeIsMapped() {
        // The per-call alpha of none is a hardware-render-path behaviour: the software test canvas replays a RenderNode's
        // alpha as a group, so only the mapping is asserted here (hardware/software compositing is pixel-tested).
        assertEquals("none", (map("{\"type\":\"FrameLayout\",\"attributes\":{\"layerType\":\"none\",\"alpha\":\"0.5\"}}") as NativeSpec.Styled).style.layerType)
        assertEquals("hardware", (map("{\"type\":\"FrameLayout\",\"attributes\":{\"layerType\":\"hardware\"}}") as NativeSpec.Styled).style.layerType)
        assertEquals("software", (map("{\"type\":\"FrameLayout\",\"attributes\":{\"layerType\":\"software\"}}") as NativeSpec.Styled).style.layerType)
        val bogus = map("{\"type\":\"FrameLayout\",\"attributes\":{\"layerType\":\"quantum\"}}")
        assertFalse(bogus is NativeSpec.Styled && bogus.style.layerType.isNotEmpty())
    }

    @Test fun hasFixedSizeIsParsedThoughItNeedsNoCodePath() {
        // A lazy list's own size comes from its modifiers and constraints alone, never from its items, so
        // RecyclerView's hasFixedSize=true case is the only behaviour; the flag is parsed, not acted on.
        assertTrue((map("{\"type\":\"RecyclerView\",\"id\":\"a\",\"attributes\":{\"hasFixedSize\":\"true\"}}") as NativeSpec.ItemList).hasFixedSize)
        assertFalse((map("{\"type\":\"RecyclerView\",\"id\":\"b\"}") as NativeSpec.ItemList).hasFixedSize)
    }

    @Test fun sliderCenteredIsMappedAndDefaultsToTheMidpoint() {
        val s = map("{\"type\":\"Slider\",\"attributes\":{\"valueFrom\":0,\"valueTo\":100,\"centered\":\"true\"}}") as NativeSpec.Slider
        assertTrue(s.look.centered)
        assertEquals("a centered slider with no written value starts at the midpoint", 50f, s.value, 0.01f)
        val written = map("{\"type\":\"Slider\",\"attributes\":{\"valueFrom\":0,\"valueTo\":100,\"value\":25,\"centered\":\"true\"}}") as NativeSpec.Slider
        assertEquals(25f, written.value, 0.01f)
        val plain = map("{\"type\":\"Slider\",\"attributes\":{\"valueFrom\":0,\"valueTo\":100}}") as NativeSpec.Slider
        assertFalse(plain.look.centered)
        assertEquals(0f, plain.value, 0.01f)
    }

    @Test fun completionHintIsMapped() {
        val f = map("{\"type\":\"AutoCompleteTextView\",\"attributes\":{\"completionHint\":\"Pick one\"}}") as NativeSpec.TextField
        assertEquals("Pick one", f.completionHint)
        val plain = map("{\"type\":\"EditText\",\"attributes\":{\"completionHint\":\"Pick one\"}}") as NativeSpec.TextField
        assertEquals("not an AutoComplete attr", "", plain.completionHint)
    }

    @Test fun cardCheckedIconAttrsAreMapped() {
        val card = map("{\"type\":\"MaterialCardView\",\"attributes\":{\"cardCheckable\":\"true\",\"checkedIcon\":\"@drawable/morpho_test_square\",\"checkedIconTint\":\"#FF0000\",\"checkedIconSize\":\"18dp\",\"checkedIconMargin\":\"6dp\",\"checkedIconGravity\":\"bottom_start\"}}") as NativeSpec.Styled
        val st = card.style
        assertEquals("morpho_test_square", st.cardCheckedIcon)
        assertEquals(0xFFFF0000.toInt(), st.cardCheckedIconTintArgb)
        assertEquals(18f, st.cardCheckedIconSizeDp, 0.01f)
        assertEquals(6f, st.cardCheckedIconMarginDp, 0.01f)
        assertFalse(st.cardCheckedIconEnd)
        assertTrue(st.cardCheckedIconBottom)
        // Defaults: top_end gravity, 24dp size, no margin, and the Material checked-icon tint default while no tint is written.
        val plain = (map("{\"type\":\"MaterialCardView\",\"attributes\":{\"cardCheckable\":\"true\",\"checkedIcon\":\"@drawable/morpho_test_square\"}}") as NativeSpec.Styled).style
        assertTrue(plain.cardCheckedIconEnd)
        assertFalse(plain.cardCheckedIconBottom)
        assertEquals(24f, plain.cardCheckedIconSizeDp, 0.01f)
        assertEquals(0f, plain.cardCheckedIconMarginDp, 0.01f)
        assertEquals("?attr/colorSecondary", plain.cardCheckedIconTintRef)
        // A card without checkedIcon carries no overlay (Material3 cards ship no default icon).
        val none = (map("{\"type\":\"MaterialCardView\",\"attributes\":{\"cardCheckable\":\"true\"}}") as NativeSpec.Styled).style
        assertEquals("", none.cardCheckedIcon)
        assertEquals(null, none.cardCheckedIconTintRef)
    }

    @Test fun cardCheckableMaxElevationAndRippleAreMapped() {
        val card = map("{\"type\":\"MaterialCardView\",\"attributes\":{\"cardCheckable\":\"true\",\"checked\":\"true\",\"cardCheckedStrokeColor\":\"#FF0000\",\"cardRippleColor\":\"#0000FF\",\"cardElevation\":\"8dp\",\"cardMaxElevation\":\"2dp\"}}") as NativeSpec.Styled
        val st = card.style
        assertTrue(st.checkable)
        assertTrue(st.checked)
        assertEquals(0xFFFF0000.toInt(), st.checkedStrokeArgb)
        assertEquals(0xFF0000FF.toInt(), st.rippleArgb)
        assertEquals(2f, st.elevationDp, 0.01f)
    }

    @Test fun checkBoxErrorShownAndAccessibilityLabelMap() {
        val cb = map("""{"type":"MaterialCheckBox","attributes":{"text":"x","errorShown":"true","errorAccessibilityLabel":"invalid date"}}""") as NativeSpec.CheckBox
        assertTrue(cb.errorShown)
        assertEquals("invalid date", cb.errorLabel)
        val plain = map("""{"type":"CheckBox","attributes":{"text":"x"}}""") as NativeSpec.CheckBox
        assertEquals(false, plain.errorShown)
        assertEquals("", plain.errorLabel)
    }

    @Test fun useMaterialThemeColorsMapsOnCheckBoxAndRadioButton() {
        val cb = map("""{"type":"MaterialCheckBox","attributes":{"text":"x","useMaterialThemeColors":"true"}}""") as NativeSpec.CheckBox
        assertTrue(cb.useMaterialThemeColors)
        val plain = map("""{"type":"MaterialCheckBox","attributes":{"text":"x"}}""") as NativeSpec.CheckBox
        assertEquals(false, plain.useMaterialThemeColors)
        val rb = map("""{"type":"MaterialRadioButton","attributes":{"text":"x","useMaterialThemeColors":"true"}}""") as NativeSpec.RadioButton
        assertTrue(rb.useMaterialThemeColors)
        val rbPlain = map("""{"type":"RadioButton","attributes":{"text":"x"}}""") as NativeSpec.RadioButton
        assertEquals(false, rbPlain.useMaterialThemeColors)
    }

    @Test fun useMaterialThemeColorsBringsTheThemeTints() {
        val cb = map("""{"type":"MaterialCheckBox","attributes":{"text":"x","useMaterialThemeColors":"true"}}""") as NativeSpec.CheckBox
        assertEquals("?attr/colorControlActivated", cb.tints["themeChecked"])
        assertEquals("?attr/colorOnSurface", cb.tints["themeOnSurface"])
        val plain = map("""{"type":"MaterialCheckBox","attributes":{"text":"x"}}""") as NativeSpec.CheckBox
        assertEquals(null, plain.tints["themeChecked"])
        val rb = map("""{"type":"MaterialRadioButton","attributes":{"text":"x","useMaterialThemeColors":"true"}}""") as NativeSpec.RadioButton
        assertEquals("?attr/colorControlActivated", rb.tints["themeChecked"])
    }

    @Test fun hintAnimationEnabledMapsAndDefaultsToTrue() {
        val off = map("""{"type":"TextInputLayout","attributes":{"hint":"Email","hintAnimationEnabled":"false"},"children":[{"type":"TextInputEditText"}]}""") as NativeSpec.TextField
        assertEquals(false, off.hintAnimation)
        val unset = map("""{"type":"TextInputLayout","attributes":{"hint":"Email"},"children":[{"type":"TextInputEditText"}]}""") as NativeSpec.TextField
        assertTrue(unset.hintAnimation)
    }

    @Test fun collapsingToolbarScrimAndCollapseModesMap() {
        val ct =
            map(
                """{"type":"CollapsingToolbarLayout","attributes":{"scrimVisibleHeightTrigger":"120dp","scrimAnimationDuration":"250","titleCollapseMode":"fade"},
                "children":[{"type":"TextView","attributes":{"text":"a"},"layoutParams":{"collapseMode":"parallax","collapseParallaxMultiplier":"0.3"}},{"type":"TextView","attributes":{"text":"b"},"layoutParams":{"layout_collapseMode":"pin"}},{"type":"TextView","attributes":{"text":"c"}}]}""",
            ) as NativeSpec.CollapsingToolbar
        assertEquals(120f, ct.scrimTriggerDp)
        assertEquals(250, ct.scrimDurationMs)
        assertTrue(ct.titleFade)
        assertEquals(listOf("parallax" to 0.3f, "pin" to 0.5f, "" to 0.5f), ct.collapseModes)
        val plain = map("""{"type":"CollapsingToolbarLayout"}""") as NativeSpec.CollapsingToolbar
        assertEquals(-1f, plain.scrimTriggerDp)
        assertEquals(-1, plain.scrimDurationMs)
        assertEquals(false, plain.titleFade)
        assertTrue(plain.collapseModes.isEmpty())
    }

    @Test fun layoutAnimationRefMapsOnViewGroups() {
        val col = map("""{"type":"LinearLayout","attributes":{"layoutAnimation":"@anim/morpho_test_fall_down"}}""") as NativeSpec.Column
        assertEquals("@anim/morpho_test_fall_down", col.layoutAnimationRef)
        val row = map("""{"type":"LinearLayout","attributes":{"orientation":"horizontal","layoutAnimation":"@anim/x"}}""") as NativeSpec.Row
        assertEquals("@anim/x", row.layoutAnimationRef)
        val box = map("""{"type":"FrameLayout","attributes":{"layoutAnimation":"@anim/x"}}""") as NativeSpec.Box
        assertEquals("@anim/x", box.layoutAnimationRef)
        assertEquals("", (map("""{"type":"FrameLayout"}""") as NativeSpec.Box).layoutAnimationRef)
    }

    @Test fun cardCompatPaddingMatchesMaterialCardView() {
        val base = androidx.test.core.app.ApplicationProvider.getApplicationContext<android.content.Context>()
        val density = base.resources.displayMetrics.density
        // MaterialCardView refuses a non-Material theme, so wrap the context in the test's Material theme.
        val ctx = android.view.ContextThemeWrapper(base, com.morpho.R.style.MorphoTestMaterial)
        val real = com.google.android.material.card.MaterialCardView(ctx)
        real.setCardElevation(4f * density)
        real.maxCardElevation = 6f * density
        real.radius = 10f * density
        real.useCompatPadding = true
        real.preventCornerOverlap = true
        real.measure(0, 0)
        val card = map("{\"type\":\"MaterialCardView\",\"attributes\":{\"cardElevation\":\"4dp\",\"cardMaxElevation\":\"6dp\",\"cardCornerRadius\":\"10dp\",\"cardUseCompatPadding\":\"true\"}}") as NativeSpec.Styled
        val pad = card.style.padding
        assertEquals("compat padding left follows MaterialCardView", real.paddingLeft / density, pad.left, 1f)
        assertEquals("compat padding top follows MaterialCardView", real.paddingTop / density, pad.top, 1f)
    }

    @Test fun fabCompatPaddingMatchesTheRealButton() {
        val base = androidx.test.core.app.ApplicationProvider.getApplicationContext<android.content.Context>()
        val density = base.resources.displayMetrics.density
        val ctx = android.view.ContextThemeWrapper(base, com.morpho.R.style.MorphoTestMaterial)
        for ((attr, size) in listOf("normal" to com.google.android.material.floatingactionbutton.FloatingActionButton.SIZE_NORMAL, "mini" to com.google.android.material.floatingactionbutton.FloatingActionButton.SIZE_MINI)) {
            val real = com.google.android.material.floatingactionbutton.FloatingActionButton(ctx)
            real.size = size
            real.useCompatPadding = true
            real.measure(0, 0)
            val fab = map("{\"type\":\"FloatingActionButton\",\"attributes\":{\"fabSize\":\"" + attr + "\",\"useCompatPadding\":\"true\"}}") as NativeSpec.Styled
            val pad = fab.style.padding
            val own = if (attr == "mini") 40f else 56f
            assertEquals(attr + " horizontal", (real.measuredWidth / density - own) / 2f, pad.left, 1f)
            assertEquals(attr + " vertical", (real.measuredHeight / density - own) / 2f, pad.top, 1f)
        }
    }

    @Test fun recyclerViewBecomesAnItemListWithTemplateAndLayoutKind() {
        val spec = map("""{"type":"RecyclerView","id":"feed","attributes":{"layoutManager":"grid","spanCount":3,"orientation":"vertical","reverseLayout":true},
            "children":[{"type":"TextView","attributes":{"text":"@{item.title}"}}]}""") as NativeSpec.ItemList
        assertEquals("feed", spec.listId)
        assertEquals(NativeSpec.ListKind.GRID, spec.kind)
        assertEquals(3, spec.spans); assertTrue(spec.reverse); assertTrue(spec.vertical)
        assertEquals("TextView", spec.template!!.type)
    }

    @Test fun listViewAndHorizontalRecyclerMap() {
        assertEquals("none", (map("""{"type":"ListView","id":"l"}""") as NativeSpec.ItemList).choiceMode)
        assertEquals("multiple", (map("""{"type":"ListView","id":"l","attributes":{"choiceMode":"multiple"}}""") as NativeSpec.ItemList).choiceMode)
        assertEquals("multiplemodal", (map("""{"type":"ListView","id":"l","attributes":{"choiceMode":"multipleModal"}}""") as NativeSpec.ItemList).choiceMode)
        assertEquals("tap", (map("""{"type":"ListView","id":"l","interaction":{"onItemClick":{"action":"tap"}}}""") as NativeSpec.ItemList).action)
        val lv = map("""{"type":"ListView","id":"l"}""") as NativeSpec.ItemList
        assertEquals(NativeSpec.ListKind.LINEAR, lv.kind); assertEquals(null, lv.template)
        val h = map("""{"type":"RecyclerView","id":"h","attributes":{"orientation":"horizontal"}}""") as NativeSpec.ItemList
        assertEquals(false, h.vertical)
    }

    @Test fun itemBindingFillsTemplateFromTheItem() {
        val tpl = com.morpho.core.parser.LayoutNode(
            type = "TextView",
            attributes = mapOf("text" to "Hi @{item.name}!", "textColor" to "#FF0000"),
            bindings = mapOf("contentDescription" to "@{item.name}"),
            children = listOf(com.morpho.core.parser.LayoutNode(type = "TextView", attributes = mapOf("text" to "@{item.n}")))
        )
        val out = NativeItemBinder.bind(tpl, mapOf("name" to "Sam", "n" to 4))
        assertEquals("Hi Sam!", out.attributes!!["text"])
        assertEquals("#FF0000", out.attributes!!["textColor"])
        assertEquals("Sam", out.bindings!!["contentDescription"])
        assertEquals("4", out.children!![0].attributes!!["text"])
        // Missing keys render as empty text, never as a crash or a leftover placeholder.
        assertEquals("", NativeItemBinder.bind(tpl, emptyMap()).children!![0].attributes!!["text"])
    }

    @Test fun webViewChipFabAndHorizontalScrollMap() {
        val spec = map("""{"type":"LinearLayout","children":[
            {"type":"WebView","attributes":{"url":"https://example.com"}},
            {"type":"Chip","attributes":{"text":"tag"}},
            {"type":"FloatingActionButton","interaction":{"onClick":{"action":"add"}}},
            {"type":"HorizontalScrollView","children":[{"type":"TextView","attributes":{"text":"x"}}]}]}""") as NativeSpec.Column
        assertEquals("https://example.com", (spec.children[0] as NativeSpec.WebView).url)
        assertEquals("tag", (spec.children[1] as NativeSpec.Chip).text)
        assertEquals("add", (spec.children[2] as NativeSpec.Fab).action)
        assertTrue(spec.children[3] is NativeSpec.HScroll)
    }

    @Test fun textAndImageKeepTheirExtraAttrs() {
        val spec = map("""{"type":"LinearLayout","children":[
            {"type":"TextView","attributes":{"text":"x","fontFamily":"monospace","lineSpacingExtra":"4","lineSpacingMultiplier":1.5,"shadowColor":"#80000000","shadowDx":1,"shadowDy":2,"shadowRadius":3,"textAlignment":"center"}},
            {"type":"ImageView","attributes":{"src":"@drawable/a","scaleType":"centerCrop"}}]}""") as NativeSpec.Column
        val t = spec.children[0] as NativeSpec.Text
        assertEquals("monospace", t.fontFamily)
        assertEquals(4f, t.lineSpacingExtraSp, 0.01f)
        assertEquals(1.5f, t.lineSpacingMultiplier, 0.01f)
        assertEquals(0x80000000.toInt(), t.shadowArgb)
        assertEquals(3f, t.shadowRadius, 0.01f)
        assertEquals("center", t.textAlignment)
        assertEquals("centerCrop", (spec.children[1] as NativeSpec.Image).scaleType)
    }

    @Test fun minAndMaxSizesReachTheStyle() {
        val spec = map("""{"type":"LinearLayout","children":[
            {"type":"TextView","attributes":{"text":"x","minWidth":"48dp","maxWidth":"200dp","minHeight":"20","maxHeight":"90"}}]}""") as NativeSpec.Column
        val st = (spec.children[0] as NativeSpec.Styled).style
        assertEquals(48f, st.minWidthDp, 0.01f)
        assertEquals(200f, st.maxWidthDp, 0.01f)
        assertEquals(20f, st.minHeightDp, 0.01f)
        assertEquals(90f, st.maxHeightDp, 0.01f)
    }

    @Test fun textDrawablesAutoLinkAndFieldColorsMap() {
        val spec = map("""{"type":"LinearLayout","children":[
            {"type":"TextView","attributes":{"text":"x","drawableStart":"@drawable/a","drawableRight":"@drawable/b","drawablePadding":"8","autoLink":"web|email"}},
            {"type":"EditText","attributes":{"textColor":"#ff0000","textColorHint":"#00ff00"}}]}""") as NativeSpec.Column
        val t = spec.children[0] as NativeSpec.Text
        assertEquals("a", t.drawableStart)
        assertEquals("b", t.drawableEnd)
        assertEquals(8f, t.drawablePaddingDp, 0.01f)
        assertEquals("web|email", t.autoLink)
        val f = spec.children[1] as NativeSpec.TextField
        assertEquals(0xffff0000.toInt(), f.textArgb)
        assertEquals(0xff00ff00.toInt(), f.hintArgb)
    }

    @Test fun fontsAndLineHeightUseRealValues() {
        val ctx = org.robolectric.RuntimeEnvironment.getApplication()
        // Android line height is (descent - ascent) * multiplier + extra.
        assertEquals(30f, com.morpho.compose.nativeui.lineHeightPx(-12f, 4f, 1.5f, 6f), 0.001f)
        assertEquals(20f, com.morpho.compose.nativeui.lineHeightPx(-15f, 5f, 0f, 0f), 0.001f)
        // A font resource that does not exist keeps the default; a system name gives a real typeface; a basic family needs none.
        assertEquals(null, com.morpho.compose.nativeui.typefaceFor(ctx, "@font/nope"))
        assertTrue(com.morpho.compose.nativeui.typefaceFor(ctx, "sans-serif-medium") != null)
        assertTrue(com.morpho.compose.nativeui.fontFamilyFor(ctx, "serif") != null)
        assertEquals(null, com.morpho.compose.nativeui.fontFamilyFor(ctx, ""))
    }

    @Test fun autoLinkMakesLinksLikeTheViewPath() {
        val text = "Mail a@b.com or see https://example.com now"
        val links = com.morpho.compose.nativeui.linkified(text, "web|email").getLinkAnnotations(0, text.length)
        assertEquals(setOf("mailto:a@b.com", "https://example.com"), links.map { (it.item as androidx.compose.ui.text.LinkAnnotation.Url).url }.toSet())
        assertEquals(0, com.morpho.compose.nativeui.linkified(text, "").getLinkAnnotations(0, text.length).size)
        assertEquals(0, com.morpho.compose.nativeui.linkified(text, "phone").getLinkAnnotations(0, text.length).size)
        // map must not crash and must keep the text whatever the address finder returns here.
        assertEquals(text, com.morpho.compose.nativeui.linkified(text, "map").text)
        assertEquals(text, com.morpho.compose.nativeui.linkified(text, "all").text)
    }

    @Test fun fabKeepsItsIconName() {
        val spec = map("""{"type":"LinearLayout","children":[
            {"type":"FloatingActionButton","attributes":{"srcCompat":"@drawable/ic_add"}},
            {"type":"FloatingActionButton"}]}""") as NativeSpec.Column
        assertEquals("ic_add", (spec.children[0] as NativeSpec.Fab).iconName)
        assertEquals("", (spec.children[1] as NativeSpec.Fab).iconName)
    }

    @Test fun fabBorderWidthMaps() {
        val spec = map("""{"type":"FloatingActionButton","attributes":{"borderWidth":"4dp"}}""") as NativeSpec.Fab
        assertEquals(4f, spec.borderWidthDp, 0.01f)
        assertEquals(0f, (map("""{"type":"FloatingActionButton"}""") as NativeSpec.Fab).borderWidthDp, 0.01f)
    }

    @Test fun constraintLayoutKeepsEachChildsConstraints() {
        val spec = map("""{"type":"ConstraintLayout","children":[
            {"type":"TextView","id":"title","attributes":{"text":"t"},"layoutParams":{"width":"wrap_content","layout_constraintStart_toStartOf":"parent","layout_constraintTop_toTopOf":"parent"}},
            {"type":"Button","id":"go","attributes":{"text":"g"},"layoutParams":{"width":"0dp","layout_constraintStart_toEndOf":"@id/title","layout_constraintEnd_toEndOf":"parent","layout_constraintHorizontal_bias":0.3}}]}""") as NativeSpec.ConstraintBox
        assertEquals(2, spec.children.size)
        assertEquals("title", spec.children[0].id)
        assertEquals("parent", spec.children[0].constraints["starttostart"])
        val go = spec.children[1]
        assertTrue(go.matchWidth)
        assertEquals("@id/title", go.constraints["starttoend"])
        assertTrue(go.spec is NativeSpec.Button)
    }

    @Test fun shapeDrawableAttributesMapToStyle() {
        val spec = map("""{"type":"LinearLayout","children":[
            {"type":"TextView","attributes":{"text":"a","background":"#FFFFFF","cornerRadius":"12dp","strokeColor":"#000000","strokeWidth":"2dp",
              "elevation":"4dp","backgroundPressed":"#EEEEEE"}},
            {"type":"TextView","attributes":{"text":"b","gradient":"linear(#FF0000,#0000FF,90)"}}]}""") as NativeSpec.Column
        val a = (spec.children[0] as NativeSpec.Styled).style
        assertEquals(12f, a.cornerDp); assertEquals(0xFF000000.toInt(), a.strokeArgb); assertEquals(2f, a.strokeDp)
        assertEquals(4f, a.elevationDp); assertEquals(0xFFEEEEEE.toInt(), a.stateBackgrounds["pressed"])
        val g = (spec.children[1] as NativeSpec.Styled).style.gradient!!
        assertEquals(listOf(0xFFFF0000.toInt(), 0xFF0000FF.toInt()), g.colors); assertEquals(90f, g.angle)
    }

    @Test fun badGradientIsIgnoredNotACrash() {
        val spec = map("""{"type":"TextView","attributes":{"text":"b","gradient":"linear(nonsense)"}}""")
        assertTrue(spec is NativeSpec.Text)
    }

    @org.junit.Test fun stateSelectorPriority() {
        val m = mapOf("pressed" to 1, "selected" to 2, "disabled" to 3, "checked" to 4)
        assertEquals(3, StateSelector.pick(0, m, setOf("pressed", "disabled")))
        assertEquals(1, StateSelector.pick(0, m, setOf("pressed", "selected")))
        assertEquals(2, StateSelector.pick(0, m, setOf("selected", "checked")))
        assertEquals(0, StateSelector.pick(0, m, setOf("focused")))
        assertEquals(null, StateSelector.pick(null, emptyMap(), setOf("pressed")))
    }

    @Test fun appBarsMapTitleSubtitleAndItems() {
        val top = map("""{"type":"TopAppBar","attributes":{"title":"Inbox","subtitle":"3 new","menuItems":"Search, Share"},"interaction":{"onMenuItemClick":{"action":"menu"}}}""") as NativeSpec.AppBar
        assertEquals("Inbox", top.title); assertEquals("3 new", top.subtitle); assertEquals(listOf("Search", "Share"), top.items)
        assertEquals("menu", top.action); assertTrue(!top.bottom)
        assertTrue((map("""{"type":"BottomAppBar"}""") as NativeSpec.AppBar).bottom)
    }

    @Test fun importantForAccessibilityMapsToTheStyle() {
        fun acc(v: String) = ((map("""{"type":"LinearLayout","children":[{"type":"TextView","attributes":{"text":"x","importantForAccessibility":"$v"}}]}""") as NativeSpec.Column).children.single() as NativeSpec.Styled).style.accessibility
        assertEquals("no", acc("no"))
        assertEquals("noHideDescendants", acc("noHideDescendants"))
        val plain = (map("""{"type":"LinearLayout","children":[{"type":"TextView","attributes":{"text":"x","importantForAccessibility":"yes"}}]}""") as NativeSpec.Column).children.single()
        assertTrue("yes keeps the default, so no wrapper", plain !is NativeSpec.Styled)
    }

    @Test fun progressDelaysAndGoneAreKept() {
        val p = (map("""{"type":"CircularProgressIndicator","attributes":{"indeterminate":"true","showDelay":"300","minHideDelay":"500","visibility":"gone"}}""") as NativeSpec.Progress)
        assertEquals(300, p.showDelayMs)
        assertEquals(500, p.minHideDelayMs)
        assertTrue(p.gone)
        assertTrue("gone without a delay is still dropped", map("""{"type":"CircularProgressIndicator","attributes":{"visibility":"gone"}}""") is NativeSpec.Unsupported)
    }

    @Test fun autoCompleteMapsSuggestionsAndThreshold() {
        val f = map("""{"type":"MaterialAutoCompleteTextView","attributes":{"simpleItems":"A, B ,C","completionThreshold":"3"}}""") as NativeSpec.TextField
        assertEquals(listOf("A", "B", "C"), f.suggestions)
        assertEquals(3, f.completionThreshold)
        assertEquals(2, (map("""{"type":"AutoCompleteTextView","attributes":{"entries":"A"}}""") as NativeSpec.TextField).completionThreshold)
        assertTrue((map("""{"type":"EditText","attributes":{"entries":"A"}}""") as NativeSpec.TextField).suggestions.isEmpty())
    }
}
