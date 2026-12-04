package com.example.fancy

import com.morpho.annot.AttrType
import com.morpho.annot.MorphoAttr
import com.morpho.annot.MorphoView

/**
 * A view from a made-up third-party library. The library author annotates the view class and each
 * setter with the same annotations first-party views use; the consuming app writes nothing.
 */
@MorphoView(type = "FancyBadge")
public class FancyBadge {
    public var color: Int = 0
        private set

    public var label: String = ""
        private set

    @MorphoAttr("badgeColor", AttrType.COLOR)
    public fun setBadgeColor(value: Int) {
        color = value
    }

    @MorphoAttr("badgeLabel", AttrType.STRING)
    public fun setBadgeLabel(value: String) {
        label = value
    }
}
