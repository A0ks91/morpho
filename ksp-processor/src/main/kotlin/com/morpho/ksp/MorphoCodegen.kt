package com.morpho.ksp

/**
 * Pure source generation for the Morpho KSP processor.
 *
 * This object has no KSP dependencies so the generated output can be unit
 * tested directly. It carries NO copy of the attribute-id table: every
 * built-in attribute is emitted as a reference to its [com.morpho.core.render.Attr]
 * constant (derived mechanically from the attribute name), and every custom
 * attribute is emitted as its constant from the committed catalog, so generated
 * code never registers an id at runtime. The runtime `Attr` object stays the
 * single source of truth, so the "shifted
 * attribute ids" bug class (a stale hard-coded copy drifting from `Attr`)
 * cannot reoccur: a renamed or removed attribute fails compilation here
 * instead of silently mis-resolving at runtime.
 */
object MorphoCodegen {

    data class AdapterInfo(val className: String, val type: String, val priority: Int)

    data class DirectSetterInfo(
        val attrName: String,
        val enclosingClass: String,
        val isMethod: Boolean,
        val targetName: String,
        val propertyType: String
    )

    data class LayoutNode(
        val type: String,
        val id: String?,
        val attributes: Map<String, Any?>?,
        val layoutParams: Map<String, Any?>?,
        val children: List<LayoutNode>?,
        val interactions: Map<String, Map<String, Any?>>? = null,
        val persistence: String? = null,
        val focusable: Boolean? = null,
        val accessibility: Map<String, Any?>? = null,
        val bindings: Map<String, String>? = null,
        val touchMode: String? = null,
        /** `data.variables` of a root node: name to type, the defaults source for bindings. */
        val dataVariables: Map<String, String>? = null,
        /** The layout document's top-level `"name"` (root only): its update identity for view patches. */
        val name: String? = null
    )

    private val IDENTIFIER = Regex("[A-Za-z_][A-Za-z0-9_]*")

    private val KOTLIN_HARD_KEYWORDS = setOf(
        "as", "break", "class", "continue", "do", "else", "false", "for", "fun",
        "if", "in", "interface", "is", "null", "object", "package", "return",
        "super", "this", "throw", "true", "try", "typealias", "typeof", "val",
        "var", "when", "while"
    )

    fun isValidIdentifier(s: String): Boolean =
        IDENTIFIER.matches(s) && s !in KOTLIN_HARD_KEYWORDS

    /** camelCase / mixed names to the UPPER_SNAKE constant name used by `Attr`. */
    fun toConstName(name: String): String =
        name.replace(Regex("([a-z0-9])([A-Z])")) { "${it.groupValues[1]}_${it.groupValues[2]}" }
            .uppercase()

    /**
     * Reference to the integer id of an attribute. Built-ins resolve to the
     * `Attr` constant; custom attributes (declared via annotations) resolve at
     * runtime so their id always matches the runtime registry.
     */
    fun attrRef(name: String, customAttrNames: Set<String>, builtins: Map<String, String> = emptyMap()): String =
        builtins[name]?.let { "Attr.$it" }
            ?: customAttrConsts[name]?.let { "MorphoAttrIds.$it" }
            ?: if (name in customAttrNames) {
                // A declared custom attribute gets its id from the committed catalog and nothing else:
                // generated code holds the constant, so no id is ever invented at runtime. Reaching
                // this means the catalog was not extended, which the build has to fix, not the device.
                throw IllegalArgumentException(
                    "custom attribute \"$name\" has no id in the committed catalog; " +
                        "build once to append it and commit the catalog file",
                )
            } else {
                "Attr.${toConstName(name)}"
            }

    /**
     * Const names for the attributes in the committed catalog, installed by the processor before
     * it generates anything. A name found here is emitted as its compile-time id, so generated
     * code holds an int literal and never resolves a name at runtime.
     */
    @Volatile
    internal var customAttrConsts: Map<String, String> = emptyMap()

    /** Escapes a string as a valid Kotlin string literal (quotes, slashes, $, controls). */
    fun stringLiteral(s: String): String = buildString(s.length + 2) {
        append('"')
        for (c in s) {
            when (c) {
                '\\' -> append("\\\\")
                '"' -> append("\\\"")
                '\n' -> append("\\n")
                '\r' -> append("\\r")
                '\t' -> append("\\t")
                '$' -> append("\\$")
                else -> if (c.code < 0x20 || c.code == 0x7F) {
                    append("\\u").append(c.code.toString(16).padStart(4, '0'))
                } else append(c)
            }
        }
        append('"')
    }

