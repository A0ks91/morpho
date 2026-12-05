package com.morpho.core.parser

import com.morpho.core.error.MorphoException
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/**
 * An attribute name no catalog knows builds the node without it and is reported, never registered:
 * an id invented at runtime could differ from the one generated code holds.
 */
@RunWith(RobolectricTestRunner::class)
class UnknownAttributeDiagnosticsTest {
    @After
    fun cleanUp() {
        AttributeDiagnostics.clear()
    }

    // Two children, so the root cannot be flattened away and the path has a node in it.
    private fun tree() =
        LayoutNode(
            type = "LinearLayout",
            children =
                listOf(
                    LayoutNode(type = "TextView"),
                    LayoutNode(type = "TextView", attributes = mapOf("cardColor" to "#FF0000")),
                ),
        )

    @Test
    fun theNodeBuildsWithoutTheAttributeAndTheNameIsReported() {
        val seen = ArrayList<UnknownAttribute>()
        AttributeDiagnostics.handler = AttributeDiagnostics.Handler { seen.add(it) }
        val blueprint = BlueprintCompiler().compile(tree())
        assertEquals(1, seen.size)
        assertEquals("cardColor", seen[0].attribute)
        assertEquals("TextView", seen[0].nodeType)
        assertEquals("root/TextView[1]", seen[0].nodePath)
        val child = blueprint.children[1]
        assertEquals("the unknown attribute must not reach the blueprint", 0, child.attrs.size())
    }

    @Test
    fun withoutAHandlerTheLayoutStillCompiles() {
        val blueprint = BlueprintCompiler().compile(tree())
        assertEquals("TextView", blueprint.children[1].type)
    }

    @Test
    fun strictModeFailsTheCompile() {
        AttributeDiagnostics.strict = true
        val thrown =
            try {
                BlueprintCompiler().compile(tree())
                null
            } catch (e: MorphoException) {
                e
            }
        assertTrue("strict mode must fail the compile", thrown != null)
        assertEquals(MorphoException.Code.UNKNOWN_ATTRIBUTE, thrown!!.code)
        assertTrue(thrown.reason.contains("cardColor"))
    }
}
