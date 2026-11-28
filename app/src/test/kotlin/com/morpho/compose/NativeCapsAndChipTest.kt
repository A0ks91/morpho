package com.morpho.compose

import com.morpho.compose.nativeui.NativeMapper
import com.morpho.compose.nativeui.NativeSpec
import com.morpho.core.parser.MoshiStreamingParser
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class NativeCapsAndChipTest {
    private fun map(root: String): NativeSpec =
        NativeMapper.map(MoshiStreamingParser().parse("""{"version":1,"root":$root}""".byteInputStream()))

    @Test fun hugeStarAndSpanCountsAreCapped() {
        assertEquals(50, (map("""{"type":"RatingBar","attributes":{"numStars":1000000}}""") as NativeSpec.Rating).stars)
        val grid = map("""{"type":"RecyclerView","attributes":{"layoutManager":"GridLayoutManager","spanCount":100000}}""") as NativeSpec.ItemList
        assertEquals(64, grid.spans)
    }

    @Test fun checkableChipKeepsItsState() {
        val c = map("""{"type":"Chip","attributes":{"text":"x","checkable":true,"checked":true},"interaction":{"onCheckedChanged":{"action":"pick"}}}""") as NativeSpec.Chip
        assertTrue(c.checkable && c.checked)
        assertEquals("pick", c.action)
        val plain = map("""{"type":"Chip","attributes":{"text":"x"}}""") as NativeSpec.Chip
        assertTrue(!plain.checkable)
    }
}
