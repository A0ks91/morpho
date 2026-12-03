package com.morpho.core.bind

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class BindingExpressionTest {

    private fun eval(source: String, vars: Map<String, Any?> = emptyMap()): Any? {
        val scope = SimpleBindable()
        vars.forEach { (k, v) -> scope.set(ExpressionParser.idFor(k), v) }
        return ExpressionParser.evaluateValue(ExpressionParser.parse(source), scope)
    }

    @Test fun intsStayInts() {
        assertEquals(7, eval("3 + 4"))
        assertEquals(2, eval("7 / 3"))
        assertEquals(-5, eval("-5"))
    }

    @Test fun floatsStayFloats() {
        assertEquals(5.5f, eval("2.5 + 3"))
        assertEquals(1.25f, eval("price * 0.5", mapOf("price" to 2.5f)))
    }

    @Test fun stringsAreRealStrings() {
        assertEquals("Hi Sara", eval("'Hi ' + who", mapOf("who" to "Sara")))
        assertEquals("a1", eval("'a' + 1"))
        assertTrue(eval("who == 'Sara'", mapOf("who" to "Sara")) as Boolean)
        assertFalse(eval("who == 'Omar'", mapOf("who" to "Sara")) as Boolean)
    }

    @Test fun differentStringsNeverCollide() {
        assertFalse(eval("'abc' == 'abd'") as Boolean)
    }

    @Test fun booleansAndLogic() {
        assertEquals(true, eval("a && !b", mapOf("a" to true, "b" to false)))
        assertEquals(false, eval("a || b", mapOf("a" to 0, "b" to "")))
        assertEquals(true, eval("count > 2 and count <= 3", mapOf("count" to 3)))
    }

    @Test fun ternaryPicksTheRealValue() {
        assertEquals("on", eval("flag ? 'on' : 'off'", mapOf("flag" to true)))
        assertEquals("off", eval("flag ? 'on' : 'off'", mapOf("flag" to false)))
        assertEquals(10, eval("n > 5 ? n : 0", mapOf("n" to 10)))
    }

    @Test fun missingVariableIsNull() {
        assertNull(eval("nothingHere"))
    }

    @Test fun divisionByZeroIsZero() {
        assertEquals(0, eval("4 / 0"))
    }
}

/** Full review #9: a method reference is dead syntax, never a silent hash. */
class MethodReferenceSyntaxTest {

    @Test fun methodReferenceFailsClearly() {
        val ex = runCatching { com.morpho.core.bind.ExpressionParser.parse("vm::onTap") }.exceptionOrNull()
        assert(ex is com.morpho.core.error.MorphoException) { "expected MorphoException, got $ex" }
        assert(ex!!.message!!.contains("::")) { "message should name the syntax: ${ex.message}" }
    }

    @Test fun methodReferenceDeepPathFailsClearly() {
        val ex = runCatching { com.morpho.core.bind.ExpressionParser.parse("a.b.c::run") }.exceptionOrNull()
        assert(ex is com.morpho.core.error.MorphoException) { "expected MorphoException, got $ex" }
    }

    @Test fun deepNestingIsRejectedNotCrashed() {
        val deep = "(".repeat(5000) + "1" + ")".repeat(5000)
        val ex = runCatching { ExpressionParser.parse(deep) }.exceptionOrNull()
        assertTrue("expected MorphoException, got $ex", ex is com.morpho.core.error.MorphoException)
    }

    @Test fun moderateNestingStillWorks() {
        assertEquals(1, ExpressionParser.evaluateValue(ExpressionParser.parse("(".repeat(20) + "1" + ")".repeat(20)), SimpleBindable()))
        assertEquals(21, ExpressionParser.evaluateValue(ExpressionParser.parse("1+(1+(1+(1+(1+(1+(1+(1+(1+(1+(1+(1+(1+(1+(1+(1+(1+(1+(1+(1+1))))))))))))))))))))"), SimpleBindable()))
    }
}
