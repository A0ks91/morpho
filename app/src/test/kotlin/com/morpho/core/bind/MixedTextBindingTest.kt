package com.morpho.core.bind

import android.widget.FrameLayout
import android.widget.TextView
import com.morpho.api.Morpho
import com.morpho.core.inflate.ViewInflator
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class MixedTextBindingTest {
    private val ctx = org.robolectric.RuntimeEnvironment.getApplication()

    private fun text(template: String, vars: String, set: Map<String, Any?>): String {
        Morpho.initialize(ctx)
        val c = FrameLayout(ctx)
        val key = "mixed-" + template.hashCode()
        val json = """{"version":1,"data":{"variables":{$vars}},"root":{"type":"LinearLayout","children":[{"type":"TextView","id":"t","attributes":{"text":"$template"}}]}}"""
        Morpho.inflateWithBindings(c, json.byteInputStream(), cacheKey = key).getOrThrow()
        set.forEach { (k, v) -> Morpho.setBindingVariable(key, k, v) }
        return c.findViewById<TextView>(ViewInflator.stableViewId("t")).text.toString()
    }

    @Test fun literalPrefixIsKept() = assertEquals("Hi Ali", text("Hi @{name}", "\"name\":\"String\"", mapOf("name" to "Ali")))
    @Test fun literalSuffixIsKept() = assertEquals("Ali!", text("@{name}!", "\"name\":\"String\"", mapOf("name" to "Ali")))
    @Test fun twoExpressionsWithTextBetween() = assertEquals("3 of 10", text("@{a} of @{b}", "\"a\":\"Int\",\"b\":\"Int\"", mapOf("a" to 3, "b" to 10)))
    @Test fun pureExpressionIsUnchanged() = assertEquals("Ali", text("@{name}", "\"name\":\"String\"", mapOf("name" to "Ali")))
    @Test fun quotesAndBackslashesInLiteralsSurvive() = assertEquals("it's Ali \\ ok", text("it's @{name} \\\\ ok", "\"name\":\"String\"", mapOf("name" to "Ali")))
    @Test fun unterminatedExpressionDoesNotCrash() { text("Hi @{name", "\"name\":\"String\"", mapOf("name" to "Ali")) }
    @Test fun emptyExpressionDoesNotCrash() { text("Hi @{} there", "\"name\":\"String\"", mapOf("name" to "Ali")) }
}
