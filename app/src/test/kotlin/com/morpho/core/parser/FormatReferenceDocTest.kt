package com.morpho.core.parser

import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** Keeps docs/FORMAT_REFERENCE.md in step with the code: a rename or a new code fails here until the page follows. */
class FormatReferenceDocTest {
    private val doc: String =
        listOf("../docs/FORMAT_REFERENCE.md", "docs/FORMAT_REFERENCE.md").map { File(it) }.first { it.exists() }.readText()

    private fun names(marker: String): List<String> {
        val after = doc.substringAfter("<!-- $marker -->").trimStart('\n')
        return Regex("`([^`]+)`").findAll(after.substringBefore("\n\n")).map { it.groupValues[1] }.toList()
    }

    private fun tableRows(marker: String): List<List<String>> =
        doc.substringAfter("<!-- table:$marker -->").trimStart('\n').lines().takeWhile { it.startsWith("|") }.drop(2)
            .map { row -> row.trim('|').split('|').map { it.trim().trim('`') } }

    @Test fun markerLettersMatchTheParser() {
        val dest = Regex("""\| `([a-z])` \| (view attribute|layout param|event|binding expression|node id|accessibility content description)""")
            .findAll(doc).map { it.groupValues[1] }.toList()
        assertEquals(MorphoMlVocabulary.MARKER_DESTINATIONS.toList().map { it.toString() }.sorted(), dest.sorted())
        val types = Regex("""\| `([a-z])` \| (string|int|float|bool) \|""").findAll(doc).map { it.groupValues[1] }.toList()
        assertEquals(MorphoMlVocabulary.MARKER_TYPES.toList().map { it.toString() }.sorted(), types.sorted())
    }

    @Test fun theMarkerExamplesParseAsDescribed() {
        val node = MorphoMlParser().parse("Text(id=is:hello, title=bs:12, maxLines=ai:12, width=ps:match_parent, onClick=es:navigate:detail, contentDescription=ds:\"Open detail\")".byteInputStream())
        assertEquals("hello", node.id)
        assertEquals(12, node.attributes?.get("maxLines"))
        assertEquals("12", node.bindings?.get("title"))
        assertEquals("match_parent", node.layoutParams?.get("width"))
        assertEquals("navigate", node.interaction?.values?.single()?.action)
        assertEquals("detail", node.interaction?.values?.single()?.target)
        assertEquals("Open detail", node.accessibility?.contentDescription)
    }

    @Test fun everyMorphoMlFenceInTheDocParses() {
        Regex("```morphoml\n(.*?)```", RegexOption.DOT_MATCHES_ALL).findAll(doc).forEach {
            MorphoMlParser().parse(it.groupValues[1].byteInputStream())
        }
    }

    @Test fun vocabularyListsMatchTheCode() {
        assertEquals(MorphoMlVocabulary.LAYOUT_PARAMS, names("list:layoutParams").toSet())
        assertEquals(MorphoMlVocabulary.EVENTS, names("list:events").toSet())
        val parent = names("list:parentParams")
        assertTrue(parent.isNotEmpty())
        parent.forEach { assertTrue("$it is a parent param", MorphoMlVocabulary.isParentParam(it)) }
        assertEquals("LinearLayout", MorphoMlVocabulary.typeFor("Column"))
        assertEquals("textSize", MorphoMlVocabulary.attrFor("size"))
    }

    @Test fun flagAndTagTablesMatchTheBinaryConstants() {
        val consts = MorphoBinary::class.java.declaredFields.filter { it.name.startsWith("F_") || it.name.startsWith("T_") }
        val actual = consts.associate { it.name to it.also { f -> f.isAccessible = true }.getInt(null) }
        val flags = tableRows("flags").associate { it[0] to it[1].toInt() }
        val tags = tableRows("tags").associate { it[0] to it[1].toInt() }
        assertEquals(actual.filterKeys { it.startsWith("F_") }, flags)
        assertEquals(actual.filterKeys { it.startsWith("T_") }, tags)
    }

    @Test fun theWorkedBinaryExampleIsWhatTheEncoderWrites() {
        val hex = names("example:binary").single().split(" ")
        val bytes = MorphoBinary.encode(LayoutNode(type = "TextView", id = "hello", attributes = mapOf("maxLines" to 12)))
        assertEquals(hex, bytes.map { "%02X".format(it) })
        assertEquals("maxLines", MorphoBinary.decode(bytes).attributes!!.keys.single())
    }

    @Test fun enumsInTheDocMatchTheCode() {
        com.morpho.core.lifecycle.PersistenceMode.values().forEach { assertTrue(it.name, doc.contains(it.name)) }
        assertEquals(listOf("PERSISTENT", "TRANSIENT"), com.morpho.core.lifecycle.PersistenceMode.values().map { it.name })
        TouchMode.values().forEach { assertTrue(it.name, doc.contains(it.name)) }
        assertEquals(listOf("CONSUME", "PROPAGATE", "INTERCEPT"), TouchMode.values().map { it.name })
    }
}
