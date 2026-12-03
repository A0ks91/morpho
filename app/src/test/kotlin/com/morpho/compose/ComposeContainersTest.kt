package com.morpho.compose

import com.morpho.compose.nativeui.NativeMapper
import com.morpho.compose.nativeui.NativeSpec
import com.morpho.compose.nativeui.GridSolver
import com.morpho.compose.nativeui.TableSolver
import com.morpho.core.parser.MoshiStreamingParser
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/** Containers and bars that used to be skipped on the Compose path. */
@RunWith(RobolectricTestRunner::class)
class ComposeContainersTest {
    private fun map(json: String): NativeSpec =
        unwrap(NativeMapper.map(MoshiStreamingParser().parse("""{"version":1,"root":$json}""".byteInputStream())))

    private fun unwrap(spec: NativeSpec): NativeSpec = if (spec is NativeSpec.Styled) unwrap(spec.child) else spec

    private fun text(text: String = "cell") = """{"type":"TextView","attributes":{"text":"$text"}}"""

    @Test fun aTableKeepsItsRowsAndColumns() {
        val table = map("""{"type":"TableLayout","children":[{"type":"TableRow","children":[${text()},${text()}]}]}""")
        assertTrue(table is NativeSpec.Table)
        val row = (table as NativeSpec.Table).rows.single()
        assertEquals(listOf(0, 1), row.map { it.column })
        assertEquals(listOf(1, 1), row.map { it.span })
    }

    @Test fun aTableCellReadsItsColumnAndSpan() {
        val cell = """{"type":"TextView","attributes":{"text":"x"},"layoutParams":{"layout_span":2}}"""
        val jump = """{"type":"TextView","attributes":{"text":"y"},"layoutParams":{"layout_column":3}}"""
        val table = map("""{"type":"TableLayout","children":[{"type":"TableRow","children":[$cell,$jump]}]}""") as NativeSpec.Table
        assertEquals(listOf(0 to 2, 3 to 1), table.rows.single().map { it.column to it.span })
    }

    @Test fun tableColumnsTakeTheWidestCellAndSpansOnlyWidenWhenNeeded() {
        // two columns 10 and 30 wide; a span over both wants 50, so 10 more is shared out
        val w = TableSolver.columnWidths(2, listOf(Triple(0, 1, 10), Triple(1, 1, 30), Triple(0, 2, 50)))
        assertEquals(50, w.sum())
        assertEquals(listOf(15, 35), w.toList())
        // a span that already fits changes nothing
        assertEquals(listOf(10, 30), TableSolver.columnWidths(2, listOf(Triple(0, 1, 10), Triple(1, 1, 30), Triple(0, 2, 20))).toList())
        // a column only a span reaches still gets width
        assertEquals(30, TableSolver.columnWidths(2, listOf(Triple(0, 2, 30))).sum())
    }

    @Test fun anAbsoluteLayoutCarriesEachChildsPosition() {
        val abs = map("""{"type":"AbsoluteLayout","children":[{"type":"TextView","attributes":{"text":"a"},"layoutParams":{"layout_x":"10dp","layout_y":"20dp"}},${text()}]}""") as NativeSpec.Absolute
        assertEquals(10f to 20f, abs.children[0].xDp to abs.children[0].yDp)
        assertEquals(0f to 0f, abs.children[1].xDp to abs.children[1].yDp)
    }

    @Test fun aGridWrapsAtItsColumnCount() {
        val grid = map("""{"type":"GridLayout","attributes":{"columnCount":2},"children":[${text()},${text()},${text()}]}""") as NativeSpec.Grid
        assertEquals(listOf(0 to 0, 0 to 1, 1 to 0), grid.cells.map { it.row to it.column })
    }

