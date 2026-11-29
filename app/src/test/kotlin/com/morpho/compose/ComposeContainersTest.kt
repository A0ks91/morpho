package com.morpho.compose

import com.morpho.compose.nativeui.NativeMapper
import com.morpho.compose.nativeui.NativeSpec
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

    @Test fun aTableIsAColumnOfRows() {
        val table = map("""{"type":"TableLayout","children":[{"type":"TableRow","children":[${text()},${text()}]}]}""")
        assertTrue(table is NativeSpec.Column)
        val row = (table as NativeSpec.Column).children.single()
        assertTrue(row is NativeSpec.Row)
        assertEquals(2, (row as NativeSpec.Row).children.size)
    }

    @Test fun aGridKeepsItsChildrenAndAnAbsoluteLayoutStacksThem() {
        assertEquals(3, (map("""{"type":"GridLayout","children":[${text()},${text()},${text()}]}""") as NativeSpec.Column).children.size)
        assertEquals(2, (map("""{"type":"AbsoluteLayout","children":[${text()},${text()}]}""") as NativeSpec.Box).children.size)
    }

    @Test fun aFlipperDrawsOnlyTheDisplayedChild() {
        for (type in listOf("ViewFlipper", "ViewAnimator", "AdapterViewFlipper", "ViewSwitcher", "ImageSwitcher", "TextSwitcher")) {
            val shown = map("""{"type":"$type","attributes":{"displayedChild":1},"children":[${text("a")},${text("b")},${text("c")}]}""")
            assertTrue("$type -> $shown", shown is NativeSpec.Box)
            val children = (shown as NativeSpec.Box).children
            assertEquals("$type shows one child", 1, children.size)
            assertEquals("$type shows the displayed one", "b", (children[0] as NativeSpec.Text).text)
            // out of range falls back to the first child, never to an empty screen
            assertEquals(1, (map("""{"type":"$type","attributes":{"displayedChild":9},"children":[${text("a")}]}""") as NativeSpec.Box).children.size)
        }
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
