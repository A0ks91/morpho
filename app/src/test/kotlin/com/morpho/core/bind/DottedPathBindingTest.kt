package com.morpho.core.bind

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/**
 * Dotted property paths must resolve the full path, not collapse to the leaf
 * (review round 4 F2): `user.name` and `product.name` are different values.
 */
class DottedPathBindingTest {

    data class Address(val city: String)
    data class User(val name: String, val address: Address)
    data class Product(val name: String)

    private class MapScope(private val vars: Map<String, Any?>) : Bindable {
        override fun get(propId: Int): Any? {
            val name = com.morpho.core.render.Attr.nameFor(propId) ?: return null
            return vars[name]
        }
        override fun set(propId: Int, value: Any?) {}
    }

    private fun scopeOf(vararg pairs: Pair<String, Any?>): Bindable {
        pairs.forEach { (k, _) -> com.morpho.core.render.Attr.registerCustomAttr(k) }
        return MapScope(mapOf(*pairs))
    }

    @Test
    fun dottedPathResolvesThroughObjects() {
        val scope = scopeOf("user" to User("Omar", Address("Tanta")))
        val expr = ExpressionParser.getOrParse("user.name")
        assertEquals("Omar", ExpressionParser.evaluateValue(expr, scope))
    }

    @Test
    fun differentRootsSameLeafStayDistinct() {
        val scope = scopeOf(
            "user" to User("Omar", Address("Tanta")),
            "product" to Product("Phone")
        )
        val userName = ExpressionParser.evaluateValue(ExpressionParser.getOrParse("user.name"), scope)
        val productName = ExpressionParser.evaluateValue(ExpressionParser.getOrParse("product.name"), scope)
        assertEquals("Omar", userName)
        assertEquals("Phone", productName)
    }

    @Test
    fun threeSegmentPathResolves() {
        val scope = scopeOf("user" to User("Omar", Address("Tanta")))
        val expr = ExpressionParser.getOrParse("user.address.city")
        assertEquals("Tanta", ExpressionParser.evaluateValue(expr, scope))
    }

    @Test
    fun mapValuesAreReadable() {
        val scope = scopeOf("user" to mapOf("name" to "Omar", "age" to 18))
        assertEquals("Omar", ExpressionParser.evaluateValue(ExpressionParser.getOrParse("user.name"), scope))
        assertEquals(18, ExpressionParser.evaluateValue(ExpressionParser.getOrParse("user.age"), scope))
    }

    @Test
    fun missingMemberYieldsNullNotCrash() {
        val scope = scopeOf("user" to User("Omar", Address("Tanta")))
        assertNull(ExpressionParser.evaluateValue(ExpressionParser.getOrParse("user.nickname"), scope))
        assertNull(ExpressionParser.evaluateValue(ExpressionParser.getOrParse("nothing.here"), scope))
    }

    @Test
    fun dottedPathInsideExpressionEvaluates() {
        val scope = scopeOf("user" to User("Omar", Address("Tanta")))
        val expr = ExpressionParser.getOrParse("user.name + \"!\"")
        assertEquals("Omar!", ExpressionParser.evaluateValue(expr, scope))
    }

    @Test
    fun plainNameStillCompilesToSingleProp() {
        val expr = ExpressionParser.getOrParse("title")
        org.junit.Assert.assertTrue(ExpressionParser.extractPropertyId(expr) > 0)
    }

    @Test
    fun dottedPathIsNotASinglePropForTwoWay() {
        // Two-way binding needs one writable property; a path is read-only,
        // so it must not report a single property id.
        val expr = ExpressionParser.getOrParse("user.name")
        assertEquals(-1, ExpressionParser.extractPropertyId(expr))
    }
}
