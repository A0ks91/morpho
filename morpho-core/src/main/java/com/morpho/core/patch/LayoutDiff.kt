package com.morpho.core.patch

/** Makes a [LayoutPatch] from an old and a new layout text (the sending side of [LayoutPatcher]). */
public object LayoutDiff {
    /**
     * One edit that covers everything between the shared start and the shared end of the two texts. Layout edits are
     * usually local, so this is small; `fullText` is attached only when the edit would be larger than the whole new
     * text, or always when [alwaysIncludeFull] is true (a safe fallback for a receiver whose layout drifted).
     * Texts with carriage returns get a patch with no edits and the full text, since columns would be ambiguous.
     */
    public fun diff(
        old: String,
        new: String,
        alwaysIncludeFull: Boolean = false,
    ): LayoutPatch {
        val base = LayoutPatcher.sha256(old)
        val result = LayoutPatcher.sha256(new)
        if (old.indexOf('\r') >= 0 || new.indexOf('\r') >= 0) return LayoutPatch(base, result, emptyList(), new)
        if (old == new) return LayoutPatch(base, result, emptyList(), null)
        var start = 0
        val max = minOf(old.length, new.length)
        while (start < max && old[start] == new[start]) start++
        var endOld = old.length
        var endNew = new.length
        while (endOld > start && endNew > start && old[endOld - 1] == new[endNew - 1]) {
            endOld--
            endNew--
        }
        val edit = TextEdit(line(old, start), col(old, start), line(old, endOld), col(old, endOld), new.substring(start, endNew))
        val small = edit.text.length < new.length
        return LayoutPatch(base, result, listOf(edit), if (alwaysIncludeFull || !small) new else null)
    }

    private fun line(
        text: String,
        offset: Int,
    ): Int {
        var n = 1
        for (i in 0 until offset) if (text[i] == '\n') n++
        return n
    }

    private fun col(
        text: String,
        offset: Int,
    ): Int = offset - (text.lastIndexOf('\n', offset - 1)) // lastIndexOf with -1 start gives -1, so column 1 + offset
}
