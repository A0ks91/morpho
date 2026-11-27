package com.morpho.core.bind

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Test

/**
 * A layout comes from outside the app, so an expression may only read what the view model exposes as a property
 * (public getter or public field). It must not call arbitrary methods (side effects) or read private state.
 */
class MemberAccessSafetyTest {
    class Vm {
        var cleared = false
        private val secret = "token-123"
        val title = "Hello"
        val done = true
        @JvmField val raw = "field"
        fun clear() { cleared = true }
        fun size(): Int = 7
        fun reveal(): String = secret
    }

    private class MapScope(private val vars: Map<String, Any?>) : Bindable {
        override fun get(propId: Int): Any? = vars[com.morpho.core.render.Attr.nameFor(propId) ?: return null]
        override fun set(propId: Int, value: Any?) {}
    }

    private fun eval(path: String, vm: Vm): Any? {
        com.morpho.core.render.Attr.registerCustomAttr("vm")
        return ExpressionParser.evaluateValue(ExpressionParser.getOrParse(path), MapScope(mapOf("vm" to vm)))
    }

    @Test fun readsGettersAndPublicFields() {
        val vm = Vm()
        assertEquals("Hello", eval("vm.title", vm)); assertEquals(true, eval("vm.done", vm)); assertEquals("field", eval("vm.raw", vm))
    }

    @Test fun doesNotInvokeArbitraryMethods() {
        val vm = Vm()
        assertNull(eval("vm.clear", vm)); assertFalse(vm.cleared)
        assertNull(eval("vm.size", vm)); assertNull(eval("vm.reveal", vm))
    }

    @Test fun doesNotReadPrivateFields() {
        assertNull(eval("vm.secret", Vm()))
    }
}
