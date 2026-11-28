package com.morpho.compose

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import com.morpho.compose.nativeui.LocalNativeLayoutParser
import com.morpho.compose.nativeui.LocalNativeSpecMapper
import com.morpho.compose.nativeui.MorphoNative
import com.morpho.compose.nativeui.NativeDefaults
import com.morpho.compose.nativeui.NativeLayoutParser
import com.morpho.compose.nativeui.NativeSpecMapper
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/** The parser and the spec mapper are injected through composition locals; the defaults keep working. */
@RunWith(RobolectricTestRunner::class)
class NativeSeamsTest {
    @get:Rule val rule = createComposeRule()

    private val json = """{"version":1,"root":{"type":"TextView","attributes":{"text":"hello"},"layoutParams":{"width":"wrap_content","height":"wrap_content"}}}"""

    @Test fun defaultsRenderTheLayout() {
        rule.setContent { MorphoNative(json, Modifier) }
        rule.onNodeWithText("hello").assertExists()
    }

    @Test fun injectedParserAndMapperAreUsed() {
        var parsed = 0
        var mapped = 0
        val parser = NativeLayoutParser { j -> parsed++; NativeDefaults.parser.parse(j) }
        val mapper = NativeSpecMapper { n -> mapped++; NativeDefaults.mapper.map(n) }
        rule.setContent {
            CompositionLocalProvider(LocalNativeLayoutParser provides parser, LocalNativeSpecMapper provides mapper) {
                MorphoNative(json, Modifier)
            }
        }
        rule.onNodeWithText("hello").assertExists()
        assertEquals(1, parsed)
        assertEquals(1, mapped)
    }
}
