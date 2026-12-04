package com.morpho.core.inflate

import com.morpho.core.parser.BlueprintCompiler
import com.morpho.core.parser.LayoutNode
import com.morpho.core.parser.ViewBlueprint
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/**
 * The differ decides whether an incremental reload has to touch a node. It used to read the packed store
 * (numbers only) as proof that nothing changed, so a node whose only edit was a string was skipped.
 */
@RunWith(RobolectricTestRunner::class)
class BlueprintDifferTest {
    private fun compiled(attributes: Map<String, Any>): ViewBlueprint =
        BlueprintCompiler().compile(LayoutNode(type = "TextView", id = "t", attributes = attributes))

    @Test
    fun `a string only change is seen as a change`() {
        val old = compiled(mapOf("textSize" to "16sp", "text" to "one"))
        val new = compiled(mapOf("textSize" to "16sp", "text" to "two"))
        assertTrue(BlueprintDiffer.diff(old, new).attrsChanged)
    }

    @Test
    fun `a numeric only change is seen as a change`() {
        val old = compiled(mapOf("textSize" to "16sp", "text" to "same"))
        val new = compiled(mapOf("textSize" to "18sp", "text" to "same"))
        assertTrue(BlueprintDiffer.diff(old, new).attrsChanged)
    }

    @Test
    fun `an added attribute is seen as a change`() {
        val old = compiled(mapOf("text" to "same"))
        val new = compiled(mapOf("text" to "same", "maxLines" to 2))
        assertTrue(BlueprintDiffer.diff(old, new).attrsChanged)
    }

    @Test
    fun `the same attributes are not a change`() {
        val old = compiled(mapOf("textSize" to "16sp", "text" to "same"))
        val new = compiled(mapOf("textSize" to "16sp", "text" to "same"))
        assertFalse(BlueprintDiffer.diff(old, new).attrsChanged)
    }
}
