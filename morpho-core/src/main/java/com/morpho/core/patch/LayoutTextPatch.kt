package com.morpho.core.patch

import java.security.MessageDigest

/**
 * One replacement in a layout text. Lines and columns start at 1 and count UTF-16 characters, as editors do.
 * The range runs from (startLine, startCol) up to but not including (endLine, endCol); an empty range inserts.
 * `\n` ends a line; `\r\n` text is rejected so columns stay unambiguous.
 */
public class TextEdit(
    public val startLine: Int,
    public val startCol: Int,
    public val endLine: Int,
    public val endCol: Int,
    public val text: String,
)

/**
 * A change to a layout file. `baseHash` is the SHA-256 (hex) of the text the edits were made against and
 * `resultHash` the SHA-256 of the text they produce. `fullText`, when present, is a whole replacement file used
 * only if the edits cannot be applied; it must hash to `resultHash` too.
 *
 * This type is layout data only. Nothing here loads code, touches modules or reads files.
 */
public class LayoutPatch(
    public val baseHash: String,
    public val resultHash: String,
    public val edits: List<TextEdit>,
    public val fullText: String? = null,
)

/** The outcome of [LayoutPatcher.apply]. On [Rejected] the caller keeps the layout it already has. */
public sealed interface PatchResult {
    public class Applied(public val text: String, public val usedFullText: Boolean) : PatchResult

    public class Rejected(public val reason: Reason, public val detail: String) : PatchResult
}

public enum class Reason { STALE_BASE, BAD_POSITION, OVERLAP, RESULT_HASH_MISMATCH, BAD_FULL_TEXT, CARRIAGE_RETURN }

/** Applies a [LayoutPatch] to a layout text without side effects. */
public object LayoutPatcher {
    public fun sha256(text: String): String {
        val md = digest.get() ?: MessageDigest.getInstance("SHA-256").also { digest.set(it) }
        md.reset()
        val d = md.digest(text.toByteArray(Charsets.UTF_8))
        val sb = StringBuilder(d.size * 2)
        for (b in d) {
            sb.append(HEX[(b.toInt() shr 4) and 15]).append(HEX[b.toInt() and 15])
        }
        return sb.toString()
    }

    /**
     * Returns the patched text, or a rejection. The edits are tried first when the base hash matches. If the base is
     * stale, a position is wrong, edits overlap, or the result hash differs, the full text is used when it is
     * present and hashes to `resultHash`; otherwise the patch is rejected and nothing changes.
     */
    public fun apply(
        current: String,
        patch: LayoutPatch,
    ): PatchResult {
        val failure =
            if (sha256(current) != patch.baseHash) {
                PatchResult.Rejected(Reason.STALE_BASE, "the layout changed since the patch was made")
            } else {
                val r = applyEdits(current, patch.edits)
                if (r is PatchResult.Applied) {
                    if (sha256(r.text) == patch.resultHash) return r
                    PatchResult.Rejected(Reason.RESULT_HASH_MISMATCH, "the patched text does not match the expected hash")
                } else {
                    r as PatchResult.Rejected
                }
            }
        val full = patch.fullText ?: return failure
        return if (sha256(full) == patch.resultHash) {
            PatchResult.Applied(full, usedFullText = true)
        } else {
            PatchResult.Rejected(Reason.BAD_FULL_TEXT, "the full text does not match the expected hash (${failure.reason})")
        }
    }

    private fun applyEdits(
        text: String,
        edits: List<TextEdit>,
    ): PatchResult {
        if (text.indexOf('\r') >= 0) return PatchResult.Rejected(Reason.CARRIAGE_RETURN, "the layout has carriage returns")
        // The patch a sender makes is one edit, so the common case skips the line table, the sort and the overlap
        // scan: two position lookups and one splice.
        if (edits.size == 1) {
            val e = edits[0]
            val s = offsetOf(text, e.startLine, e.startCol)
            val en = offsetOf(text, e.endLine, e.endCol)
            if (s < 0 || en < 0 || en < s) {
                return PatchResult.Rejected(Reason.BAD_POSITION, "an edit points outside the text or ends before it starts")
            }
            val sb = StringBuilder(text.length - (en - s) + e.text.length)
            sb.append(text, 0, s).append(e.text).append(text, en, text.length)
            return PatchResult.Applied(sb.toString(), usedFullText = false)
        }
        // Offset of the first character of each line.
        val starts = IntArray(text.count { it == '\n' } + 1)
        var line = 1
        for (i in text.indices) if (text[i] == '\n') starts[line++] = i + 1
        val offsets = ArrayList<IntArray>(edits.size)
        for (e in edits) {
            val s = offset(text, starts, e.startLine, e.startCol)
            val en = offset(text, starts, e.endLine, e.endCol)
            if (s < 0 || en < 0 || en < s) {
                return PatchResult.Rejected(Reason.BAD_POSITION, "an edit points outside the text or ends before it starts")
            }
            offsets.add(intArrayOf(s, en, offsets.size))
        }
        offsets.sortWith(compareBy({ it[0] }, { it[1] }))
        for (i in 1 until offsets.size) {
            if (offsets[i][0] < offsets[i - 1][1]) return PatchResult.Rejected(Reason.OVERLAP, "two edits overlap")
        }
        val sb = StringBuilder(text.length)
        var pos = 0
        for (o in offsets) {
            sb.append(text, pos, o[0]).append(edits[o[2]].text)
            pos = o[1]
        }
        sb.append(text, pos, text.length)
        return PatchResult.Applied(sb.toString(), usedFullText = false)
    }

    /**
     * Offset of a 1-based line and column for a single edit, or -1 when it is outside the text. Scans to the line
     * instead of building a table of every line start, which a 33 KB layout would pay for on every patch.
     */
    private fun offsetOf(
        text: String,
        line: Int,
        col: Int,
    ): Int {
        if (line < 1 || col < 1) return -1
        var start = 0
        var l = 1
        while (l < line) {
            val nl = text.indexOf('\n', start)
            if (nl < 0) return -1
            start = nl + 1
            l++
        }
        val nl = text.indexOf('\n', start)
        val end = if (nl < 0) text.length else nl
        val off = start + col - 1
        return if (off > end) -1 else off
    }

    /** Offset of a 1-based line and column, or -1 when it is outside the text. A column may point just past the line's end. */
    private fun offset(
        text: String,
        starts: IntArray,
        line: Int,
        col: Int,
    ): Int {
        if (line < 1 || line > starts.size || col < 1) return -1
        val begin = starts[line - 1]
        val end = if (line < starts.size) starts[line] - 1 else text.length
        val off = begin + col - 1
        return if (off > end) -1 else off
    }

    private val HEX = "0123456789abcdef".toCharArray()

    /** One digest per thread, reset between uses: a new instance per hash is small, but this is on the patch path. */
    private val digest =
        object : ThreadLocal<MessageDigest>() {
            override fun initialValue(): MessageDigest = MessageDigest.getInstance("SHA-256")
        }
}