    // ── CompiledAdapters ────────────────────────────────────────────────────

    fun compiledAdaptersSource(adapters: List<AdapterInfo>): String {
        val sorted = adapters.sortedByDescending { it.priority }
        return buildString {
            appendLine("package com.morpho.generated")
            appendLine()
            appendLine("import com.morpho.core.view.ViewFactoryRegistry")
            appendLine("import com.morpho.view.adapter.ViewAdapter")
            appendLine("import android.view.View")
            for (a in sorted) appendLine("import ${a.className}")
            appendLine()
            appendLine("/** Adapter registrations generated from @MorphoView annotations. Do not edit. */")
            appendLine("@Suppress(\"unused\")")
            appendLine("object CompiledAdapters {")
            appendLine("    @JvmStatic")
            appendLine("    fun registerAll() {")
            if (sorted.isNotEmpty()) {
                appendLine("        val adapters: Map<String, ViewAdapter<out View>> = mapOf(")
                for ((i, a) in sorted.withIndex()) {
                    val comma = if (i < sorted.size - 1) "," else ""
                    appendLine("            ${stringLiteral(a.type)} to ${a.className.substringAfterLast('.')}()$comma")
                }
                appendLine("        )")
                appendLine("        ViewFactoryRegistry.batchRegister(adapters)")
            }
            appendLine("    }")
            appendLine("}")
        }
    }

    // ── CompiledAttributeSetters ────────────────────────────────────────────

    /**
     * A stable fingerprint of a catalog: FNV-1a 32 over each name and its id in assignment order.
     * Two builds with the same catalog produce the same value; a catalog that gained or renumbered
     * anything produces a different one. The binary format carries this so a payload built against
     * one catalog can be rejected by a reader holding another, instead of resolving an id to the
     * wrong name.
     */
    fun catalogId(ids: Map<String, Int>): Int {
        var hash = -0x7ee3623b // 2166136261 as a signed Int
        for ((name, id) in ids) {
            for (b in (name + "\t" + id + "\n").toByteArray(Charsets.UTF_8)) {
                hash = hash xor (b.toInt() and 0xFF)
                hash *= 16777619
            }
        }
        return hash
    }

    /**
     * Compile-time ids for developer-declared custom attributes, read from the committed catalog.
     * Each name becomes a const, so call sites hold an int literal and nothing is allocated or
     * looked up at runtime. An id here is permanent: the catalog only ever appends.
     */
    /** The const name generated for each attribute name, de-duplicated after upper-casing. */
    fun attrConstNames(ids: Map<String, Int>): Map<String, String> =
        uniqueConsts(ids.keys) { name -> name.replace(Regex("[^A-Za-z0-9]"), "_").uppercase() }

    /** One distinct const per name: a name that upper-cases onto another gets a numeric suffix. */
    private fun uniqueConsts(
        names: Collection<String>,
        naming: (String) -> String,
    ): Map<String, String> {
        val consts = LinkedHashMap<String, String>()
        val used = HashSet<String>()
        for (name in names) {
            var const = naming(name)
            if (const.isEmpty() || const[0].isDigit()) const = "ATTR_$const"
            var candidate = const
            var n = 2
            while (!used.add(candidate)) candidate = const + "_" + n++
            consts[name] = candidate
        }
        return consts
    }

    fun attrIdsSource(ids: Map<String, Int>): String {
        val consts = attrConstNames(ids)
        return catalogSource(
            objectName = "MorphoAttrIds",
            doc =
                listOf(
                    "/**",
                    " * Ids for developer-declared custom attributes, from the committed catalog.",
                    " * An id here never changes once assigned. Do not edit. */",
                ),
            idOfDoc = "/** The id for a declared custom attribute, or 0 when the name is not in the catalog. */",
            ids = ids,
            consts = consts,
        ) {
            appendLine()
            appendLine("    /** Every declared custom attribute id, for validation and diagnostics. */")
            appendLine("    public val all: IntArray = intArrayOf(${ids.values.joinToString(", ")})")
            appendLine()
            appendLine("    /**")
            appendLine("     * Installs every id in the runtime table, so a name resolved by parsing and a name")
            appendLine("     * baked into generated code get the same id. Called once from initialization.")
            appendLine("     */")
            appendLine("    public fun register() {")
            appendLine("        for ((name, id) in byName) com.morpho.core.render.Attr.seedCustomAttr(name, id)")
            appendLine("    }")
        }
    }