    @Test fun aGridReadsTheSchemaColumnAndRowCountNames() {
        // docs/morpho-layout.schema.json names these gridColumnCount and gridRowCount; the plain names are the older spelling.
        val grid = map("""{"type":"GridLayout","attributes":{"gridColumnCount":2},"children":[${text()},${text()},${text()}]}""") as NativeSpec.Grid
        assertEquals(listOf(0 to 0, 0 to 1, 1 to 0), grid.cells.map { it.row to it.column })
        val vertical = map("""{"type":"GridLayout","attributes":{"orientation":"vertical","gridRowCount":2},"children":[${text()},${text()},${text()}]}""") as NativeSpec.Grid
        assertEquals(listOf(0 to 0, 1 to 0, 0 to 1), vertical.cells.map { it.row to it.column })
        // the older plain names still work
        val legacy = map("""{"type":"GridLayout","attributes":{"columnCount":2},"children":[${text()},${text()},${text()}]}""") as NativeSpec.Grid
        assertEquals(listOf(0 to 0, 0 to 1, 1 to 0), legacy.cells.map { it.row to it.column })
    }

    @Test fun listScrollOffsetEstimatesLikeRecyclerViewsScrollListener() {
        // index times the average visible item size, plus how far the first item is scrolled past
        assertEquals(0, com.morpho.compose.nativeui.listScrollPx(0, 0, 40))
        assertEquals(12, com.morpho.compose.nativeui.listScrollPx(0, 12, 40))
        assertEquals(52, com.morpho.compose.nativeui.listScrollPx(1, 12, 40))
        assertEquals(120, com.morpho.compose.nativeui.listScrollPx(3, 0, 40))
        // no size known yet, or a negative offset, never drags the position below zero
        assertEquals(5, com.morpho.compose.nativeui.listScrollPx(2, 5, 0))
        assertEquals(0, com.morpho.compose.nativeui.listScrollPx(0, -3, 40))
    }

    @Test fun gridPlacementHonorsSpansAndExplicitPositions() {
        val cells = GridSolver.place(
            listOf(GridSolver.Item(null, null, columnSpan = 2), GridSolver.Item(null, null), GridSolver.Item(null, null), GridSolver.Item(row = 2, column = 1)),
            columnCount = 3, rowCount = 0, vertical = false,
        )
        assertEquals(listOf(GridSolver.Cell(0, 0, 1, 2), GridSolver.Cell(0, 2, 1, 1), GridSolver.Cell(1, 0, 1, 1), GridSolver.Cell(2, 1, 1, 1)), cells)
        // a row span blocks the cell below it
        val tall = GridSolver.place(listOf(GridSolver.Item(null, null, rowSpan = 2), GridSolver.Item(null, null), GridSolver.Item(null, null)), 2, 0, false)
        assertEquals(listOf(GridSolver.Cell(0, 0, 2, 1), GridSolver.Cell(0, 1, 1, 1), GridSolver.Cell(1, 1, 1, 1)), tall)
        // vertical fills a column first
        val v = GridSolver.place(List(3) { GridSolver.Item(null, null) }, 0, 2, true)
        assertEquals(listOf(0 to 0, 1 to 0, 0 to 1), v.map { it.row to it.column })
    }

    @Test fun gridReadsSpanAttributes() {
        val c = """{"type":"TextView","attributes":{"text":"x"},"layoutParams":{"layout_columnSpan":2}}"""
        val grid = map("""{"type":"GridLayout","attributes":{"columnCount":3},"children":[$c,${text()}]}""") as NativeSpec.Grid
        assertEquals(listOf(2, 1), grid.cells.map { it.columnSpan })
        assertEquals(2, grid.cells[1].column)
    }

    @Test fun tableStretchAndShrinkFitTheAvailableWidth() {
        assertEquals(listOf(10, 90), TableSolver.fit(intArrayOf(10, 30), 100, "1", "").toList())
        assertEquals(listOf(40, 60), TableSolver.fit(intArrayOf(10, 30), 100, "*", "").toList())
        assertEquals(listOf(10, 30), TableSolver.fit(intArrayOf(10, 30), 100, "", "1").toList())
        assertEquals(listOf(10, 10), TableSolver.fit(intArrayOf(10, 30), 20, "", "1").toList())
        assertEquals(listOf(0, 20), TableSolver.fit(intArrayOf(10, 30), 20, "", "*").toList())
        val t = map("""{"type":"TableLayout","attributes":{"stretchColumns":"*","shrinkColumns":"1"},"children":[]}""") as NativeSpec.Table
        assertEquals("*" to "1", t.stretch to t.shrink)
    }

