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

    @Test fun aBottomNavigationIsABarWithItsItems() {
        val bar = map("""{"type":"BottomNavigationView","attributes":{"menuItems":"Home,Search,Me","selectedItem":1}}""")
        assertTrue(bar is NativeSpec.AppBar)
        bar as NativeSpec.AppBar
        assertTrue(bar.bottom)
        assertEquals(listOf("Home", "Search", "Me"), bar.items)
        assertTrue((map("""{"type":"NavigationView","attributes":{"menuItems":"A,B"}}""") as NativeSpec.AppBar).items == listOf("A", "B"))
    }
}