    /**
     * Compile-time ids for view types, read from the committed catalog. The binary format stores
     * one of these instead of a type name, so the id has to be permanent. The reverse map lets a
     * decoder turn an id back into the name it registers under.
     */
    fun viewTypeIdsSource(ids: Map<String, Int>): String {
        // Type names are class names, so they keep their camel-case word breaks in the const.
        val consts = uniqueConsts(ids.keys) { toConstName(it) }
        return catalogSource(
            objectName = "MorphoViewTypeIds",
            doc =
                listOf(
                    "/**",
                    " * Ids for view types, from the committed catalog. An id here never changes",
                    " * once assigned. Do not edit. */",
                ),
            idOfDoc = "/** The id for a view type, or 0 when the type is not in the catalog. */",
            ids = ids,
            consts = consts,
        ) {
            appendLine()
            appendLine("    private val byId: Map<Int, String> =")
            appendLine("        java.util.HashMap<Int, String>(${ids.size * 2}).apply {")
            for ((name, id) in ids) appendLine("            put($id, ${stringLiteral(name)})")
            appendLine("        }")
            appendLine()
            appendLine("    /** The type name for an id, or null when the id is unknown to this catalog. */")
            appendLine("    public fun nameOf(id: Int): String? = byId[id]")
            appendLine()
            appendLine("    /** Every type id in the catalog, for the catalog identity check. */")
            appendLine("    public val all: IntArray = intArrayOf(${ids.values.joinToString(", ")})")
        }
    }

    /**
     * One generated id catalog: the fingerprint, a const per name, the name-to-id map and [idOf].
     * Both catalogs differ only in their doc, their const naming and the extra members they
     * publish, so those are the parameters; the rest is emitted once.
     */
    private fun catalogSource(
        objectName: String,
        doc: List<String>,
        idOfDoc: String,
        ids: Map<String, Int>,
        consts: Map<String, String>,
        extra: StringBuilder.() -> Unit,
    ): String =
        buildString {
            appendLine("package com.morpho.generated")
            appendLine()
            for (line in doc) appendLine(line)
            appendLine("@Suppress(\"unused\")")
            appendLine("public object $objectName {")
            appendLine("    /** Fingerprint of the catalog these ids came from. Payloads carry it. */")
            appendLine("    public const val CATALOG_ID: Int = ${catalogId(ids)}")
            for ((name, id) in ids) appendLine("    public const val ${consts[name]}: Int = $id")
            appendLine()
            appendLine("    private val byName: Map<String, Int> =")
            appendLine("        java.util.HashMap<String, Int>(${ids.size * 2}).apply {")
            for ((name, id) in ids) appendLine("            put(${stringLiteral(name)}, ${consts[name]})")
            appendLine("        }")
            appendLine()
            appendLine("    $idOfDoc")
            appendLine("    public fun idOf(name: String): Int = byName[name] ?: 0")
            extra()
            appendLine("}")
        }

    /**
     * Setters for attributes discovered in a dependency. The library's own compiled class is on the
     * consumer's compile classpath, so each setter is a direct typed call: no reflection, no name
     * lookup, and a wrong value type fails at compile time.
     */
    internal fun discoveredSettersSource(
        types: List<DependencyScanner.DiscoveredType>,
        attrIds: Map<String, Int>,
        consts: Map<String, String>,
    ): String =
        buildString {
            appendLine("package com.morpho.generated")
            appendLine()
            appendLine("import com.morpho.core.render.DirectAttributeSetters")
            appendLine()
            appendLine("/** Setters discovered in dependency view libraries. Do not edit. */")
            appendLine("@Suppress(\"unused\")")
            appendLine("public object DiscoveredSetters {")
            appendLine("    @JvmStatic")
            appendLine("    public fun registerAll() {")
            for (type in types) {
                for (attr in type.attributes) {
                    val const = consts[attr.name] ?: continue
                    val setter = attr.setter ?: continue
                    val valueType = valueTypeOf(attr.setterDescriptor ?: "") ?: continue
                    appendLine("        DirectAttributeSetters.${primitiveRegister(valueType)}(MorphoAttrIds.$const) { view, value ->")
                    appendLine("            (view as ${type.className}).$setter(${primitiveCast(valueType)})")
                    appendLine("        }")
                }
            }
            appendLine("    }")
            appendLine("}")
        }

