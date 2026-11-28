package com.morpho.core.view

import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * Every view tag key (a hex constant named *TAG* or *KEY*) in the library sources must be different:
 * two features sharing a key silently overwrite each other's data on the same view.
 */
class ViewTagKeysUniqueTest {
    @Test fun noTwoTagKeysShareAValue() {
        var root: File? = File("").absoluteFile
        while (root != null && !File(root, "morpho-xml").isDirectory) root = root.parentFile
        requireNotNull(root) { "repo root not found" }
        val re = Regex("""(?:const\s+val|val)\s+([A-Z_]*(?:TAG|KEY)[A-Z_]*)\s*(?::\s*Int)?\s*=\s*(0x[0-9A-Fa-f]+)""")
        val seen = HashMap<Long, String>()
        val clashes = ArrayList<String>()
        root.listFiles { f -> f.isDirectory && f.name.startsWith("morpho-") }!!.forEach { module ->
            File(module, "src/main").walkTopDown().filter { it.extension == "kt" }.forEach { file ->
                re.findAll(file.readText()).forEach { m ->
                    val value = m.groupValues[2].substring(2).toLong(16)
                    val who = "${file.name}:${m.groupValues[1]}"
                    val prev = seen.put(value, who)
                    if (prev != null) clashes.add("$prev and $who share ${m.groupValues[2]}")
                }
            }
        }
        assertTrue("found only ${seen.size} keys", seen.size >= 15)
        assertTrue(clashes.joinToString("\n"), clashes.isEmpty())
    }
}
