package com.morpho.compose.nativeui

import org.junit.Assert.assertEquals
import org.junit.Test

/** SearchView useWindowInsetsController decides which keyboard path runs (Material 1.13.0, ViewUtils 71-108). */
public class SearchKeyboardTest {
    private fun ran(useWindowInsetsController: Boolean): String {
        var path = ""
        SearchKeyboard.show(
            useWindowInsetsController,
            throughInsetsController = { path = "insets" },
            throughInputMethodManager = { path = "imm" },
        )
        return path
    }

    @Test public fun theDefaultFlagTakesTheInsetsControllerPath() {
        assertEquals("insets", ran(useWindowInsetsController = true))
    }

    @Test public fun theFlagTurnedOffTakesTheInputMethodManagerPath() {
        assertEquals("imm", ran(useWindowInsetsController = false))
    }
}