    /**
     * The registration call for a value type: Int, Float and Boolean go to a primitive table so the setter
     * never receives a boxed value; everything else uses the boxed table.
     */
    private fun primitiveRegister(kotlinType: String): String =
        when (kotlinType) {
            "Int" -> "registerInt"
            "Float" -> "registerFloat"
            "Boolean" -> "registerBool"
            else -> "register"
        }

    /** The value expression handed to the setter: a primitive table already carries the primitive, so no cast. */
    private fun primitiveCast(kotlinType: String): String =
        when (kotlinType) {
            "Int", "Float", "Boolean" -> "value"
            else -> "value as $kotlinType"
        }

    /** The Kotlin type a one-argument setter takes, from its JVM descriptor; null when unsupported. */
    private fun valueTypeOf(descriptor: String): String? {
        if (!descriptor.startsWith("(") || descriptor.count { it == ')' } != 1) return null
        val param = descriptor.substringAfter('(').substringBefore(')')
        return when (param) {
            "I" -> "Int"
            "J" -> "Long"
            "F" -> "Float"
            "D" -> "Double"
            "Z" -> "Boolean"
            "Ljava/lang/String;" -> "String"
            "Ljava/lang/CharSequence;" -> "CharSequence"
            else -> null
        }
    }

    fun compiledSettersSource(
        setters: List<DirectSetterInfo>,
        customAttrNames: Set<String>,
        builtins: Map<String, String> = emptyMap()
    ): String {
        return buildString {
            appendLine("package com.morpho.generated")
            appendLine()
            appendLine("import com.morpho.core.render.Attr")
            appendLine("import com.morpho.core.render.DirectAttributeSetters")
            appendLine()
            appendLine("/** Direct setters generated from @MorphoAttr members. Do not edit. */")
            appendLine("@Suppress(\"unused\")")
            appendLine("object CompiledAttributeSetters {")
            appendLine("    @JvmStatic")
            appendLine("    fun registerAll() {")
            for (s in setters) {
                val ref = attrRef(s.attrName, customAttrNames, builtins)
                val call = if (s.isMethod) "${s.targetName}(${primitiveCast(s.propertyType)})" else "${s.targetName} = ${primitiveCast(s.propertyType)}"
                appendLine("        DirectAttributeSetters.${primitiveRegister(s.propertyType)}($ref) { view, value ->")
                appendLine("            (view as ${s.enclosingClass}).$call")
                appendLine("        }")
            }
            appendLine("    }")
            appendLine("}")
        }
    }

    // ── PrecompiledBlueprints ───────────────────────────────────────────────

