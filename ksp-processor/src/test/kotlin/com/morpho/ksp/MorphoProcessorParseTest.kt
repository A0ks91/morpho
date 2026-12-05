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

    @Test fun `hasFixedSize is a build error naming the attribute and the layout`() {
        val dir = java.nio.file.Files.createTempDirectory("layouts").toFile()
        val file = File(dir, "feed.json")
        file.writeText(
            """{"root":{"type":"LinearLayout","children":[{"type":"RecyclerView","attributes":{"hasFixedSize":"true"}}]}}"""
        )
        val node = MorphoProcessor.parseLayoutForTest(file)!!
        val errors = MorphoProcessor.fixedSizeErrors("feed", node)
        assertEquals(1, errors.size)
        assertTrue(errors.single().contains("hasFixedSize"))
        assertTrue(errors.single().contains("feed"))
        assertTrue(errors.single().contains("RecyclerView"))
        // A layout without the key reports nothing.
        file.writeText("""{"root":{"type":"RecyclerView","attributes":{"reverseLayout":"true"}}}""")
        assertTrue(MorphoProcessor.fixedSizeErrors("feed", MorphoProcessor.parseLayoutForTest(file)!!).isEmpty())
        dir.deleteRecursively()
    }

    @Test fun `layouts in subfolders are found and a duplicate name is reported once`() {
        val dir = java.nio.file.Files.createTempDirectory("layouts").toFile()
        File(dir, "screens").mkdirs()
        File(dir, "dialogs").mkdirs()
        File(dir, "home.json").writeText("""{"root":{"type":"TextView"}}""")
        File(dir, "screens/list.json").writeText("""{"root":{"type":"RecyclerView"}}""")
        File(dir, "dialogs/list.json").writeText("""{"root":{"type":"LinearLayout"}}""")
        val duplicates = mutableListOf<String>()
        val files = MorphoProcessor.layoutFiles(dir) { duplicates += it }
        // Path order, so the same tree always compiles the same way: dialogs/list.json comes first and
        // keeps the name "list"; screens/list.json is the one reported.
        assertEquals(listOf("list", "home"), files.map { it.first })
        assertEquals("dialogs/list.json", files.first().second.path.substringAfter(dir.path + "/"))
        assertEquals(1, duplicates.size)
        assertTrue(duplicates.single().contains("screens/list.json"))
        dir.deleteRecursively()
    }
}
