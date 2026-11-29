package com.morpho.tooling

import com.morpho.core.view.BuiltinAdapters
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment

@RunWith(RobolectricTestRunner::class)
class MorphoLinterTest {
    @Before fun setUp() { BuiltinAdapters.registerAll(RuntimeEnvironment.getApplication()) }

    @Test fun validLayoutHasNoIssues() {
        val json = """{"version":1,"root":{"type":"LinearLayout","children":[{"type":"TextView","id":"a","attributes":{"text":"hi"}}]}}"""
        assertTrue(MorphoLinter.lint(json).isEmpty())
    }

    @Test fun checksLayoutParamKeys() {
        val ok = """{"version":1,"root":{"type":"LinearLayout","children":[{"type":"TextView","layoutParams":{"width":-1,"layout_marginStart":4,"layout_constraintTop_toBottomOf":"a","weight":1}}]}}"""
        assertTrue(MorphoLinter.lint(ok).isEmpty())
        val bad = """{"version":1,"root":{"type":"LinearLayout","children":[{"type":"TextView","layoutParams":{"widht":-1}},{"type":"TextView","layoutParams":5}]}}"""
        val issues = MorphoLinter.lint(bad)
        assertEquals(2, issues.size)
        assertTrue(issues.any { it.message.contains("Unknown layout param \"widht\"") })
        assertTrue(issues.any { it.message.contains("must be an object") })
    }

    @Test fun reportsBrokenJson() {
        assertEquals("$", MorphoLinter.lint("{oops").single().path)
        assertTrue(MorphoLinter.lint("{}").single().message.contains("Missing"))
    }

    @Test fun reportsUnknownTypeMissingTypeAndBadAttribute() {
        val json = """{"version":1,"root":{"type":"LinearLayout","children":[{"type":"Nope"},{"attributes":{"text":"x"}},{"type":"TextView","attributes":{"bogusAttr":1}}]}}"""
        val issues = MorphoLinter.lint(json)
        assertEquals(3, issues.size)
        assertTrue(issues.any { it.path == "$.root.children[0]" && it.message.contains("Unknown view type") })
        assertTrue(issues.any { it.path == "$.root.children[1]" && it.message.contains("Missing") })
        assertTrue(issues.any { it.path == "$.root.children[2].attributes" && it.severity == LintIssue.Severity.WARNING })
    }

    @Test fun reportsDuplicateIds() {
        val json = """{"version":1,"root":{"type":"LinearLayout","children":[{"type":"TextView","id":"a"},{"type":"TextView","id":"a"}]}}"""
        assertTrue(MorphoLinter.lint(json).single().message.contains("Duplicate id"))
    }

    @Test fun lintsMorphoMlWithPositions() {
        assertTrue(MorphoLinter.lint("Column { Text(\"hi\") }").isEmpty())
        assertTrue(MorphoLinter.lint("Column { Nope }").single().message.contains("Unknown view type"))
        assertTrue(MorphoLinter.lint("Column {\n Text(").single().path.startsWith("line 2"))
    }

    @Test fun veryDeepNestingIsReportedNotCrashed() {
        val deep = "[".repeat(100_000) + "]".repeat(100_000)
        val issues = MorphoLinter.lint(deep)
        assertTrue(issues.single().message.contains("deeper"))
        val quoted = """{"version":1,"root":{"type":"TextView","attributes":{"text":"{{{{[[[[ \" {"}}}"""
        assertTrue(MorphoLinter.lint(quoted).none { it.message.contains("deeper") })
    }

    @Test fun idsWithTheSameViewIdHashAreReported() {
        // "Aa" and "BB" have the same String.hashCode.
        val json = """{"version":1,"root":{"type":"LinearLayout","children":[{"type":"TextView","id":"Aa"},{"type":"TextView","id":"BB"}]}}"""
        assertTrue(MorphoLinter.lint(json).any { it.message.contains("same view id hash") })
    }
}
