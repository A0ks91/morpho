package com.morpho.compose

import com.morpho.compose.nativeui.PopupMath
import org.junit.Assert.assertEquals
import org.junit.Test

/** The dropdown popup position as plain layout math: below the anchor plus the offsets, flipping above at the edge. */
class PopupMathTest {
    @Test fun popupSitsBelowTheAnchorPlusTheOffset() {
        assertEquals(104, PopupMath.popupTop(anchorTop = 50, anchorBottom = 100, popupHeight = 80, parentBottom = 400, verticalOffset = 4))
        assertEquals(14, PopupMath.popupLeft(anchorLeft = 10, horizontalOffset = 4))
    }

    @Test fun popupFlipsAboveWhenItRunsOffTheBottom() {
        assertEquals(16, PopupMath.popupTop(anchorTop = 100, anchorBottom = 140, popupHeight = 80, parentBottom = 180, verticalOffset = 4))
    }

    @Test fun popupStaysBelowWhenAboveHasNoRoomEither() {
        assertEquals(104, PopupMath.popupTop(anchorTop = 50, anchorBottom = 100, popupHeight = 80, parentBottom = 150, verticalOffset = 4))
    }

    @Test fun negativeOffsetsShiftThePopupBack() {
        assertEquals(96, PopupMath.popupTop(anchorTop = 50, anchorBottom = 100, popupHeight = 80, parentBottom = 400, verticalOffset = -4))
        assertEquals(6, PopupMath.popupLeft(anchorLeft = 10, horizontalOffset = -4))
    }

    @Test fun dropdownOffsetCarriesBothAxes() {
        val o = PopupMath.dropdownOffset(3f, -2f)
        assertEquals(3f, o.x.value, 0f)
        assertEquals(-2f, o.y.value, 0f)
    }
}
