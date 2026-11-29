package com.morpho.core.parser

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test

/**
 * The single-pass parser must accept and reject exactly what the previous implementation did.
 *
 * [PreviousMorphoMlParser] is a frozen copy of the parser before the change; every document below
 * is parsed by both and the trees (or the errors) have to match. This is the correctness half of
 * the speed change, the benchmark in com.morpho.bench.ParserSpeedupBenchmark is the measurement half.
 */
class MorphoMlParserEquivalenceTest {
    private val current = MorphoMlParser()
    private val previous = PreviousMorphoMlParser()

    private val corpus: List<String> =
        listOf(
            // No binding anywhere: exercises the path that skips the "@{" search.
            """
            Column(padding=16, width=match_parent, id=root) {
              Text("Hello", size=18sp, color=#333333, maxLines=2)
              Row(weight=1) {
                Button("Go", onClick=navigate:detail, contentDescription="Open detail")
                Text(count, visible=true, alpha=0.5)
              }
            }
            """.trimIndent(),
            // Bindings, including spaces and a ternary inside the braces.
            """
            Column {
              Text("Hello @{user.name}", size=18sp)
              Text("@{a}", visibility=@{count > 0 ? 0 : 2})
              Image(src=@{item.icon}, onClick=@{open(item.id)})
            }
            """.trimIndent(),
            """Text("a \"q\"\nb", hint="tab\there", visibility=@{count > 0 ? 0 : 2})""",
            """Text(x=str:12, y=int:7, z=float:2.5, w=bool:true, v=bool:false)""",
            """Text(a=str:12, b=int:-7, c=float:.5, d=bool:true)""",
            """
            // leading comment
            Column( // inline comment
              padding=4 // trailing comment
            ) {
              Text("x") // after a node
            }
            """.trimIndent(),
            """Text("first", size=12, weight=1)""",
            """Column(alignParentTop=true, layout_gravity=center, constraintTop_toTopOf=parent)""",
            """Text(alpha=-1, beta=-0, gamma=1.25, delta=.5, eps=0, zeta=123456789, eta=1234567890123)""",
            """Text(نص="مرحبا", размер=12)""",
            """Text("value with ( paren and , comma", size=18sp)""",
            """Text("", size=12)""",
            """Text(color=#FF0000, size=18sp, textStyle=bold)""",
            """Box { Scroll { Image(src=res:icon) } }""",
            "Column\r\n{\r\n\tText(\"x\")\r\n}\r\n",
            """Text(id="7", text="16", hint="true", tag=null)""",
            """Text(onClick=plainAction, onLongClick=navigate:detail:x)""",
            """Column("positional", size=12) { }""",
            // Deep but legal nesting.
            deep(150),
        )

    private val invalid: List<String> =
        listOf(
            "",
            "Column { Text(\"x\")",
            "Text(\"abc)",
            "Text(a, b)",
            "Text() Text()",
            "Text(a=)",
            "Text(int:abc)",
            "Text(bool:maybe)",
            "Text(",
            "Text(value=@{open)",
            "Column {",
        )

    @Test fun sameTreeForEveryDocument() {
        assertTrue(corpus.size >= 15)
        for (doc in corpus) {
            assertEquals("document:\n$doc", previous.parse(doc), current.parse(doc))
        }
    }

    @Test fun sameTreeOnGeneratedScreens() {
        // The documents the benchmark times, so what is measured is also checked for equality.
        for (cards in intArrayOf(1, 2, 20)) {
            val tree = com.morpho.bench.sampleTree(cards)
            // Plain form: the frozen parser cannot read marked values, so equivalence is checked on
            // the unmarked input that both accept.
            for (source in listOf(MorphoMlWriter.write(tree, pretty = false, typed = false), MorphoMlWriter.write(tree, typed = false))) {
                assertEquals("cards=$cards", previous.parse(source), current.parse(source))
            }
        }
    }

    @Test fun sameErrorForEveryBrokenDocument() {
        for (doc in invalid) {
            val a = errorOf({ previous.parse(it) }, doc)
            val b = errorOf({ current.parse(it) }, doc)
            assertEquals("document:\n$doc", a.message, b.message)
            assertEquals("document:\n$doc line", a.line, b.line)
            assertEquals("document:\n$doc column", a.column, b.column)
        }
    }

    /** [n] nested Columns around one Text, still under the depth limit. */
    private fun deep(n: Int): String {
        val sb = StringBuilder()
        for (k in 1..n) sb.append("Column(padding=$k) { ")
        sb.append("Text(\"x\")")
        repeat(n) { sb.append(" }") }
        return sb.toString()
    }

    private fun errorOf(
        parse: (String) -> LayoutNode,
        doc: String,
    ): MorphoMlException =
        try {
            parse(doc)
            fail("should not parse: $doc")
            throw IllegalStateException()
        } catch (e: MorphoMlException) {
            e
        }
}
