package com.morpho.core.inflate

import com.morpho.core.parser.LayoutNode
import com.morpho.core.parser.MorphoBinary
import com.morpho.core.parser.MorphoMlWriter
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.io.ByteArrayInputStream

/**
 * A precompiled `<name>.mrph` is what the engine should open for includes and view stubs: binary
 * decode instead of text parse. A missing or corrupt binary must fall back to the text layout.
 */
@RunWith(RobolectricTestRunner::class)
class LayoutSourcesBinaryTest {
    @After
    fun reset() {
        LayoutSources.opener = null
    }

    private fun tree(): LayoutNode =
        LayoutNode(
            type = "LinearLayout",
            id = "root",
            attributes = mapOf("orientation" to "vertical"),
            children = listOf(LayoutNode(type = "TextView", attributes = mapOf("textSize" to "18sp"))),
        )

    @Test
    fun binaryIsOpenedFirstAndUsed() {
        val tree = tree()
        val binary = MorphoBinary.encode(tree)
        val text = MorphoMlWriter.write(tree, pretty = false).toByteArray()
        val asked = ArrayList<String>()
        LayoutSources.opener = { name ->
            asked += name
            when (name) {
                "screen.mrph" -> ByteArrayInputStream(binary)
                "screen" -> ByteArrayInputStream(text)
                else -> null
            }
        }
        assertEquals(tree, LayoutSources.load("screen"))
        assertEquals(listOf("screen.mrph"), asked)
    }

    @Test
    fun textIsUsedWhenThereIsNoBinary() {
        val tree = tree()
        val text = MorphoMlWriter.write(tree, pretty = false).toByteArray()
        val asked = ArrayList<String>()
        LayoutSources.opener = { name ->
            asked += name
            if (name == "screen") ByteArrayInputStream(text) else null
        }
        assertEquals(tree, LayoutSources.load("screen"))
        assertEquals(listOf("screen.mrph", "screen"), asked)
    }

    @Test
    fun corruptBinaryFallsBackToText() {
        val tree = tree()
        val text = MorphoMlWriter.write(tree, pretty = false).toByteArray()
        LayoutSources.opener = { name ->
            when (name) {
                "screen.mrph" -> ByteArrayInputStream(byteArrayOf(1, 2, 3, 4))
                "screen" -> ByteArrayInputStream(text)
                else -> null
            }
        }
        assertEquals(tree, LayoutSources.load("screen"))
    }

    @Test
    fun missingLayoutIsNull() {
        LayoutSources.opener = { null }
        assertNull(LayoutSources.load("screen"))
    }
}
