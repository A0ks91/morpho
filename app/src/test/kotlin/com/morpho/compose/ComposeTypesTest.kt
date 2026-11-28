package com.morpho.compose

import androidx.compose.foundation.layout.Column
import androidx.compose.material3.Text
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import com.morpho.compose.nativeui.ComposeTypeRenderer
import com.morpho.compose.nativeui.ComposeTypes
import com.morpho.compose.nativeui.MorphoNative
import com.morpho.compose.nativeui.NativeMapper
import com.morpho.compose.nativeui.NativeSpec
import com.morpho.core.parser.MoshiStreamingParser
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.GraphicsMode

/** A view type registered at run time (as a loaded module would) is mapped and drawn; unregistered, it is unsupported again. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class ComposeTypesTest {
    @get:Rule val rule = createComposeRule()

    private fun map(json: String): NativeSpec =
        NativeMapper.map(MoshiStreamingParser().parse("""{"version":1,"root":$json}""".byteInputStream()))

    private val badge =
        ComposeTypeRenderer { attrs, modifier, children, _ ->
            Column(modifier) {
                Text("badge:" + attrs["label"])
                children.forEach { it() }
            }
        }

    @Test fun unknownTypeIsUnsupportedUntilRegistered() {
        val json = """{"type":"ModuleBadge","attributes":{"label":"hi"}}"""
        assertTrue(map(json) is NativeSpec.Unsupported)
        ComposeTypes.register("ModuleBadge", badge)
        try {
            val spec = map(json)
            assertTrue(spec is NativeSpec.Custom)
            assertEquals("hi", (spec as NativeSpec.Custom).attrs["label"])
        } finally {
            assertTrue(ComposeTypes.unregister("ModuleBadge", badge))
        }
        assertTrue(map(json) is NativeSpec.Unsupported)
    }

    @Test fun registeredTypeDrawsItselfAndItsChildren() {
        ComposeTypes.register("ModuleBadge", badge)
        try {
            val spec = map("""{"type":"ModuleBadge","attributes":{"label":"hi"},"children":[{"type":"TextView","attributes":{"text":"child"}}]}""")
            rule.setContent { MorphoNative(spec) }
            rule.onNodeWithText("badge:hi").assertIsDisplayed()
            rule.onNodeWithText("child").assertIsDisplayed()
        } finally {
            ComposeTypes.unregister("ModuleBadge", badge)
        }
    }

    @Test fun unregisterOnlyRemovesTheSameRenderer() {
        val other = ComposeTypeRenderer { _, _, _, _ -> }
        ComposeTypes.register("ModuleBadge", badge)
        assertEquals(false, ComposeTypes.unregister("ModuleBadge", other))
        assertTrue(ComposeTypes.unregister("ModuleBadge", badge))
    }
}
