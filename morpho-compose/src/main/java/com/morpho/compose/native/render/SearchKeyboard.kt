package com.morpho.compose.nativeui

/**
 * SearchView's `useWindowInsetsController` picks how the keyboard is shown: the window insets controller when it is
 * set, InputMethodManager when it is not (Material 1.13.0, ViewUtils.showKeyboard/hideKeyboard 71-108). The choice is
 * its own object so the dispatch is testable from inside the module: the two effects are one call each, and the
 * harness cannot tell them apart after the fact because its InputMethodManager shadow reads visible either way.
 */
internal object SearchKeyboard {
    fun show(
        useWindowInsetsController: Boolean,
        throughInsetsController: () -> Unit,
        throughInputMethodManager: () -> Unit,
    ) {
        if (useWindowInsetsController) throughInsetsController() else throughInputMethodManager()
    }
}
