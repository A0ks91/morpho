package com.morpho.core.patch

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class LayoutTextPatchTest {
    private val base = "line one\nline two\nline three"

    private fun patch(
        edits: List<TextEdit>,
        result: String,
        full: String? = null,
        baseText: String = base,
    ) = LayoutPatch(LayoutPatcher.sha256(baseText), LayoutPatcher.sha256(result), edits, full)

    @Test fun replacesAndInserts() {
        val result = "line 1\nline two!\nline three"
        val p = patch(listOf(TextEdit(1, 6, 1, 9, "1"), TextEdit(2, 9, 2, 9, "!")), result)
        val r = LayoutPatcher.apply(base, p) as PatchResult.Applied
        assertEquals(result, r.text)
        assertFalse(r.usedFullText)
    }

    @Test fun editsInAnyOrderAndAcrossLines() {
        val result = "line one\nX three"
        val p = patch(listOf(TextEdit(2, 1, 3, 5, "X")), result)
        assertEquals(result, (LayoutPatcher.apply(base, p) as PatchResult.Applied).text)
    }

    @Test fun staleBaseIsRejectedAndNothingIsApplied() {
        val p = patch(listOf(TextEdit(1, 1, 1, 5, "LINE")), "LINE one\nline two\nline three", baseText = "other text")
        val r = LayoutPatcher.apply(base, p) as PatchResult.Rejected
        assertEquals(Reason.STALE_BASE, r.reason)
    }

    @Test fun invalidLineOrColumnIsRejected() {
        for (e in listOf(TextEdit(9, 1, 9, 1, "x"), TextEdit(1, 0, 1, 1, "x"), TextEdit(1, 50, 1, 50, "x"), TextEdit(2, 5, 1, 1, "x"))) {
            val r = LayoutPatcher.apply(base, patch(listOf(e), "irrelevant")) as PatchResult.Rejected
            assertEquals(Reason.BAD_POSITION, r.reason)
        }
    }

    @Test fun overlappingEditsAreRejected() {
        val p = patch(listOf(TextEdit(1, 1, 1, 6, "a"), TextEdit(1, 4, 1, 9, "b")), "irrelevant")
        assertEquals(Reason.OVERLAP, (LayoutPatcher.apply(base, p) as PatchResult.Rejected).reason)
    }

    @Test fun touchingEditsAreNotOverlapping() {
        val result = "AB one\nline two\nline three"
        val p = patch(listOf(TextEdit(1, 1, 1, 3, "A"), TextEdit(1, 3, 1, 5, "B")), result)
        assertEquals(result, (LayoutPatcher.apply(base, p) as PatchResult.Applied).text)
    }

    @Test fun wrongResultHashIsRejectedWithoutFullText() {
        val p = patch(listOf(TextEdit(1, 1, 1, 5, "LINE")), "not what the edit makes")
        assertEquals(Reason.RESULT_HASH_MISMATCH, (LayoutPatcher.apply(base, p) as PatchResult.Rejected).reason)
    }

    @Test fun fullTextIsTheFallbackForAStaleBase() {
        val full = "brand new layout"
        val p = patch(listOf(TextEdit(1, 1, 1, 2, "x")), full, full = full, baseText = "other")
        val r = LayoutPatcher.apply(base, p) as PatchResult.Applied
        assertEquals(full, r.text)
        assertTrue(r.usedFullText)
    }

    @Test fun aFullTextWithTheWrongHashIsRejected() {
        val p = patch(listOf(TextEdit(1, 1, 1, 2, "x")), "expected", full = "tampered", baseText = "other")
        assertEquals(Reason.BAD_FULL_TEXT, (LayoutPatcher.apply(base, p) as PatchResult.Rejected).reason)
    }

    @Test fun carriageReturnsAreRejected() {
        val crlf = "a\r\nb"
        val p = LayoutPatch(LayoutPatcher.sha256(crlf), LayoutPatcher.sha256("x"), listOf(TextEdit(1, 1, 1, 2, "x")))
        assertEquals(Reason.CARRIAGE_RETURN, (LayoutPatcher.apply(crlf, p) as PatchResult.Rejected).reason)
    }

    @Test fun hashIsStandardSha256() {
        assertEquals("ba7816bf8f01cfea414140de5dae2223b00361a396177a9cb410ff61f20015ad", LayoutPatcher.sha256("abc"))
    }
}
