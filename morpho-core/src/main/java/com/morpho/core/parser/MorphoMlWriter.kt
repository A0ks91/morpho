package com.morpho.core.parser

/**
 * Writes a [LayoutNode] as MorphoML text. The output parses back to an equal tree (round trip), including the
 * event options (debounceMs, preventDoubleTap, doubleTapWindowMs, validator) and the focus-order accessibility
 * fields.
 *
 * With [typed] (the default) every value states where it goes and what type it
 * is, three characters in front of it: `a` attribute, `p` layout param,
 * `e` event, `b` binding, `i` id, `d` content description, then `s` string,
 * `i` int, `f` float, `b` bool. The parser reads that directly instead of
 * inferring the type and looking the destination up by name. `typed = false`
 * writes the plain hand-written form, which the parser still accepts.
 */
public object MorphoMlWriter {
    public fun write(
        node: LayoutNode,
        pretty: Boolean = true,
        typed: Boolean = true,
    ): String =
        StringBuilder(4096).also { sb ->
            // A named document round-trips its update identity as the @name directive.
            node.name?.let { name ->
                sb.append("@name ")
                if (name.all { it.isLetterOrDigit() || it == '_' || it == '.' || it == '-' } && name.isNotEmpty()) {
                    sb.append(name)
                } else {
                    quote(sb, name)
                }
                if (pretty) sb.append('\n') else sb.append(' ')
            }
            append(sb, node, 0, pretty, typed)
        }.toString()

    private fun append(
        sb: StringBuilder,
        n: LayoutNode,
        depth: Int,
        pretty: Boolean,
        typed: Boolean,
    ) {
        if (pretty) indent(sb, depth)
        sb.append(n.type)
        var wrote = false
        n.id?.let {
            argKey(sb, wrote, "id")
            wrote = true
            text(sb, it, 'i', typed)
        }
        n.attributes?.let { m ->
            forEachSorted(m) { k, v ->
                argKey(sb, wrote, k)
                wrote = true
                scalar(sb, v, 'a', typed)
            }
        }
        n.layoutParams?.let { m ->
            forEachSorted(m) { k, v ->
                argKey(sb, wrote, k)
                wrote = true
                scalar(sb, v, 'p', typed)
            }
        }
        n.bindings?.let { m ->
            forEachSorted(m) { k, v ->
                argKey(sb, wrote, k)
                wrote = true
                if (typed) sb.append("bs:")
                quote(sb, v)
            }
        }
        n.interaction?.entries?.sortedBy { it.key }?.forEach { (k, b) ->
            argKey(sb, wrote, k)
            wrote = true
            val value =
                buildString {
                    append(b.action)
                    b.target?.let { append(':').append(it) }
                    b.debounceMs?.let { append(";debounceMs=").append(it) }
                    b.preventDoubleTap?.let { append(";preventDoubleTap=").append(it) }
                    b.doubleTapWindowMs?.let { append(";doubleTapWindowMs=").append(it) }
                    b.validator?.let { append(";validator=").append(it) }
                }
            text(sb, value, 'e', typed)
        }
        n.accessibility?.let { a ->
            for ((name, value) in listOf("contentDescription" to a.contentDescription, "nextFocusDown" to a.nextFocusDown, "nextFocusUp" to a.nextFocusUp, "nextFocusLeft" to a.nextFocusLeft, "nextFocusRight" to a.nextFocusRight, "nextFocusForward" to a.nextFocusForward)) {
                if (value == null) continue
                argKey(sb, wrote, name)
                wrote = true
                text(sb, value, 'd', typed)
            }
        }
        if (wrote) sb.append(')')
        val kids = n.children
        if (!kids.isNullOrEmpty()) {
            sb.append(" {")
            if (pretty) sb.append('\n') else sb.append(' ')
            for (k in kids) {
                append(sb, k, depth + 1, pretty, typed)
                if (pretty) sb.append('\n') else sb.append(' ')
            }
            if (pretty) indent(sb, depth)
            sb.append('}')
        }
    }

    /** Visits entries in key order. One or two entries (the common case) need no sort and no list. */
    private inline fun <V : Any> forEachSorted(
        m: Map<String, V>,
        action: (String, V) -> Unit,
    ) {
        when (m.size) {
            0 -> {}
            1 -> for ((k, v) in m) action(k, v)
            else -> {
                val keys = m.keys.toTypedArray()
                keys.sort()
                for (k in keys) action(k, m.getValue(k))
            }
        }
    }

    private fun indent(
        sb: StringBuilder,
        depth: Int,
    ) {
        repeat(depth) { sb.append("  ") }
    }

    private fun argKey(
        sb: StringBuilder,
        wrote: Boolean,
        name: String,
    ) {
        sb.append(if (wrote) ", " else "(").append(name).append('=')
    }

    private fun scalar(
        sb: StringBuilder,
        v: Any,
        dest: Char,
        typed: Boolean,
    ) {
        when (v) {
            is Int -> mark(sb, dest, 'i', typed).append(v)
            is Long ->
                // A Long outside Int range has no MorphoML type of its own; it is written plain, as before.
                if (typed && v >= Int.MIN_VALUE && v <= Int.MAX_VALUE) mark(sb, dest, 'i', typed).append(v) else sb.append(v)
            is Boolean -> mark(sb, dest, 'b', typed).append(v)
            is Float -> mark(sb, dest, 'f', typed).append(v.toString())
            is Double -> mark(sb, dest, 'f', typed).append(v.toString())
            else -> text(sb, v.toString(), dest, typed)
        }
    }

    /** Writes the three-character marker, or nothing when the plain form was asked for. */
    private fun mark(
        sb: StringBuilder,
        dest: Char,
        type: Char,
        typed: Boolean,
    ): StringBuilder {
        if (typed) sb.append(dest).append(type).append(':')
        return sb
    }

    private fun text(
        sb: StringBuilder,
        s: String,
        dest: Char,
        typed: Boolean,
    ) {
        if (typed) sb.append(dest).append("s:")
        if (isBare(s)) sb.append(s) else quote(sb, s)
    }

    /** Bare when it is safe and would not be read back as a number or boolean. */
    private fun isBare(s: String): Boolean {
        if (s.isEmpty() || s == "true" || s == "false" || s == "null" || s.contains("@{")) return false
        for (c in s) {
            if (!(
                    (if (c.code < 128) (c in 'a'..'z' || c in 'A'..'Z' || c in '0'..'9') else c.isLetterOrDigit()) ||
                        c == '_' ||
                        c == '#' ||
                        c == '.' ||
                        c == '%' ||
                        c == '/' ||
                        c == '+' ||
                        c == '-' ||
                        c == ':' ||
                        c == '@'
                )
            ) {
                return false
            }
        }
        // "int:5" would be read back as a typed literal, so text with a type prefix is quoted.
        val colon = s.indexOf(':')
        if (colon in 3..5 && (s.startsWith("str:") || s.startsWith("int:") || s.startsWith("float:") || s.startsWith("bool:"))) return false
        val c = s[0]
        if ((c.isDigit() || c == '-' || c == '.') &&
            (s.toIntOrNull() != null || (s.contains('.') && s.toFloatOrNull() != null))
        ) {
            return false
        }
        return true
    }

    private fun quote(
        sb: StringBuilder,
        s: String,
    ) {
        sb.append('"')
        for (c in s) {
            when (c) {
                '"' -> sb.append("\\\"")
                '\\' -> sb.append("\\\\")
                '\n' -> sb.append("\\n")
                '\t' -> sb.append("\\t")
                else -> sb.append(c)
            }
        }
        sb.append('"')
    }
}