    @Test fun tableFitFollowsAndroidsSinglePassArithmetic() {
        // one pass, equal share, no redistribution when a column runs out: 10 and 30 into 10 shrinks by 15 each
        assertEquals(listOf(0, 15), TableSolver.fit(intArrayOf(10, 30), 10, "", "0,1").toList())
        // the remainder pixel is dropped, as Android does
        assertEquals(listOf(12, 12), TableSolver.fit(intArrayOf(10, 10), 25, "*", "").toList())
        // a named column that does not exist hands its share to the real one
        assertEquals(listOf(10, 90), TableSolver.fit(intArrayOf(10, 30), 100, "1,5", "").toList())
        // nothing named, nothing changes
        assertEquals(listOf(10, 30), TableSolver.fit(intArrayOf(10, 30), 100, "", "").toList())
    }

    @Test fun gridWeightsAndGravityAreRead() {
        val a = """{"type":"TextView","attributes":{"text":"a","gravity":"start"},"layoutParams":{"layout_columnWeight":"1","layout_gravity":"fill_horizontal"}}"""
        val b = """{"type":"TextView","attributes":{"text":"b"},"layoutParams":{"layout_columnWeight":"2","layout_rowWeight":"1","layout_gravity":"center"}}"""
        val grid = map("""{"type":"GridLayout","attributes":{"columnCount":2},"children":[$a,$b]}""") as NativeSpec.Grid
        assertEquals(listOf(1f, 2f), grid.cells.map { it.columnWeight })
        assertEquals(listOf(0f, 1f), grid.cells.map { it.rowWeight })
        assertEquals(listOf("fill_horizontal", "center"), grid.cells.map { it.gravity })
    }

    @Test fun gridSpareRoomGoesToWeightedLinesInProportion() {
        val weights = GridSolver.lineWeights(3, listOf(Triple(0, 1, 1f), Triple(1, 1, 0f), Triple(2, 1, 2f)))
        assertEquals(listOf(1f, 0f, 2f), weights.toList())
        // 30 spare: one third, none, two thirds
        assertEquals(listOf(20, 10, 40), GridSolver.spread(intArrayOf(10, 10, 20), weights, 70).toList())
        // no weights, or no spare room: unchanged
        assertEquals(listOf(10, 10), GridSolver.spread(intArrayOf(10, 10), floatArrayOf(0f, 0f), 100).toList())
        assertEquals(listOf(10, 10), GridSolver.spread(intArrayOf(10, 10), floatArrayOf(1f, 1f), 15).toList())
        // a spanning weight with no weighted column under it is shared equally
        assertEquals(listOf(1f, 1f), GridSolver.lineWeights(2, listOf(Triple(0, 2, 2f))).toList())
        // a weighted column under the span wins
        assertEquals(listOf(3f, 0f), GridSolver.lineWeights(2, listOf(Triple(0, 1, 3f), Triple(0, 2, 2f))).toList())
    }

    @Test fun gridGravityPicksTheAlignmentPerAxis() {
        assertEquals(GridSolver.FILL, GridSolver.align("fill_horizontal", true, false))
        assertEquals(GridSolver.NONE, GridSolver.align("fill_horizontal", false, false))
        assertEquals(GridSolver.CENTER, GridSolver.align("center", true, false))
        assertEquals(GridSolver.CENTER, GridSolver.align("center", false, false))
        assertEquals(GridSolver.HIGH, GridSolver.align("end|bottom", true, false))
        assertEquals(GridSolver.LOW, GridSolver.align("end", true, true))
        assertEquals(GridSolver.HIGH, GridSolver.align("end|bottom", false, false))
        assertEquals(GridSolver.NONE, GridSolver.align("", true, false))
        assertEquals(15, GridSolver.offset(GridSolver.HIGH, 20, 5))
        assertEquals(7, GridSolver.offset(GridSolver.CENTER, 20, 6))
        assertEquals(0, GridSolver.offset(GridSolver.FILL, 20, 20))
    }

