package com.morpho.core.parser

import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/** The fast compile path must produce exactly what the binding-aware path produces. */
@RunWith(RobolectricTestRunner::class)
class CompilerEquivalenceTest {
    private val compiler = BlueprintCompiler()

    private val source = """
        Column(padding=16, width=match_parent, id=root, visible=false) {
          Text("Hello @{user.name}", size=18sp, color=#333333, maxLines=2, alpha=0.5)
          Row(weight=1, contentDescription="row") {
            Button("Go", onClick=navigate:detail)
            Text(count, visible=true, custom=abc, tag=x)
          }
          Column() { Column() { Text("flatten me") } }
        }
    """.trimIndent()

    @Test fun fastCompileEqualsBindingAwareCompile() {
        val tree = MorphoMlParser().parse(source)
        assertEquals(compiler.compileWithBindings(tree).blueprint, compiler.compile(tree))
    }

    @Test fun typedFromIdsMatchesOldBuilder() {
        val attrs = linkedMapOf<String, Any>("padding" to 4, "alpha" to 0.5f, "enabled" to true, "text" to "a", "textSize" to 12, "id2" to "z")
        val ids = IntArray(attrs.size); val vals = arrayOfNulls<Any?>(attrs.size)
        var i = 0
        for ((k, v) in attrs) { ids[i] = com.morpho.core.render.Attr.fromString(k); vals[i] = v; i++ }
        assertEquals(TypedAttributeArray.fromAttributes(attrs), TypedAttributeArray.fromIdsAndValues(ids, vals, attrs.size))
    }
}
