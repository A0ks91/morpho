package com.morpho.core.parser

/** Name rules shared by the XML and Compose renderers for layout-param keys. */
@com.morpho.annot.MorphoInternalApi
public object LayoutKeys {
    /** Every layout-param key some renderer reads, in [normalize]d form. The linter warns on any other. `LayoutParamAttributeTableTest` checks it covers every key in the factories. */
    public val KNOWN: Set<String> =
        setOf(
            "above",
            "alignbaseline",
            "alignbottom",
            "alignleft",
            "alignparentbottom",
            "alignparentend",
            "alignparentleft",
            "alignparentright",
            "alignparentstart",
            "alignparenttop",
            "alignright",
            "alignself",
            "aligntop",
            "baselinetobaseline",
            "baselinetobottom",
            "baselinetotop",
            "below",
            "bottomtobottom",
            "bottomtotop",
            "centerhorizontal",
            "centerinparent",
            "centervertical",
            "circle",
            "circleangle",
            "circleradius",
            "column",
            "columnspan",
            "columnweight",
            "dimensionratio",
            "endtoend",
            "endtostart",
            "flexbasispercent",
            "flexgrow",
            "flexshrink",
            "gonemargin",
            "gonemarginbottom",
            "gonemarginend",
            "gonemarginstart",
            "gonemargintop",
            "gravity",
            "guidebegin",
            "guideend",
            "guidepercent",
            "height",
            "heightdefault",
            "heightmax",
            "heightmin",
            "heightpercent",
            "horizontalbias",
            "horizontalchainstyle",
            "horizontalweight",
            "lefttoleft",
            "lefttoright",
            "margin",
            "marginbottom",
            "marginend",
            "marginhorizontal",
            "marginleft",
            "marginright",
            "marginstart",
            "margintop",
            "marginvertical",
            "order",
            "orientation",
            "righttoleft",
            "righttoright",
            "row",
            "rowspan",
            "rowweight",
            "span",
            "starttoend",
            "starttostart",
            "toend",
            "toleft",
            "toptobottom",
            "toptotop",
            "toright",
            "tostart",
            "verticalbias",
            "verticalchainstyle",
            "verticalweight",
            "weight",
            "width",
            "widthdefault",
            "widthmax",
            "widthmin",
            "widthpercent",
            "x",
            "y",
        )

    /** Lowercases and drops underscores, a `layout` prefix, a `constraint`/`constrain` prefix and a trailing `of`. */
    public fun normalize(key: String): String {
        var k = key.lowercase().replace("_", "")
        if (k.startsWith("layout")) k = k.removePrefix("layout")
        if (k.startsWith("constraint")) {
            k = k.removePrefix("constraint")
        } else if (k.startsWith("constrain")) {
            k = k.removePrefix("constrain")
        }
        if (k.endsWith("of")) k = k.removeSuffix("of")
        return k
    }
}
