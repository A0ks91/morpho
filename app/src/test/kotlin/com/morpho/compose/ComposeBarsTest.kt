package com.morpho.compose

import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.Modifier
import com.morpho.compose.nativeui.MorphoNative
import com.morpho.compose.nativeui.NativeMapper
import com.morpho.core.parser.MoshiStreamingParser
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class ComposeBarsTest {
    @get:Rule val rule = createComposeRule()

    @Test fun topAppBarShowsTitleAndItemsAndReportsClicks() {
        val clicks = mutableListOf<String>()
        val json = """{"version":1,"root":{"type":"TopAppBar","attributes":{"title":"Inbox","subtitle":"3 new","menuItems":"Search,Share"},"interaction":{"onMenuItemClick":{"action":"menu"}}}}"""
        val spec = NativeMapper.map(MoshiStreamingParser().parse(json.byteInputStream()))
        rule.setContent { MorphoNative(spec, Modifier) { clicks += it } }
        rule.onNodeWithText("Inbox").assertExists(); rule.onNodeWithText("3 new").assertExists()
        rule.onNodeWithText("Share").performClick()
        assertEquals(listOf("menu:Share"), clicks)
    }
}