    /**
     * @param layouts layout name (file name without extension) to parsed tree
     * @param resourcesClass qualified name of the Gradle-plugin generated
     *   MorphoResources class; only imported when a layout uses @style/@color/@string refs
     */
    fun precompiledBlueprintsSource(
        layouts: Map<String, LayoutNode>,
        customAttrNames: Set<String>,
        resourcesClass: String? = null,
        builtins: Map<String, String> = emptyMap()
    ): String {
        for (name in layouts.keys) {
            require(isValidIdentifier(name)) {
                "Layout file name '$name' is not a valid Kotlin identifier; rename the file"
            }
        }
        val usesResources = layouts.values.any { usesResourceRef(it) }
        return buildString {
            appendLine("package com.morpho.generated")
            appendLine()
            appendLine("import android.util.SparseArray")
            appendLine("import com.morpho.core.parser.ActionBinding")
            appendLine("import com.morpho.core.parser.LayoutParamsBlueprint")
            appendLine("import com.morpho.core.parser.Margins")
            appendLine("import com.morpho.core.parser.PackedAttributeArray")
            appendLine("import com.morpho.core.parser.ViewBlueprint")
            appendLine("import com.morpho.core.render.Attr")
            if (usesResources) {
                require(!resourcesClass.isNullOrBlank()) {
                    "Layouts use @style/@color/@string references but no morpho.resourcesClass KSP arg was given"
                }
                appendLine("import $resourcesClass")
                appendLine("import com.morpho.core.resource.ResourcesTypes")
            }
            appendLine()
            appendLine("/** Build-time compiled layout blueprints. Do not edit. */")
            appendLine("@Suppress(\"unused\")")
            appendLine("object PrecompiledBlueprints {")
            // One JVM method holds at most 64 KB of bytecode, so layouts (and large subtrees) are emitted as separate
            // private functions; the static initializer only calls them.
            val helpers = Helpers()
            val layoutCalls = ArrayList<Pair<String, String>>()
            for ((name, node) in layouts) {
                val fn = "layout_${layoutCalls.size}"
                helpers.functions += "    private fun $fn(): ViewBlueprint = ${blueprintExpr(node, customAttrNames, usesResources, builtins, helpers, IntArray(1))}"
                layoutCalls += name to fn
            }
            appendLine("    private val blueprints: Map<String, ViewBlueprint> = run {")
            appendLine("        val m = LinkedHashMap<String, ViewBlueprint>(${layouts.size})")
            for ((name, fn) in layoutCalls) appendLine("        m[${stringLiteral(name)}] = $fn()")
            appendLine("        m")
            appendLine("    }")
            appendLine()
            val tables = layouts.mapValues { bindingTable(it.value) }.filterValues { it.isNotEmpty() }
            appendLine("    private val bindingTables: Map<String, Map<String, List<Array<String>>>> = run {")
            appendLine("        val m = LinkedHashMap<String, Map<String, List<Array<String>>>>()")
            for ((i, e) in tables.entries.withIndex()) {
                helpers.functions += "    private fun table_$i(): Map<String, List<Array<String>>> = ${bindingTableExpr(e.value)}"
                appendLine("        m[${stringLiteral(e.key)}] = table_$i()")
            }
            appendLine("        m")
            appendLine("    }")
            for (fn in helpers.functions) {
                appendLine()
                appendLine(fn)
            }
            appendLine()
            appendLine("    private val dataVariables: Map<String, Map<String, String>> = mapOf(")
            val vars = layouts.mapValues { it.value.dataVariables.orEmpty() }.filterValues { it.isNotEmpty() }
            appendLine(vars.entries.joinToString(",\n") { (name, v) ->
                "        ${stringLiteral(name)} to mapOf(" + v.entries.joinToString(", ") { "${stringLiteral(it.key)} to ${stringLiteral(it.value)}" } + ")"
            })
            appendLine("    )")
            appendLine()
            appendLine("    @JvmStatic")
            appendLine("    fun getBindingTable(name: String): Map<String, List<Array<String>>>? = bindingTables[name]")
            appendLine()
            appendLine("    @JvmStatic")
            appendLine("    fun getDataVariables(name: String): Map<String, String>? = dataVariables[name]")
            appendLine()
            val docNames = layouts.mapNotNull { (k, v) -> v.name?.let { k to it } }
            appendLine("    private val documentNames: Map<String, String> = mapOf(")
            appendLine(docNames.joinToString(",\n") { (k, v) -> "        ${stringLiteral(k)} to ${stringLiteral(v)}" })
            appendLine("    )")
            appendLine()
            appendLine("    @JvmStatic")
            appendLine("    fun getDocumentName(name: String): String? = documentNames[name]")
            appendLine()
            appendLine("    @JvmStatic")
            appendLine("    fun getBlueprint(name: String): ViewBlueprint? = blueprints[name]")
            appendLine()
            appendLine("    @JvmStatic")
            appendLine("    fun getPackedAttrs(name: String): PackedAttributeArray? = blueprints[name]?.packedAttrs")
            appendLine()
            appendLine("    @JvmStatic")
            appendLine("    fun getAllBlueprints(): Map<String, ViewBlueprint> = blueprints")
            appendLine("}")
        }
    }

    private fun usesResourceRef(node: LayoutNode): Boolean {
        if (node.attributes?.values?.any { it is String && (it.startsWith("@style/") || it.startsWith("@color/") || it.startsWith("@string/")) } == true) return true
        return node.children.orEmpty().any { usesResourceRef(it) }
    }

    private val FLATTENABLE = setOf("FrameLayout", "LinearLayout")

