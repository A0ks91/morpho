package com.morpho.core.parser

import com.morpho.core.bind.ExpressionParser
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/** Review round 4 F3/F4/F6/F7: low-severity binding and parser fixes. */
@RunWith(RobolectricTestRunner::class)
class BindingParserLowsTest {

    private fun doc(attrs: String) =
        """{"version":1,"root":{"type":"TextView","id":"a","attributes":$attrs}}"""

    @Test
    fun twoWayExpressionCountsAsExpression() {
        assertTrue(ExpressionParser.hasExpression("@={name}"))
        assertTrue(ExpressionParser.hasExpression("@{name}"))
        assertTrue(!ExpressionParser.hasExpression("plain"))
    }

    @Test
    fun twoWayInAttributesMapProducesDeclaration() {
        val node = JsonLayoutScanner(doc("""{"text":"@={name}"}""")).parseDocument()
        val compiled = BlueprintCompiler().compileWithBindings(node)
        val decls = compiled.bindings.values.flatten()
        assertTrue(decls.any { it.isTwoWay })
    }

    @Test
    fun numbersWithMisplacedMinusFail() {
        try {
            JsonLayoutScanner("""{"version":1,"root":{"type":"TextView","attributes":{"x":1-2}}}""").parseDocument()
            fail("expected parse error")
        } catch (e: com.morpho.core.error.MorphoException) { /* expected */ }
    }

    @Test
    fun exponentSignStillParses() {
        val n = JsonLayoutScanner("""{"version":1,"root":{"type":"TextView","attributes":{"alpha":1e-1}}}""").parseDocument()
        val root = n
        val v = root.attributes!!["alpha"] as Number
        assertEquals(0.1f, v.toFloat(), 1e-6f)
    }
}
