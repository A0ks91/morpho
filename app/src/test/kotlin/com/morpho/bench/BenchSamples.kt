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
