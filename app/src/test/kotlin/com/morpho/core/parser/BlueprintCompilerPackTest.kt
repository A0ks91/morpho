package com.morpho.core.parser

import com.morpho.core.render.Attr
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/** Pins exactly which string attribute values land in the packed array, and how. */
@RunWith(RobolectricTestRunner::class)
class BlueprintCompilerPackTest {

    // The test's attribute names are made up, and an id now comes from the build: seed them the way
    // generated code does instead of letting the compiler invent one.
    private fun seed(vararg names: String) {
        names.forEachIndexed { i, n -> com.morpho.core.render.attrs.CustomAttributes.seed(n, 3000 + i) }
    }

    private fun packedOf(attrsJson: String): PackedAttributeArray? {
        val node = JsonLayoutScanner(
            """{"version":1,"root":{"type":"TextView","attributes":$attrsJson}}"""
        ).parseDocument()
        return BlueprintCompiler().compile(node).packedAttrs
    }

    @Test fun stringResolutionResultsAreStable() {
        seed("a", "b", "badcolor", "e", "f", "k", "neg", "dim", "negdim", "g", "h", "i", "ref")
        val packed = packedOf("""{
            "a":"#FFF", "b":"#FF1A1A2E", "badcolor":"#ZZZ",
            "e":"12", "f":"1.5", "k":"0.5", "neg":"-7",
            "dim":"16dp", "negdim":"-4dp",
            "g":"abc", "h":"vertical", "i":"Welcome to Morpho", "ref":"@style/X"
        }""".trimIndent())!!
        fun id(name: String) = Attr.fromString(name)

        // Colors resolve to ints.
        assertEquals(0xFFFFFFFF.toInt(), packed.getInt(id("a")))
        assertEquals(0xFF1A1A2E.toInt(), packed.getInt(id("b")))
        assertFalse(packed.hasKey(id("badcolor")))
        // Plain numbers pack with their own tags.
        assertEquals(12, packed.getInt(id("e")))
        assertEquals(-7, packed.getInt(id("neg")))
        assertEquals(1.5f, packed.getFloat(id("f")))
        assertEquals(0.5f, packed.getFloat(id("k")))
        assertEquals(12f, packed.getFloat(id("e")))
        // Dimensions pack (value depends on system metrics, so only presence is pinned).
        assertTrue(packed.hasKey(id("dim")))
        assertTrue(packed.hasKey(id("negdim")))
        // Names, text and refs never pack.
        assertFalse(packed.hasKey(id("g")))
        assertFalse(packed.hasKey(id("h")))
        assertFalse(packed.hasKey(id("i")))
        assertFalse(packed.hasKey(id("ref")))
    }

    @Test fun unresolvableStringsAloneProduceNoPackedArray() {
        assertEquals(null, packedOf("""{"text":"hello", "gravity":"center"}"""))
    }
}
