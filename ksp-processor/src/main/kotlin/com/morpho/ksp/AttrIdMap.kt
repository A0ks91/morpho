package com.morpho.ksp

/**
 * The persisted attribute-id catalog for developer-declared custom attributes.
 *
 * Every custom attribute name a project declares gets one integer id and keeps it forever.
 * The catalog is a committed text file the processor reads and extends; it is never re-sorted
 * and ids are never reassigned. That is the property the format depends on: a payload encoded
 * against an older catalog still decodes against a newer one, because adding an attribute can
 * only append a fresh id, never shift an existing one.
 *
 * Ids live in a band of their own, between the built-in range and the range the runtime hands to
 * names a server invents, so no two of the three can ever collide:
 * built-ins 1..1997, compile-time custom 2048..9999, runtime-invented 10000..26383. Pure logic,
 * no KSP types, so the rules are unit-tested directly.
 */
internal class AttrIdMap private constructor(
    val entries: LinkedHashMap<String, Int>,
    val errors: List<String>,
) {
    companion object {
        /** First id of the compile-time band; built-in attributes stay below it. */
        const val BASE: Int = 2048

        /** Last id of the compile-time band. The runtime band starts at 10000. */
        const val MAX: Int = 9999

        private const val HEADER = "# Morpho custom attribute ids: name<TAB>id, one per line."
        private const val HEADER_TWO = "# Assigned once by the KSP processor and never reassigned. Commit this file."

        /**
         * Reads a catalog. Malformed lines, duplicate names, duplicate ids and ids outside the
         * band are collected as errors rather than thrown, so the processor can report them all
         * at once and fail the build.
         */
        fun parse(text: String): AttrIdMap {
            val entries = LinkedHashMap<String, Int>()
            val errors = mutableListOf<String>()
            val seenIds = HashMap<Int, String>()
            for ((index, raw) in text.lineSequence().withIndex()) {
                val line = raw.trim()
                if (line.isEmpty() || line.startsWith("#")) continue
                val parts = line.split('\t', ' ')
                if (parts.size != 2) {
                    errors += "line ${index + 1}: expected name and id, found \"$line\""
                    continue
                }
                val name = parts[0].trim()
                val id = parts[1].trim().toIntOrNull()
                if (name.isEmpty() || id == null) {
                    errors += "line ${index + 1}: expected name and id, found \"$line\""
                    continue
                }
                if (id < BASE || id > MAX) {
                    errors += "line ${index + 1}: id $id for \"$name\" is outside the custom band $BASE..$MAX"
                    continue
                }
                if (entries.containsKey(name)) {
                    errors += "line ${index + 1}: \"$name\" appears twice"
                    continue
                }
                val owner = seenIds[id]
                if (owner != null) {
                    errors += "line ${index + 1}: id $id is used by both \"$owner\" and \"$name\""
                    continue
                }
                entries[name] = id
                seenIds[id] = name
            }
            return AttrIdMap(entries, errors)
        }
    }

    /** The next free id: one past the highest assigned, so ids only ever grow. */
    private fun nextId(): Int = (entries.values.maxOrNull() ?: (BASE - 1)) + 1

    /**
     * Assigns an id to every name the catalog does not already hold, appending in the order given
     * so the result is deterministic for a given build. Returns true when the catalog changed and
     * the file needs committing.
     */
    fun extend(names: Collection<String>): Boolean {
        var changed = false
        val errors = errors.toMutableList()
        for (name in names) {
            if (entries.containsKey(name)) continue
            val id = nextId()
            if (id > MAX) {
                errors += "the custom attribute band is full: \"$name\" cannot be assigned an id"
                break
            }
            entries[name] = id
            changed = true
        }
        if (errors.size != this.errors.size) {
            // A full band is a build error, so it has to reach the processor.
            fullBandError = errors.last()
        }
        return changed
    }

    /** Set when [extend] ran out of ids. */
    var fullBandError: String? = null
        private set

    /** The catalog file contents: a header, then one name and id per line in assignment order. */
    fun serialize(): String =
        buildString {
            appendLine(HEADER)
            appendLine(HEADER_TWO)
            for ((name, id) in entries) appendLine("$name\t$id")
        }
}
