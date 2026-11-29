package com.morpho.core.parser

/**
 * Writes a [LayoutNode] as MorphoML text. The output parses back to an equal
 * tree (round trip). Limits: action options other than action and target
 * (debounce, validator...) and focus-order accessibility fields have no
 * MorphoML syntax yet and are not written.
 */
public object MorphoMlWriter {
    public fun write(
        node: LayoutNode,
        pretty: Boolean = true,
    ): String = StringBuilder(4096).also { append(it, node, 0, pretty) }.toString()

    private fun append(
        sb: StringBuilder,
        n: LayoutNode,
        depth: Int,
        pretty: Boolean,
    ) {
        if (pretty) indent(sb, depth)
        sb.append(n.type)
        var wrote = false
        n.id?.let {
            argKey(sb, wrote, "id")
            wrote = true
            text(sb, it)
        }
        n.attributes?.let { m ->
            forEachSorted(m) { k, v ->
                argKey(sb, wrote, k)
                wrote = true
                scalar(sb, v)
            }
        }
        n.layoutParams?.let { m ->
            forEachSorted(m) { k, v ->
                argKey(sb, wrote, k)
                wrote = true
                scalar(sb, v)
            }
        }
        n.bindings?.let { m ->
            forEachSorted(m) { k, v ->
                argKey(sb, wrote, k)
                wrote = true
                quote(sb, v)
            }
        }
        n.interaction?.entries?.sortedBy { it.key }?.forEach { (k, b) ->
            argKey(sb, wrote, k)
            wrote = true
            text(sb, if (b.target != null) "${b.action}:${b.target}" else b.action)
        }
        n.accessibility?.contentDescription?.let {
            argKey(sb, wrote, "contentDescription")
            wrote = true
            text(sb, it)
        }
        if (wrote) sb.append(')')
        val kids = n.children
        if (!kids.isNullOrEmpty()) {
            sb.append(" {")
            if (pretty) sb.append('\n') else sb.append(' ')
            for (k in kids) {
                append(sb, k, depth + 1, pretty)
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
    ) {
        when (v) {
            is Int -> sb.append(v)
            is Long -> sb.append(v)
            is Boolean -> sb.append(v)
            is Float -> sb.append(v.toString())
            is Double -> sb.append(v.toString())
            else -> text(sb, v.toString())
        }
    }

    private fun text(
        sb: StringBuilder,
        s: String,
    ) {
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
