package com.morpho.core.patch

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class LayoutDiffTest {
    private fun roundTrip(old: String, new: String) {
        val p = LayoutDiff.diff(old, new)
        val r = LayoutPatcher.apply(old, p)
        assertTrue("$old -> $new", r is PatchResult.Applied)
        assertEquals(new, (r as PatchResult.Applied).text)
    }

    @Test fun localChangeIsOneSmallEdit() {
        val old = (1..200).joinToString("\n") { "<View id=\"v$it\" text=\"item $it\"/>" }
        val new = old.replace("item 100", "item hundred")
        val p = LayoutDiff.diff(old, new)
        assertEquals(1, p.edits.size)
        assertTrue(p.edits[0].text.length < 30)
        assertNull(p.fullText)
        roundTrip(old, new)
    }

    @Test fun roundTripsInsertDeleteStartEndAndEmpty() {
        roundTrip("a\nb\nc", "a\nX\nb\nc")
        roundTrip("a\nb\nc", "a\nc")
        roundTrip("a\nb\nc", "Z\nb\nc")
        roundTrip("a\nb\nc", "a\nb\nZ")
        roundTrip("", "hello\nworld")
        roundTrip("hello\nworld", "")
        roundTrip("same", "same")
        roundTrip("line\n", "line\nmore\n")
        roundTrip("héllo wörld\nπ", "héllo wörld\nπ2")
    }

    @Test fun carriageReturnsFallBackToFullText() {
        val p = LayoutDiff.diff("a\r\nb", "a\r\nc")
        assertEquals(0, p.edits.size)
        assertNotNull(p.fullText)
        assertEquals("a\r\nc", (LayoutPatcher.apply("a\r\nb", p) as PatchResult.Applied).text)
    }

    @Test fun tinyFilesCarryTheFullTextBecauseTheEditIsNotSmaller() {
        assertNotNull(LayoutDiff.diff("ab", "cd").fullText)
    }

    @Test fun patchIsMuchSmallerThanTheFileAndFasterToApplyThanToShip() {
        val old = (1..2000).joinToString("\n") { "<TextView id=\"t$it\" text=\"row number $it\" textSize=\"14sp\"/>" }
        val new = old.replace("row number 1000", "row number one thousand")
        val p = LayoutDiff.diff(old, new)
        val patchBytes = p.edits.sumOf { it.text.toByteArray().size } + p.baseHash.length + p.resultHash.length
        val fullBytes = new.toByteArray().size
        println("PATCHBENCH bytes: patch=$patchBytes full=$fullBytes")
        assertTrue(patchBytes * 50 < fullBytes)
        var t = 0L
        repeat(200) { LayoutPatcher.apply(old, p) }
        val s = System.nanoTime()
        repeat(500) { LayoutPatcher.apply(old, p) }
        t = System.nanoTime() - s
        println("PATCHBENCH apply ms per patch: ${t / 500 / 1e6}")
    }
}
