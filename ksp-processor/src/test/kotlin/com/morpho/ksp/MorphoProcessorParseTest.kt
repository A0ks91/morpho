package com.morpho.ksp

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/** Full review #10 part 2: readNode must read the node-level keys the runtime scanner reads. */
class MorphoProcessorParseTest {

    @Test fun `readNode reads accessibility persistence focusable and bindings`() {
        val f = File.createTempFile("layout", ".json")
        f.writeText(
            """{"root":{"type":"Switch","id":"sw","persistence":"persistent","focusable":true,""" +
            """"accessibility":{"contentDescription":"Mute"},"bindings":{"checked":"@{muted}"}}}"""
        )
        val node = MorphoProcessor.parseLayoutForTest(f)!!
        assertEquals("persistent", node.persistence)
        assertEquals(true, node.focusable)
        assertEquals("Mute", node.accessibility?.get("contentDescription"))
        assertEquals("@{muted}", node.bindings?.get("checked"))
        f.delete()
    }
}
