package com.morpho.tooling

import com.morpho.core.parser.LayoutNode
import com.morpho.core.parser.MorphoBinary
import com.morpho.core.parser.MorphoMlWriter
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/** The duplicate-id check has to fire for every format Morpho reads, not only JSON. */
@RunWith(RobolectricTestRunner::class)
class MorphoLintBinaryTest {
    private fun duplicateIds() = LayoutNode(type = "FrameLayout", id = "same", children = listOf(LayoutNode(type = "TextView", id = "same")))

    private fun uniqueIds() = LayoutNode(type = "FrameLayout", id = "one", children = listOf(LayoutNode(type = "TextView", id = "two")))

    private fun List<LintIssue>.duplicateErrors() = filter { it.severity == LintIssue.Severity.ERROR && it.message.contains("Duplicate id") }

    @Test fun duplicateIdsInMorphoMlAreAnError() {
        val text = MorphoMlWriter.write(duplicateIds())
        assertTrue(MorphoLinter.lint(text).duplicateErrors().isNotEmpty())
    }

    @Test fun duplicateIdsInBinaryAreAnError() {
        val bytes = MorphoBinary.encode(duplicateIds())
        assertTrue(MorphoLinter.lint(bytes).duplicateErrors().isNotEmpty())
    }

    @Test fun uniqueIdsInBinaryPass() {
        val bytes = MorphoBinary.encode(uniqueIds())
        assertTrue(MorphoLinter.lint(bytes).duplicateErrors().isEmpty())
    }

    @Test fun corruptBinaryIsAClearError() {
        val issues = MorphoLinter.lint(byteArrayOf(1, 2, 3, 4, 5))
        assertTrue(issues.size == 1 && issues.single().message.contains("corrupt"))
    }
}