    /**
     * Matches BlueprintCompiler.canFlatten: a bare FrameLayout/LinearLayout
     * wrapper with a single child and no data of its own collapses into that
     * child at compile time. Keeping parity here is what makes a precompiled
     * blueprint equal to the parsed one.
     */
    private fun flatten(node: LayoutNode): LayoutNode {
        var n = node
        while (canFlatten(n)) n = n.children!![0]
        return n
    }

    /** Same conditions as BlueprintCompiler.canFlatten: a wrapper that carries any data stays. */
    private fun canFlatten(n: LayoutNode): Boolean =
        n.type in FLATTENABLE && n.children?.size == 1 && n.id == null &&
            n.attributes.isNullOrEmpty() && n.layoutParams.isNullOrEmpty() &&
            n.interactions.isNullOrEmpty() && n.accessibility == null && n.bindings.isNullOrEmpty() &&
            n.focusable == null && n.touchMode == null &&
            (n.persistence == null || n.persistence.equals("transient", ignoreCase = true))

    /**
     * Mirrors BlueprintCompiler.compileWithBindings keying: the node id, else the tree path
     * "root/Type[i]" (the type is the one written in the file, even when a wrapper is flattened
     * away). Entries are [attrName, rawSource, kind]: "a" for an attribute value holding an
     * expression, "b" for the node's top-level "bindings" map. Expressions are parsed at load
     * because expression ids are interned per process.
     */
    internal fun bindingTable(root: LayoutNode): LinkedHashMap<String, MutableList<List<String>>> {
        val out = LinkedHashMap<String, MutableList<List<String>>>()
        fun walk(node: LayoutNode, path: String) {
            val n = flatten(node)
            val entries = ArrayList<List<String>>()
            n.attributes?.forEach { (k, v) ->
                if (v is String && (v.contains("@{") || v.contains("@={"))) entries.add(listOf(k, v, "a"))
            }
            n.bindings?.forEach { (k, v) -> entries.add(listOf(k, v, "b")) }
            if (entries.isNotEmpty()) out.getOrPut(n.id ?: path) { ArrayList() }.addAll(entries)
            n.children?.forEachIndexed { i, child -> walk(child, "$path/${child.type}[$i]") }
        }
        walk(root, "root")
        return out
    }

    private fun bindingTableExpr(table: Map<String, List<List<String>>>): String =
        "mapOf(" + table.entries.joinToString(", ") { (key, entries) ->
            "${stringLiteral(key)} to listOf(" + entries.joinToString(", ") { e ->
                "arrayOf(" + e.joinToString(", ") { stringLiteral(it) } + ")"
            } + ")"
        } + ")"

    /** Extra private functions collected while generating, and the rough cost of the current function body. */
    private class Helpers {
        val functions = ArrayList<String>()
        var next = 0
    }

    private const val FUNCTION_BUDGET = 400

    /** The node's own cost, without its children: one line plus one per attribute, param and interaction. */
    private fun ownWeight(n: LayoutNode): Int =
        1 + (n.attributes?.size ?: 0) + (n.layoutParams?.size ?: 0) + (n.interactions?.size ?: 0)

    private fun weight(n: LayoutNode): Int = ownWeight(n) + n.children.orEmpty().sumOf { weight(it) }

