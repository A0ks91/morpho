package com.morpho.compose.nativeui

import androidx.compose.foundation.pager.PagerState
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.mutableStateMapOf

/** Pager states registered by android:id, so a TabLayout with a `viewPager` ref can follow and drive the pager. */
internal val LocalPagerRegistry = compositionLocalOf { mutableStateMapOf<String, PagerState>() }
