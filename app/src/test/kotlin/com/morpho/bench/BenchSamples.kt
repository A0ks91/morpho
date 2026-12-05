package com.morpho.bench

import com.morpho.core.parser.LayoutNode

/**
 * One synthetic screen: [cards] cards, each with four Texts and a Button.
 *
 * Shared by the benchmarks and by MorphoMlParserEquivalenceTest so the timed documents are the
 * documents whose output is checked.
 */
fun sampleTree(
    cards: Int,
    bindings: Boolean = true,
): LayoutNode =
    LayoutNode(
        type = "LinearLayout",
        id = "root",
        attributes = mapOf("orientation" to "vertical", "padding" to 16),
        layoutParams = mapOf("width" to "match_parent", "height" to "match_parent"),
        children =
            (0 until cards).map { c ->
                LayoutNode(
                    type = "LinearLayout",
                    id = "card$c",
                    attributes = mapOf("orientation" to "vertical", "padding" to 12, "background" to "#FFFFFF"),
                    layoutParams = mapOf("width" to "match_parent", "height" to "wrap_content", "marginBottom" to 8),
                    children =
                        (0 until 4).map { i ->
                            LayoutNode(
                                type = "TextView",
                                id = "t${c}_$i",
                                attributes = mapOf("textSize" to "16sp", "textColor" to "#333333", "maxLines" to 2),
                                layoutParams = mapOf("width" to "match_parent", "height" to "wrap_content"),
                                bindings = if (bindings) mapOf("text" to "@{item$c.field$i}") else null,
                            )
                        } + LayoutNode(type = "Button", id = "b$c", attributes = mapOf("text" to "Open")),
                )
            },
    )

/**
 * The layout as a Morpho JSON document, the format the runtime path parses. Shared by the format benchmark and the
 * parser profile so both time the same bytes.
 */
fun jsonOf(n: LayoutNode): String {
    val sb = StringBuilder("{\"version\":1,\"root\":")
    fun v(x: Any): String = if (x is String) "\"" + x.replace("\"", "\\\"") + "\"" else x.toString()
    fun map(m: Map<String, Any>) = m.entries.joinToString(",", "{", "}") { "\"${it.key}\":${v(it.value)}" }
    fun node(n: LayoutNode) {
        sb.append("{\"type\":\"${n.type}\"")
        n.id?.let { sb.append(",\"id\":\"$it\"") }
        n.attributes?.let { sb.append(",\"attributes\":").append(map(it)) }
        n.layoutParams?.let { sb.append(",\"layoutParams\":").append(map(it)) }
        n.bindings?.let { sb.append(",\"bindings\":").append(map(it)) }
        n.children?.let { ch -> sb.append(",\"children\":["); ch.forEachIndexed { i, c -> if (i > 0) sb.append(','); node(c) }; sb.append(']') }
        sb.append('}')
    }
    node(n); sb.append('}')
    return sb.toString()
}

/** The same layout as an Android XML document, for the XML-import versus binary comparison. */
fun xmlOf(n: LayoutNode): String {
    val sb = StringBuilder("<LinearLayout xmlns:android=\"http://schemas.android.com/apk/res/android\" android:layout_width=\"match_parent\" android:layout_height=\"match_parent\">")
    fun node(n: LayoutNode) {
        sb.append('<').append(n.type)
        n.id?.let { sb.append(" android:id=\"@+id/$it\"") }
        n.attributes?.forEach { (k, v) -> sb.append(" android:$k=\"$v\"") }
        n.layoutParams?.forEach { (k, v) -> sb.append(" android:layout_$k=\"$v\"") }
        n.bindings?.forEach { (k, v) -> sb.append(" android:$k=\"$v\"") }
        val ch = n.children
        if (ch == null) sb.append("/>") else { sb.append('>'); ch.forEach { node(it) }; sb.append("</").append(n.type).append('>') }
    }
    node(n)
    return sb.append("</LinearLayout>").toString()
}

