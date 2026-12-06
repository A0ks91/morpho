package com.morpho.view.adapter

import android.widget.LinearLayout
import com.morpho.core.parser.ViewBlueprint
import com.morpho.core.parser.ViewFrame
import com.morpho.core.render.Attr
import com.morpho.core.render.GravityParser

/**
 * Reads `orientation` and `gravity` the same way for every view type that takes them.
 *
 * Four adapters used to carry their own copy and they disagreed: a RelativeLayout ignored an int gravity, a
 * RadioGroup read an orientation name as an int and set horizontal for `vertical`, and LinearLayoutCompat
 * ignored both int forms. One reader means one meaning, whichever layout the attribute lands on.
 */
@com.morpho.annot.MorphoInternalApi public object LayoutAttrParsing {
    /**
     * [LinearLayout.VERTICAL] or [LinearLayout.HORIZONTAL], or null when the frame sets neither form.
     *
     * The name is read first on purpose: [ViewBlueprint.getIntAttr] returns its default for an attribute that
     * holds a string, so an int read cannot tell "horizontal" from "vertical".
     */
    public fun orientationOrNull(frame: ViewFrame): Int? {
        frame.string(Attr.ORIENTATION)?.let { raw ->
            val name = raw.trim().lowercase()
            return if (name == "vertical" || name == "1") LinearLayout.VERTICAL else LinearLayout.HORIZONTAL
        }
        if (!frame.hasAttr(Attr.ORIENTATION)) return null
        return if (frame.getIntAttr(Attr.ORIENTATION, -1) == LinearLayout.VERTICAL) {
            LinearLayout.VERTICAL
        } else {
            LinearLayout.HORIZONTAL
        }
    }

    /** Gravity flags, or null when the frame sets neither an int nor a name. */
    public fun gravityOrNull(frame: ViewFrame): Int? {
        frame.string(Attr.GRAVITY)?.let { return GravityParser.parse(it) }
        if (!frame.hasAttr(Attr.GRAVITY)) return null
        val flags = frame.getIntAttr(Attr.GRAVITY, Int.MIN_VALUE)
        return if (flags == Int.MIN_VALUE) null else flags
    }
}
