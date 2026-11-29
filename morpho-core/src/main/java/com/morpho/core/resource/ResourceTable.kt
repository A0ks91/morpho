package com.morpho.core.resource

/**
 * A ready name to id table for every resource of the app and all its libraries. The Morpho Gradle
 * plugin builds it at build time from the app's merged `R.txt`, so a lookup is two hash reads and
 * never calls `Resources.getIdentifier`. Register it once with `MorphoResources.register(table)`.
 */
public class ResourceTable private constructor(
    private val byType: HashMap<String, HashMap<String, Int>>,
) {
    /** The id of [name] of [type] (`string`, `color`, `drawable`...), or 0 when it is not in the table. */
    public fun id(
        type: String,
        name: String,
    ): Int = byType[type]?.get(name) ?: 0

    /** Number of entries. */
    public val size: Int get() = byType.values.sumOf { it.size }

    public companion object {
        /**
         * Reads lines of `type name hexid` (one per resource). The plugin splits the text into chunks because
         * one class-file string constant is limited to 64 KB. Bad lines are skipped.
         */
        public fun parse(chunks: Array<String>): ResourceTable {
            val map = HashMap<String, HashMap<String, Int>>(32)
            for (chunk in chunks) {
                var start = 0
                val n = chunk.length
                while (start < n) {
                    var end = chunk.indexOf('\n', start)
                    if (end < 0) end = n
                    val sp1 = chunk.indexOf(' ', start)
                    val sp2 = if (sp1 in start until end) chunk.indexOf(' ', sp1 + 1) else -1
                    if (sp1 > start && sp2 in (sp1 + 2)..end) {
                        val id = chunk.substring(sp2 + 1, end).toLongOrNull(16)?.toInt()
                        if (id != null) {
                            val type = chunk.substring(start, sp1)
                            map.getOrPut(type) { HashMap(256) }[chunk.substring(sp1 + 1, sp2)] = id
                        }
                    }
                    start = end + 1
                }
            }
            return ResourceTable(map)
        }
    }
}