    private fun blueprintExpr(
        node: LayoutNode,
        customAttrNames: Set<String>,
        usesResources: Boolean,
        builtins: Map<String, String> = emptyMap(),
        helpers: Helpers = Helpers(),
        used: IntArray = IntArray(1)
    ): String {
        val node = flatten(node)
        val attrs = node.attributes
        val attrExpr = if (attrs.isNullOrEmpty()) {
            "SparseArray<Any?>(0)"
        } else {
            val entries = attrs.entries.joinToString(" ") { (k, v) ->
                "put(${attrRef(k, customAttrNames, builtins)}, ${valueExpr(v, usesResources)});"
            }
            "SparseArray<Any?>(${attrs.size}).apply { $entries }"
        }
        val interactions = node.interactions.orEmpty()
        val keysExpr = if (interactions.isEmpty()) "intArrayOf()"
        else "intArrayOf(${interactions.keys.joinToString(", ") { attrRef(it, emptySet(), builtins) }})"
        val actionsExpr = if (interactions.isEmpty()) "emptyArray()"
        else "arrayOf(${interactions.values.joinToString(", ") { actionExpr(it) }})"
        used[0] += ownWeight(node)
        val childrenExpr = if (node.children.isNullOrEmpty()) "emptyList()"
        else "listOf(${node.children.joinToString(", ") { child ->
            val w = weight(flatten(child))
            if (used[0] + w > FUNCTION_BUDGET) {
                // Too much for this function: the subtree gets its own, with a fresh budget.
                val fn = "node_${helpers.next++}"
                val body = blueprintExpr(child, customAttrNames, usesResources, builtins, helpers, IntArray(1))
                helpers.functions += "    private fun $fn(): ViewBlueprint = $body"
                "$fn()"
            } else {
                blueprintExpr(child, customAttrNames, usesResources, builtins, helpers, used)
            }
        }})"

        return "ViewBlueprint(" +
            "type = ${stringLiteral(node.type)}, " +
            "id = ${node.id?.let { stringLiteral(it) } ?: "null"}, " +
            "attrs = $attrExpr, " +
            "interactKeys = $keysExpr, " +
            "interactActions = $actionsExpr, " +
            "persistence = ${persistenceExpr(node.persistence)}, " +
            "accessKeys = ${accessKeysExpr(node.accessibility)}, " +
            "accessValues = ${accessValuesExpr(node.accessibility)}, " +
            "layoutParams = ${layoutParamsExpr(node.layoutParams, usesResources)}, " +
            "children = $childrenExpr, " +
            "flags = ${flags(node.attributes, node.interactions, node.focusable)})"
    }

    private fun actionExpr(action: Map<String, Any?>): String {
        val name = (action["action"] as? String).orEmpty()
        val target = action["target"] as? String
        return if (target != null) "ActionBinding(${stringLiteral(name)}, target = ${stringLiteral(target)})"
        else "ActionBinding(${stringLiteral(name)})"
    }

    /**
     * Generated blueprints carry no packedAttrs: PackedAttributeArray lookups
     * return the default for missing keys without falling back to the SparseArray,
     * so a partial packed table would silently change reads (e.g. a boolean not
     * in the pack would read as false). The SparseArray is the complete, correct
     * store; precompilation already removes the JSON parse, which is the win.
     */
    private val CORE_LP_PARAMS = setOf(
        "width", "height", "margin", "marginHorizontal", "marginVertical", "marginLeft", "marginTop",
        "marginRight", "marginBottom", "marginStart", "marginEnd", "weight", "gravity", "layoutGravity", "layout_gravity"
    )

    /** Mirrors BlueprintCompiler.parseLayoutParams exactly: same precedence, same sentinels. */
    private fun layoutParamsExpr(lp: Map<String, Any?>?, usesResources: Boolean): String {
        val w = dim(lp?.get("width"))
        val h = dim(lp?.get("height"))
        val weight = (lp?.get("weight") as? Number)?.toFloat() ?: 0f
        val margin = num(lp?.get("margin")) ?: 0
        val horizontal = num(lp?.get("marginHorizontal")) ?: margin
        val vertical = num(lp?.get("marginVertical")) ?: margin
        val ml = num(lp?.get("marginLeft")) ?: horizontal
        val mt = num(lp?.get("marginTop")) ?: vertical
        val mr = num(lp?.get("marginRight")) ?: horizontal
        val mb = num(lp?.get("marginBottom")) ?: vertical
        val ms = num(lp?.get("marginStart")) ?: Int.MIN_VALUE
        val me = num(lp?.get("marginEnd")) ?: Int.MIN_VALUE
        val marginsExpr =
            if (ml == 0 && mt == 0 && mr == 0 && mb == 0 && ms == Int.MIN_VALUE && me == Int.MIN_VALUE) "Margins.ZERO"
            else "Margins($ml, $mt, $mr, $mb, $ms, $me)"
        val gravityValue = lp?.get("layoutGravity") ?: lp?.get("layout_gravity") ?: lp?.get("gravity")
        val gravityExpr = when (gravityValue) {
            null -> "-1"
            is Number -> gravityValue.toInt().toString()
            else -> "com.morpho.core.parser.PrecompiledSupport.gravity(${stringLiteral(gravityValue.toString())})"
        }
        val extras = lp.orEmpty().filterKeys { it !in CORE_LP_PARAMS }.filterValues { it != null }
        val extrasExpr = if (extras.isEmpty()) "null"
        else "mapOf(${extras.entries.joinToString(", ") { (k, v) -> "${stringLiteral(k)} to ${valueExpr(v, usesResources)}" }})"
        return "LayoutParamsBlueprint(width = $w, height = $h, margins = $marginsExpr, weight = ${weight}f, gravity = $gravityExpr, extras = $extrasExpr)"
    }

    private fun persistenceExpr(p: String?): String {
        if (p == null) return "com.morpho.core.lifecycle.PersistenceMode.TRANSIENT"
        val mode = when (p.uppercase()) {
            "PERSISTENT", "TRANSIENT" -> p.uppercase()
            else -> throw IllegalArgumentException("Unknown persistence mode '$p' (expected persistent or transient)")
        }
        return "com.morpho.core.lifecycle.PersistenceMode.$mode"
    }

    // Mirrors BlueprintCompiler.compileAccessibility: content description and the five nextFocus targets.
    private val ACCESS_KEYS = listOf(
        "contentDescription" to "Attr.CONTENT_DESCRIPTION",
        "nextFocusDown" to "Attr.NEXT_FOCUS_DOWN",
        "nextFocusUp" to "Attr.NEXT_FOCUS_UP",
        "nextFocusLeft" to "Attr.NEXT_FOCUS_LEFT",
        "nextFocusRight" to "Attr.NEXT_FOCUS_RIGHT",
        "nextFocusForward" to "Attr.NEXT_FOCUS_FORWARD"
    )

    private fun accessPresent(acc: Map<String, Any?>?) = ACCESS_KEYS.filter { acc?.get(it.first) is String }

    private fun accessKeysExpr(acc: Map<String, Any?>?): String {
        val p = accessPresent(acc)
        return if (p.isEmpty()) "intArrayOf()" else "intArrayOf(${p.joinToString(", ") { it.second }})"
    }

    private fun accessValuesExpr(acc: Map<String, Any?>?): String {
        val p = accessPresent(acc)
        return if (p.isEmpty()) "emptyArray()" else "arrayOf(${p.joinToString(", ") { stringLiteral(acc!![it.first] as String) }})"
    }

    private fun num(v: Any?): Int? = (v as? Number)?.toInt()

    private fun dim(v: Any?): String = when (v) {
        "match_parent" -> "-1"
        "wrap_content" -> "-2"
        is Number -> v.toInt().toString()
        is String -> "com.morpho.core.parser.PrecompiledSupport.dimensionPx(${stringLiteral(v)})"
        else -> "-2"
    }

    private fun flags(attrs: Map<String, Any?>?, interactions: Map<String, Map<String, Any?>>?, focusable: Boolean?): Int {
        var flags = 0
        // Runtime BlueprintCompiler reads the top-level focusable key only.
        if (focusable == true) flags = flags or 1
        // Matches BlueprintCompiler: any interaction makes the node clickable.
        if (!interactions.isNullOrEmpty()) flags = flags or 2
        else if (attrs?.get("clickable") == true) flags = flags or 2
        val visibility = when (attrs?.get("visibility")) {
            "invisible" -> 1
            "gone" -> 2
            else -> 0
        }
        return flags or (visibility shl 2)
    }

    private fun valueExpr(v: Any?, usesResources: Boolean): String = when (v) {
        null -> "null"
        is String -> {
            if (usesResources && v.startsWith("@style/")) {
                "MorphoResources.getResId(ResourcesTypes.STYLE, ${stringLiteral(v.removePrefix("@style/"))})"
            } else if (usesResources && v.startsWith("@color/")) {
                "MorphoResources.getResId(ResourcesTypes.COLOR, ${stringLiteral(v.removePrefix("@color/"))})"
            } else if (usesResources && v.startsWith("@string/")) {
                "MorphoResources.getResId(ResourcesTypes.STRING, ${stringLiteral(v.removePrefix("@string/"))})"
            } else stringLiteral(v)
        }
        is Boolean -> v.toString()
        is Int -> v.toString()
        is Long -> "${v}L"
        is Float -> "${v}f"
        // The runtime scanner turns every non-integral JSON number into a Float, so a double is
        // written as a float literal; one too large for a float is the infinity the scanner makes of
        // it, because a literal out of range would not compile.
        is Double ->
            when {
                v.toFloat().isInfinite() && v > 0 -> "java.lang.Float.POSITIVE_INFINITY"
                v.toFloat().isInfinite() -> "java.lang.Float.NEGATIVE_INFINITY"
                else -> "${v}f"
            }
        else -> "null"
    }
}
