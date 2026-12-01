package com.morpho.compose

import com.morpho.compose.nativeui.NativeMapper
import com.morpho.compose.nativeui.NativeSpec
import com.morpho.core.parser.MoshiStreamingParser
import org.junit.Assert.assertEquals
import org.junit.Test

class NativeKeyboardTest {
    private fun field(attrs: String): NativeSpec.TextField {
        val node = MoshiStreamingParser().parse("""{"version":1,"root":{"type":"EditText","attributes":$attrs}}""".byteInputStream())
        return NativeMapper.map(node) as NativeSpec.TextField
    }

    @Test fun inputTypeSelectsTheKeyboard() {
        assertEquals("email", field("""{"inputType":"textEmailAddress"}""").keyboard)
        assertEquals("phone", field("""{"inputType":"phone"}""").keyboard)
        assertEquals("decimal", field("""{"inputType":"number|numberDecimal"}""").keyboard)
        assertEquals("number", field("""{"inputType":"number"}""").keyboard)
        assertEquals("numberPassword", field("""{"inputType":"numberPassword"}""").keyboard)
        assertEquals("password", field("""{"inputType":"textPassword"}""").keyboard)
        assertEquals("", field("""{"inputType":"text"}""").keyboard)
    }

    @Test fun maxLengthIsRead() {
        assertEquals(6, field("""{"maxLength":6}""").maxLength)
        assertEquals(0, field("""{}""").maxLength)
    }

    @Test fun imeOptionsSelectTheActionKey() {
        assertEquals("done", field("""{"imeOptions":"actionDone"}""").imeAction)
        assertEquals("search", field("""{"imeOptions":"actionSearch|flagNoExtractUi"}""").imeAction)
        assertEquals("next", field("""{"imeOptions":"actionNext"}""").imeAction)
        assertEquals("", field("""{}""").imeAction)
    }

    @Test fun editableFalseMakesTheFieldReadOnly() {
        assertEquals(true, field("""{"editable":false}""").readOnly)
        assertEquals(true, field("""{"editable":"false"}""").readOnly)
        assertEquals(false, field("""{}""").readOnly)
    }

    @Test fun cursorVisibleFalseHidesTheCaret() {
        assertEquals("#00000000", field("""{"cursorVisible":false,"cursorColor":"#FF0000"}""").tints["cursor"])
        assertEquals("#00000000", field("""{"cursorVisible":"false"}""").tints["cursor"])
        assertEquals("#FF0000", field("""{"cursorVisible":true,"cursorColor":"#FF0000"}""").tints["cursor"])
        assertEquals(null, field("""{}""").tints["cursor"])
    }
}
