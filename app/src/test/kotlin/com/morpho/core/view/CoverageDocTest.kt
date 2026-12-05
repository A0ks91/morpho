package com.morpho.core.view

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * Holds docs/COVERAGE.md's view table to the registry golden. The table was described as generated, but nothing
 * regenerated it, so it drifted: AppCompatToolbar was registered and never documented, and one row still named
 * SimpleViewAdapter for a type the registry builds with SubclassAdapter.
 *
 * The type names must match the golden exactly. The adapter and class columns do not: the table is grouped by the
 * module that provides a type and names that module's adapter, while the golden records the registration that wins
 * last, which for Button, TextView, ImageView and friends is the Material-preferred override in morpho-material.
 */
class CoverageDocTest {
    private val registry = File("src/test/resources/registry.txt")
    private val doc = File("../docs/COVERAGE.md")

    private fun registryRows(): Map<String, Pair<String, String>> =
        registry.readLines().filter { it.isNotBlank() }.associate { line ->
            val parts = line.trim().split(Regex("\\s+"))
            parts[0] to (parts[1] to parts[2])
        }

    private fun docRows(): Map<String, Pair<String, String>> =
        doc.readLines().mapNotNull { line ->
            val cells = line.split('|').map { it.trim() }
            if (cells.size < 5 || cells[1].isEmpty() || cells[1] == "Type") return@mapNotNull null
            val fqcn = cells[3].trim('`')
            if (!fqcn.contains('.')) return@mapNotNull null
            cells[1] to (cells[2] to fqcn)
        }.toMap()

    @Test fun viewTableMatchesTheRegistryGolden() {
        assertTrue("docs/COVERAGE.md not found at ${doc.absolutePath}", doc.isFile)
        val golden = registryRows()
        val documented = docRows()
        assertEquals("types missing from docs/COVERAGE.md", emptyList<String>(), (golden.keys - documented.keys).sorted())
        assertEquals("types in docs/COVERAGE.md that are not registered", emptyList<String>(), (documented.keys - golden.keys).sorted())
        val claimed = Regex("## View types \\((\\d+)\\)").find(doc.readText())?.groupValues?.get(1)?.toInt()
        assertEquals("the count in the View types heading", golden.size, claimed)
    }
}
