package com.morpho.ksp

/**
 * A persisted id catalog: names mapped to integer ids that are assigned once and never reassigned.
 *
 * The catalog is a committed text file the processor reads and extends. It is never re-sorted and
 * ids are never reused, which is the property a wire format depends on: a payload encoded against
 * an older catalog still decodes against a newer one, because adding a name can only append a
 * fresh id, never shift an existing one.
 *
 * Each catalog owns a band of the id space, so ids from two catalogs can never collide. Pure
 * logic, no KSP types, so the rules are unit-tested directly.
 */
internal class IdCatalog private constructor(
    val entries: LinkedHashMap<String, Int>,
    val errors: List<String>,
    private val base: Int,
    private val max: Int,
    private val header: List<String>,
) {
    companion object {
        /**
         * Reads a catalog for one band. Malformed lines, duplicate names, duplicate ids and ids
         * outside the band are collected as errors rather than thrown, so the processor can report
         * them all at once and fail the build.
         */
        fun parse(
            text: String,
            base: Int,
            max: Int,
            header: List<String>,
        ): IdCatalog {
            val entries = LinkedHashMap<String, Int>()
            val errors = mutableListOf<String>()
            val seenIds = HashMap<Int, String>()
            for ((index, raw) in text.lineSequence().withIndex()) {
                val line = raw.trim()
                if (line.isEmpty() || line.startsWith("#")) continue
                val parts = line.split('\t', ' ')
                val name = parts.firstOrNull()?.trim().orEmpty()
                val id = parts.getOrNull(1)?.trim()?.toIntOrNull()
                if (parts.size != 2 || name.isEmpty() || id == null) {
                    errors += "line ${index + 1}: expected name and id, found \"$line\""
                    continue
                }
                if (id < base || id > max) {
                    errors += "line ${index + 1}: id $id for \"$name\" is outside the band $base..$max"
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
            return IdCatalog(entries, errors, base, max, header)
        }
    }

    /** Set when [extend] ran out of ids. */
    var fullBandError: String? = null
        private set

    /** The next free id: one past the highest assigned, so ids only ever grow. */
    private fun nextId(): Int = (entries.values.maxOrNull() ?: (base - 1)) + 1

    /**
     * Assigns an id to every name the catalog does not already hold, appending in the order given
     * so the result is deterministic for a given build. Returns true when the catalog changed and
     * the file needs committing.
     */
    fun extend(names: Collection<String>): Boolean {
        var changed = false
        for (name in names) {
            if (entries.containsKey(name)) continue
            val id = nextId()
            if (id > max) {
                fullBandError = "the band $base..$max is full: \"$name\" cannot be assigned an id"
                break
            }
            entries[name] = id
            changed = true
        }
        return changed
    }

    /** The catalog file contents: a header, then one name and id per line in assignment order. */
    fun serialize(): String =
        buildString {
            for (line in header) appendLine(line)
            for ((name, id) in entries) appendLine("$name\t$id")
        }
}

/**
 * The catalog for developer-declared custom attributes.
 *
 * Bands: built-in attributes 1..1997, this catalog 2048..9999, names the runtime invents for
 * server-supplied layouts 10000..26383. No two can collide.
 */
internal object AttrIdMap {
    const val BASE: Int = 2048
    const val MAX: Int = 9999

    private val HEADER =
        listOf(
            "# Morpho custom attribute ids: one \"name<TAB>id\" per line.",
            "# Assigned once by the KSP processor and never reassigned. Commit this file.",
        )

    fun parse(text: String): IdCatalog = IdCatalog.parse(text, BASE, MAX, HEADER)
}

/**
 * The catalog for view types. A type id is what the binary format stores instead of a type name,
 * so it has to be as stable as an attribute id, and it lives in its own namespace: a type id and
 * an attribute id are never compared.
 */
internal object ViewTypeIdMap {
    const val BASE: Int = 1
    const val MAX: Int = 4095

    private val HEADER =
        listOf(
            "# Morpho view type ids: one \"type<TAB>id\" per line.",
            "# Assigned once by the KSP processor and never reassigned. Commit this file.",
        )

    fun parse(text: String): IdCatalog = IdCatalog.parse(text, BASE, MAX, HEADER)
}
