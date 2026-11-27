package com.morpho.compose

import com.morpho.compose.nativeui.NativeMapper
import org.junit.Assert.assertEquals
import org.junit.Test

/** A layout value that is not a finite number must not reach Compose as NaN or Infinity (it crashes measure). */
class NativeDpSafetyTest {
    @Test fun nonFiniteNumbersBecomeZero() {
        assertEquals(0f, NativeMapper.dp("NaN"), 0f)
        assertEquals(0f, NativeMapper.dp("1e39"), 0f)
        assertEquals(0f, NativeMapper.dp("-1e39dp"), 0f)
        assertEquals(0f, NativeMapper.dp(Float.POSITIVE_INFINITY), 0f)
        assertEquals(0f, NativeMapper.dp(Double.NaN), 0f)
    }

    @Test fun normalValuesAreUnchanged() {
        assertEquals(16f, NativeMapper.dp("16dp"), 0f); assertEquals(12.5f, NativeMapper.dp(12.5), 0f); assertEquals(-4f, NativeMapper.dp("-4"), 0f)
    }
}