    @Test fun aFlipperKeepsItsChildrenAndTheDisplayedIndex() {
        for (type in listOf("ViewFlipper", "ViewAnimator", "AdapterViewFlipper", "ViewSwitcher", "ImageSwitcher", "TextSwitcher")) {
            val shown = map("""{"type":"$type","attributes":{"displayedChild":1},"children":[${text("a")},${text("b")},${text("c")}]}""")
            assertTrue("$type -> $shown", shown is NativeSpec.Flipper)
            shown as NativeSpec.Flipper
            assertEquals(3, shown.children.size)
            assertEquals(1, shown.displayed)
            assertEquals("no animation unless one is named", "", shown.animation)
            assertEquals(0L, shown.autoFlipMs)
        }
    }

    @Test fun aFlipperAnimatesAndAutoStartsFromItsAttributes() {
        val slide = map("""{"type":"ViewFlipper","attributes":{"inAnimation":"@android:anim/slide_in_left","autoStart":true,"flipInterval":1500},"children":[${text("a")},${text("b")}]}""") as NativeSpec.Flipper
        assertEquals("slide", slide.animation)
        assertEquals(1500L, slide.autoFlipMs)
        assertEquals("fade", (map("""{"type":"ViewFlipper","attributes":{"outAnimation":"@anim/dissolve"},"children":[${text()}]}""") as NativeSpec.Flipper).animation)
        // a switcher has no auto flip
        assertEquals(0L, (map("""{"type":"ViewSwitcher","attributes":{"autoStart":true},"children":[${text()},${text()}]}""") as NativeSpec.Flipper).autoFlipMs)
    }

    @Test fun clocksRenderTheirTextOrFormat() {
        assertEquals("12:30", (map("""{"type":"TextClock","attributes":{"text":"12:30"}}""") as NativeSpec.Text).text)
        assertEquals("mm:ss", (map("""{"type":"Chronometer","attributes":{"format":"mm:ss"}}""") as NativeSpec.Text).text)
    }

    @Test fun aBottomNavigationIsANavigationBarWithItsItems() {
        val bar = map("""{"type":"BottomNavigationView","attributes":{"menuItems":"Home,Search,Me","selectedItem":1,"labelVisibilityMode":"labeled"}}""")
        assertTrue(bar is NativeSpec.Rail)
        bar as NativeSpec.Rail
        assertEquals("bottom", bar.kind)
        assertEquals(listOf("Home", "Search", "Me"), bar.items)
        assertEquals(1, bar.selected)
        assertEquals("labeled", bar.labelMode)
        val drawer = map("""{"type":"NavigationView","attributes":{"menuItems":"A,B"}}""") as NativeSpec.Rail
        assertEquals("drawer", drawer.kind)
        assertEquals(listOf("A", "B"), drawer.items)
    }

    @Test fun sliderStepSizeBecomesComposeSteps() {
        assertEquals(9, com.morpho.compose.nativeui.SliderSteps.between(0f, 100f, 10f))
        assertEquals(0, com.morpho.compose.nativeui.SliderSteps.between(0f, 100f, 0f))
        assertEquals(0, com.morpho.compose.nativeui.SliderSteps.between(0f, 100f, 100f))
        assertEquals(0, com.morpho.compose.nativeui.SliderSteps.between(5f, 5f, 1f))
        val slider = map("""{"type":"Slider","attributes":{"valueFrom":0,"valueTo":50,"stepSize":5}}""") as NativeSpec.Slider
        assertEquals(5f, slider.stepSize)
    }
}
