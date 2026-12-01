package com.morpho.compose.nativeui

import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.dp

/**
 * Dropdown popup placement, kept as plain math so the position can be checked without a popup window (a window's
 * screen position is not measurable in Robolectric). Compose's own positioner follows the same below/flip rule; the
 * tests pin both.
 */
public object PopupMath {
    /**
     * The popup's top edge in parent coordinates, like ListPopupWindow: below the anchor's bottom plus the vertical
     * offset, flipped above the anchor when that would run off the parent's bottom and the room above allows it.
     */
    public fun popupTop(anchorTop: Int, anchorBottom: Int, popupHeight: Int, parentBottom: Int, verticalOffset: Int): Int {
        val below = anchorBottom + verticalOffset
        val flipped = anchorTop - verticalOffset - popupHeight
        return if (below + popupHeight > parentBottom && flipped >= 0) flipped else below
    }

    /** The popup's left edge: the anchor's left plus the horizontal offset (already direction-resolved by the caller). */
    public fun popupLeft(anchorLeft: Int, horizontalOffset: Int): Int = anchorLeft + horizontalOffset

    /** The offset applied to the anchored dropdown position from `dropDownHorizontalOffset`/`dropDownVerticalOffset`. */
    public fun dropdownOffset(horizontalDp: Float, verticalDp: Float): DpOffset = DpOffset(horizontalDp.dp, verticalDp.dp)
}
