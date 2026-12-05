package com.morpho.gradle

import java.io.File

/**
 * Pure generator for the MorphoResources table. Kept free of Gradle types so it is unit tested.
 *
 * The single source is the app's merged `R.txt` (the `int type name 0xid` lines). It lists the app's own
 * resources and every library's, so one table covers all of them. Framework (`android`) resources are not in
 * R.txt; the runtime has a small built-in table for those.
 *
 * Names come from a file, so every name is checked before it is written into Kotlin source. A line that does
 * not pass is skipped with a warning, so a broken file cannot inject code into the generated file.
 */
internal object ResourceTableGenerator {
    private val NAME = Regex("[A-Za-z_][A-Za-z0-9_]*(\\.[A-Za-z0-9_]+)*")
    private val TYPE = Regex("[a-z][a-z0-9]*")
    private val HEX = Regex("0x[0-9a-fA-F]{1,8}")
    private val QUALIFIED = Regex("[A-Za-z_][A-Za-z0-9_]*(\\.[A-Za-z_][A-Za-z0-9_]*)*")

    /** One class-file string constant holds at most 65535 bytes, so each chunk stays well below it. */
    private const val CHUNK_BYTES = 30000

    fun isQualifiedName(value: String): Boolean = QUALIFIED.matches(value)

    fun isValidName(value: String): Boolean = NAME.matches(value)

    /**
     * Reads `type name id` triples from R.txt files. Styleable lines (`int[] styleable`, `int styleable`) are not
     * resources and are skipped. A later file does not replace an earlier one; the first id for a name wins.
     */
    fun scan(files: List<File>, warn: (String) -> Unit): Map<String, Map<String, String>> {
        val found = java.util.TreeMap<String, java.util.TreeMap<String, String>>()
        for (file in files) {
            if (!file.isFile) continue
            file.forEachLine { raw ->
                val line = raw.trim()
                if (!line.startsWith("int ")) return@forEachLine
                val parts = line.split(' ')
                if (parts.size != 4) return@forEachLine
                val (_, type, name, id) = parts
                if (type == "styleable") return@forEachLine
                if (!TYPE.matches(type) || !isValidName(name) || !HEX.matches(id)) {
                    warn("Morpho: skipped an unreadable R.txt line in ${file.name}")
                    return@forEachLine
                }
                found.getOrPut(type) { java.util.TreeMap() }.putIfAbsent(name, id.substring(2).lowercase())
            }
        }
        return found
    }

    private val PUBLIC = Regex("""<public\s+type="([a-z]+)"\s+name="([A-Za-z0-9_.]+)"\s+id="0x([0-9a-fA-F]{1,8})"""")

    /**
     * Adds the framework resources from the compile SDK's `data/res/values/public-final.xml` (every public
     * `android.R` resource with its fixed id) under the type `android:<type>`. R.txt never lists them.
     */
    private val GROUP = Regex("""<(?:staging-)?public-group(?:-final)?\s+type="([a-z]+)"\s+first-id="0x([0-9a-fA-F]{1,8})"""")
    private val BARE = Regex("""<public\s+name="([A-Za-z0-9_.]+)"\s*/>""")

    fun addAndroid(
        table: Map<String, Map<String, String>>,
        publicXml: File?,
        warn: (String) -> Unit = {},
    ): Map<String, Map<String, String>> {
        if (publicXml == null || !publicXml.isFile) return table
        val out = java.util.TreeMap<String, Map<String, String>>(table)
        val found = java.util.TreeMap<String, java.util.TreeMap<String, String>>()
        // Newer SDKs list recent resources as <public-group type=".." first-id="0x..."> with bare <public name=".."/> entries
        // whose ids count up from first-id.
        var groupType: String? = null
        var nextId = 0L
        publicXml.forEachLine { line ->
            val g = GROUP.find(line)
            if (g != null) {
                groupType = g.groupValues[1]
                nextId = g.groupValues[2].toLong(16)
                return@forEachLine
            }
            if ((line.contains("</") && line.contains("public-group"))) {
                groupType = null
                return@forEachLine
            }
            val gt = groupType
            if (gt != null) {
                val b = BARE.find(line)
                if (b == null) {
                    // A group's ids count up from first-id, so one unreadable entry makes every id after it
                    // wrong. Dropping the group costs those names; guessing would hand out wrong resource ids.
                    if (line.contains("<public")) warn("Morpho: could not read a public-group entry for android:$gt, skipping the rest of that group")
                    found.remove("android:$gt")
                    groupType = null
                    return@forEachLine
                }
                found.getOrPut("android:$gt") { java.util.TreeMap() }.putIfAbsent(b.groupValues[1], java.lang.Long.toHexString(nextId))
                nextId++
                return@forEachLine
            }
            val m = PUBLIC.find(line) ?: return@forEachLine
            val (type, name, id) = m.destructured
            found.getOrPut("android:$type") { java.util.TreeMap() }.putIfAbsent(name, id.lowercase())
        }
        out.putAll(found)
        return out
    }

    fun render(pkg: String, table: Map<String, Map<String, String>>): String = buildString {
        val chunks = ArrayList<String>()
        val cur = StringBuilder()
        for ((type, names) in table) {
            for ((name, id) in names) {
                cur.append(type).append(' ').append(name).append(' ').append(id).append('\n')
                if (cur.length >= CHUNK_BYTES) {
                    chunks.add(cur.toString())
                    cur.setLength(0)
                }
            }
        }
        if (cur.isNotEmpty()) chunks.add(cur.toString())
        appendLine("// Generated by the Morpho Gradle plugin from the app's R.txt. Do not edit.")
        appendLine("package $pkg")
        appendLine()
        appendLine("import com.morpho.core.resource.ResourceTable")
        appendLine("import com.morpho.core.resource.ResourcesBridge")
        appendLine("import com.morpho.core.resource.ResourcesTypes")
        appendLine()
        appendLine("object MorphoResources : ResourcesBridge {")
        appendLine("    private val CHUNKS = arrayOf<String>(")
        for (c in chunks) appendLine("        \"${c.replace("\\", "\\\\").replace("\"", "\\\"").replace("\n", "\\n").replace("$", "\\$")}\",")
        appendLine("    )")
        appendLine()
        appendLine("    /** Every resource of the app and its libraries. Register it once: `com.morpho.core.render.MorphoResources.register(MorphoResources.table)`. */")
        appendLine("    val table: ResourceTable by lazy(LazyThreadSafetyMode.PUBLICATION) { ResourceTable.parse(CHUNKS) }")
        appendLine()
        appendLine("    override fun getResId(type: ResourcesTypes, name: String): Int = table.id(type.typeName, name)")
        appendLine("}")
    }
}
