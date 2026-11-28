package com.morpho.compose.nativeui

public object ConstraintRules {
    /**
     * Turns the normalized constraint map of a child ("starttoend" -> "title", "toptotop" -> "parent", ...)
     * into a [ConstraintRule]. Start/end become left/right according to [rtl].
     */
    public fun resolve(
        id: String,
        c: Map<String, Any?>,
        rtl: Boolean,
        matchWidth: Boolean,
        matchHeight: Boolean,
        kind: String = "",
        density: Float = 1f,
    ): ConstraintRule {
        fun target(k: String): String? = c[k]?.toString()?.substringAfterLast('/')

        fun edgeOf(
            s: String,
            rtlFlip: Boolean,
        ): Edge =
            when (s) {
                "left" -> Edge.LEFT
                "right" -> Edge.RIGHT
                "top" -> Edge.TOP
                "bottom" -> Edge.BOTTOM
                "start" -> if (rtlFlip) Edge.RIGHT else Edge.LEFT
                else -> if (rtlFlip) Edge.LEFT else Edge.RIGHT // "end"
            }
        var left: Anchor? = null
        var right: Anchor? = null
        var top: Anchor? = null
        var bottom: Anchor? = null
        for ((key, v) in c) {
            if (v == null) continue
            val m = EDGE_PAIR.find(key) ?: continue
            val t = target(key) ?: continue
            val from = edgeOf(m.groupValues[1], rtl)
            val to = edgeOf(m.groupValues[2], rtl)
            when (from) {
                Edge.LEFT -> left = Anchor(t, to)
                Edge.RIGHT -> right = Anchor(t, to)
                Edge.TOP -> top = Anchor(t, to)
                Edge.BOTTOM -> bottom = Anchor(t, to)
            }
        }

        fun f(
            k: String,
            d: Float,
        ) = (c[k] as? Number)?.toFloat() ?: (c[k] as? String)?.toFloatOrNull() ?: d
        // Bias runs from the start side; in RTL the start side is the right, so the bias mirrors.
        val hb = f("horizontalbias", 0.5f).let { if (rtl) 1f - it else it }

        fun style(k: String) =
            when (c[k]?.toString()?.lowercase()) {
                "spread_inside" -> 1
                "packed" -> 2
                else -> 0
            }

        fun px(v: Any?): Int? {
            val t = v?.toString()?.trim()?.lowercase() ?: return null
            val n =
                t
                    .removeSuffix("px")
                    .removeSuffix("dip")
                    .removeSuffix("dp")
                    .toFloatOrNull() ?: return null
            return if (t.endsWith("px")) n.toInt() else (n * density).toInt()
        }
        var ratio = 0f
        var ratioBy = ' '
        c["dimensionratio"]?.toString()?.trim()?.let { raw ->
            var body = raw
            if (body.length > 1 &&
                body[1] == ',' &&
                body[0].uppercaseChar() in "WH"
            ) {
                ratioBy = body[0].uppercaseChar()
                body = body.substring(2)
            }
            val parts = body.split(':')
            ratio =
                if (parts.size ==
                    2
                ) {
                    (parts[0].toFloatOrNull() ?: 0f) / (parts[1].toFloatOrNull()?.takeIf { it != 0f } ?: 1f)
                } else {
                    body.toFloatOrNull()
                        ?: 0f
                }
        }
        val guide =
            if (kind == "Guideline") {
                Guide(
                    vertical = c["orientation"]?.toString()?.lowercase() != "horizontal",
                    begin = px(c["guidebegin"]),
                    end = px(c["guideend"]),
                    percent = f("guidepercent", -1f).takeIf { it >= 0f },
                )
            } else {
                null
            }
        val barrier =
            if (kind == "Barrier") {
                val side =
                    when (c["barrierdirection"]?.toString()?.lowercase()) {
                        "left" -> Edge.LEFT
                        "right" -> Edge.RIGHT
                        "top" -> Edge.TOP
                        "bottom" -> Edge.BOTTOM
                        "start" -> if (rtl) Edge.RIGHT else Edge.LEFT
                        else -> if (rtl) Edge.LEFT else Edge.RIGHT
                    }
                BarrierSpec(
                    side,
                    c["referencedids"]
                        ?.toString()
                        .orEmpty()
                        .split(',')
                        .map { it.trim().substringAfterLast('/') }
                        .filter { it.isNotEmpty() },
                )
            } else {
                null
            }
        return ConstraintRule(
            id,
            left,
            right,
            top,
            bottom,
            hb,
            f("verticalbias", 0.5f),
            matchWidth,
            matchHeight,
            widthPercent = f("widthpercent", 0f),
            heightPercent = f("heightpercent", 0f),
            ratio = ratio,
            ratioBy = ratioBy,
            hStyle = style("horizontalchainstyle"),
            vStyle = style("verticalchainstyle"),
            hWeight = f("horizontalweight", 0f),
            vWeight = f("verticalweight", 0f),
            guide = guide,
            barrier = barrier,
            baseline = target("baselinetobaseline"),
        )
    }
}

private val EDGE_PAIR = Regex("""^(left|right|start|end|top|bottom)to(left|right|start|end|top|bottom)$""")
