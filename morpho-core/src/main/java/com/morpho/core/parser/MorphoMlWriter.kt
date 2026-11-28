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
    ): String = StringBuilder(256).also { append(it, node, 0, pretty) }.toString()

    private fun append(
        sb: StringBuilder,
        n: LayoutNode,
        depth: Int,
        pretty: Boolean,
    ) {
        if (pretty) indent(sb, depth)
        sb.append(n.type)
        var wrote = false

        fun arg(
            name: String,
            value: String,
        ) {
            sb
                .append(if (wrote) ", " else "(")
                .append(name)
                .append('=')
                .append(value)
            wrote = true
        }
        n.id?.let { arg("id", text(it)) }
        n.attributes
            ?.entries
            ?.sortedBy { it.key }
            ?.forEach { (k, v) -> arg(k, scalar(v)) }
        n.layoutParams
            ?.entries
            ?.sortedBy { it.key }
            ?.forEach { (k, v) -> arg(k, scalar(v)) }
        n.bindings
            ?.entries
            ?.sortedBy { it.key }
            ?.forEach { (k, v) -> arg(k, quote(v)) }
        n.interaction?.entries?.sortedBy { it.key }?.forEach { (k, b) ->
            arg(k, text(if (b.target != null) "${b.action}:${b.target}" else b.action))
        }
        n.accessibility?.contentDescription?.let { arg("contentDescription", text(it)) }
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

    private fun indent(
        sb: StringBuilder,
        depth: Int,
    ) {
        repeat(depth) { sb.append("  ") }
    }

    private fun scalar(v: Any): String =
        when (v) {
            is Int, is Long, is Boolean -> v.toString()
            is Float, is Double -> v.toString()
            else -> text(v.toString())
        }

    /** Bare when it is safe and would not be read back as a number or boolean. */
    private fun text(s: String): String {
        if (s.isEmpty() || s == "true" || s == "false" || s == "null" || s.contains("@{")) return quote(s)
        for (c in s) {
            if (!(
                    c.isLetterOrDigit() ||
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
                return quote(s)
            }
        }
        // "int:5" would be read back as a typed literal, so text with a type prefix is quoted.
        val colon = s.indexOf(':')
        if (colon in 3..5 && (s.startsWith("str:") || s.startsWith("int:") || s.startsWith("float:") || s.startsWith("bool:"))) return quote(s)
        val c = s[0]
        if ((c.isDigit() || c == '-' || c == '.') &&
            (s.toIntOrNull() != null || (s.contains('.') && s.toFloatOrNull() != null))
        ) {
            return quote(s)
        }
        return s
    }

    private fun quote(s: String): String {
        val sb = StringBuilder(s.length + 2).append('"')
        for (c in s) {
            when (c) {
                '"' -> sb.append("\\\"")
                '\\' -> sb.append("\\\\")
                '\n' -> sb.append("\\n")
                '\t' -> sb.append("\\t")
                else -> sb.append(c)
            }
        }
        return sb.append('"').toString()
    }
}
