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
        val json = """{"type":"LinearLayout","children":[{"type":"TextView","id":"a","attributes":{"text":"hi"}}]}"""
        assertTrue(MorphoLinter.lint(json).isEmpty())
    }

    @Test fun reportsBrokenJson() {
        assertEquals("$", MorphoLinter.lint("{oops").single().path)
    }

    @Test fun reportsUnknownTypeMissingTypeAndBadAttribute() {
        val json = """{"type":"LinearLayout","children":[{"type":"Nope"},{"attributes":{"text":"x"}},{"type":"TextView","attributes":{"bogusAttr":1}}]}"""
        val issues = MorphoLinter.lint(json)
        assertEquals(3, issues.size)
        assertTrue(issues.any { it.path == "$.children[0]" && it.message.contains("Unknown view type") })
        assertTrue(issues.any { it.path == "$.children[1]" && it.message.contains("Missing") })
        assertTrue(issues.any { it.path == "$.children[2].attributes" && it.severity == LintIssue.Severity.WARNING })
    }

    @Test fun reportsDuplicateIds() {
        val json = """{"type":"LinearLayout","children":[{"type":"TextView","id":"a"},{"type":"TextView","id":"a"}]}"""
        assertTrue(MorphoLinter.lint(json).single().message.contains("Duplicate id"))
    }
}
