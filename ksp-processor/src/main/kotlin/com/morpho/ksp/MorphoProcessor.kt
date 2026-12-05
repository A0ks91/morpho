package com.morpho.ksp

import com.google.devtools.ksp.processing.CodeGenerator
import com.google.devtools.ksp.processing.Dependencies
import com.google.devtools.ksp.processing.KSPLogger
import com.google.devtools.ksp.processing.Resolver
import com.google.devtools.ksp.processing.SymbolProcessor
import com.google.devtools.ksp.processing.SymbolProcessorEnvironment
import com.google.devtools.ksp.processing.SymbolProcessorProvider
import com.google.devtools.ksp.symbol.KSAnnotated
import com.google.devtools.ksp.symbol.KSClassDeclaration
import com.google.devtools.ksp.symbol.KSDeclaration
import com.google.devtools.ksp.symbol.KSFile
import com.google.devtools.ksp.symbol.KSFunctionDeclaration
import com.google.devtools.ksp.symbol.KSPropertyDeclaration
import com.squareup.moshi.JsonReader
import okio.Buffer
import java.io.File

/**
 * Discovers @MorphoView adapters and @MorphoAttr members and compiles JSON
 * asset layouts into [com.morpho.generated] sources. All source generation
 * lives in [MorphoCodegen]; this class is only the KSP shell.
 *
 * KSP args:
 * - morpho.assetsDir: absolute path of the JSON layouts directory
 * - morpho.resourcesClass: qualified name of the generated MorphoResources
 *   class (only needed when layouts use @style/@color/@string references)
 */
class MorphoProcessor(
    private val codeGenerator: CodeGenerator,
    private val logger: KSPLogger,
    private val options: Map<String, String>
) : SymbolProcessor {

    private val adapters = LinkedHashSet<MorphoCodegen.AdapterInfo>()
    private val directSetters = LinkedHashSet<MorphoCodegen.DirectSetterInfo>()
    private val customAttrNames = mutableSetOf<String>()
    private val originatingFiles = mutableListOf<KSFile>()

    /**
     * Collects annotated symbols on every round (classes another processor generates only
     * appear in later rounds) and writes everything once, in [finish], after the last round.
     */
    override fun process(resolver: Resolver): List<KSAnnotated> {

        resolver.getSymbolsWithAnnotation("com.morpho.annot.MorphoView")
            .filterIsInstance<KSClassDeclaration>()
            .forEach { cls ->
                val simpleName = cls.simpleName.asString()
                val qName = cls.qualifiedName?.asString() ?: return@forEach
                cls.containingFile?.let { originatingFiles.add(it) }
                val ann = cls.annotations.firstOrNull { it.shortName.asString() == "MorphoView" } ?: return@forEach
                var type = simpleName.removeSuffix("Adapter")
                var priority = 0
                ann.arguments.forEach { arg ->
                    when (arg.name?.asString()) {
                        "type" -> type = (arg.value as? String) ?: type
                        "priority" -> priority = (arg.value as? Int) ?: 0
                        "attrs" -> {
                            @Suppress("UNCHECKED_CAST")
                            (arg.value as? List<String>)?.let { customAttrNames.addAll(it) }
                        }
                    }
                }
                adapters.add(MorphoCodegen.AdapterInfo(qName, type, priority))
            }

        resolver.getSymbolsWithAnnotation("com.morpho.annot.MorphoAttr")
            .forEach { sym ->
                (sym as? KSDeclaration)?.containingFile?.let { originatingFiles.add(it) }
                val ann = sym.annotations.firstOrNull { it.shortName.asString() == "MorphoAttr" } ?: return@forEach
                val name = ann.arguments.firstOrNull { it.name?.asString() == "value" || it.name == null }
                    ?.value as? String ?: return@forEach
                customAttrNames.add(name)

                val enclosingClass = (sym as? KSDeclaration)?.parentDeclaration as? KSClassDeclaration
                    ?: return@forEach
                val qName = enclosingClass.qualifiedName?.asString() ?: return@forEach
                when (sym) {
                    is KSPropertyDeclaration -> {
                        if (sym.setter == null) return@forEach
                        val propType = sym.type.resolve().declaration.simpleName.asString()
                        directSetters.add(
                            MorphoCodegen.DirectSetterInfo(
                                attrName = name,
                                enclosingClass = qName,
                                isMethod = false,
                                targetName = sym.simpleName.asString(),
                                propertyType = propType.removeSuffix("?")
                            )
                        )
                    }
                    is KSFunctionDeclaration -> {
                        val params = sym.parameters
                        if (params.isEmpty()) return@forEach
                        val paramType = params.first().type.resolve().declaration.simpleName.asString()
                        directSetters.add(
                            MorphoCodegen.DirectSetterInfo(
                                attrName = name,
                                enclosingClass = qName,
                                isMethod = true,
                                targetName = sym.simpleName.asString(),
                                propertyType = paramType.removeSuffix("?")
                            )
                        )
                    }
                }
            }

        return emptyList()
    }

    override fun finish() {
        generateAll()
    }

    private fun generateAll() {
        val layouts = findLayouts()
        val builtins = builtinMap()
        // Names that match a built-in attribute (e.g. a custom view declaring
        // @MorphoAttr("elevation")) must resolve to the Attr constant, not to a
        // new runtime custom id: Attr.fromString resolves built-ins first, so a
        // custom registration for the same name would never be looked up.
        customAttrNames.removeAll(builtins.keys)
        // Discovered before the catalogs are extended, so a dependency view gets its ids the same
        // way a first-party one does. Manual declarations win: a name the module declares itself is
        // never taken from a dependency.
        val discovered = loadDiscovered()
        val attrIds = loadAttrIds(discovered.flatMap { type -> type.attributes.map { it.name } })
        MorphoCodegen.customAttrConsts = MorphoCodegen.attrConstNames(attrIds)
        val viewTypeIds = loadViewTypeIds(discovered.map { it.type })
        val deps = Dependencies(
            aggregating = true,
            *originatingFiles.distinct().toTypedArray()
        )

        write(deps, "CompiledAdapters", MorphoCodegen.compiledAdaptersSource(adapters.toList()))
        write(deps, "MorphoAttrIds", MorphoCodegen.attrIdsSource(attrIds))
        write(deps, "MorphoViewTypeIds", MorphoCodegen.viewTypeIdsSource(viewTypeIds))
        if (discovered.isNotEmpty()) {
            write(
                deps,
                "DiscoveredSetters",
                MorphoCodegen.discoveredSettersSource(discovered, attrIds, MorphoCodegen.attrConstNames(attrIds)),
            )
        }
        write(deps, "CompiledAttributeSetters", MorphoCodegen.compiledSettersSource(directSetters.toList(), customAttrNames, builtins))
        if (layouts.isNotEmpty()) {
            try {
                write(
                    deps, "PrecompiledBlueprints",
                    MorphoCodegen.precompiledBlueprintsSource(
                        layouts,
                        customAttrNames,
                        options["morpho.resourcesClass"],
                        builtins
                    )
                )
            } catch (e: IllegalArgumentException) {
                logger.error("PrecompiledBlueprints not generated: ${e.message}")
            }
        }
    }

    /**
     * Reads the built-in attribute mapping (JSON name to Attr constant name)
     * from the runtime Attr source, the single source of truth, passed via the
     * morpho.attrSource KSP arg. The mapping is NOT derivable from the
     * constant names alone ("refreshing" maps to SWIPE_REFRESHING), so it is
     * parsed from Attr's nameMap pairs directly; nothing is duplicated in the
     * processor. If the file cannot be read the map is empty and attribute
     * references fall back to name derivation, with a warning.
     */
    private fun builtinMap(): Map<String, String> {
        val path = options["morpho.attrSource"]
        val file = path?.let { File(it) }
        if (file == null || !file.isFile) {
            logger.warn("morpho.attrSource not set or missing ($path); attribute references fall back to name derivation")
            return emptyMap()
        }
        val text = file.readText()
        val map = LinkedHashMap<String, String>()
        val namePair = Regex("""(\w+)\s+to\s+"([^"]+)"""")
        for (match in namePair.findAll(text)) {
            map[match.groupValues[2]] = match.groupValues[1]
        }
        val idOwner = mutableMapOf<Int, String>()
        val constDecl = Regex("""const val (\w+)\s*:\s*Int\s*=\s*(-?\d+)""")
        for (match in constDecl.findAll(text)) {
            val constName = match.groupValues[1]
            val id = match.groupValues[2].toInt()
            idOwner.put(id, constName)?.let {
                logger.warn("Duplicate attribute id $id in Attr: $it and $constName")
            }
        }
        logger.info("Morpho KSP: ${map.size} built-in attributes read from ${file.name}")
        return map
    }

    /**
     * Reads the committed custom-attribute catalog, extends it with any name the project declares
     * that it does not hold yet, and writes it back so the new ids are committed. Existing names
     * keep their ids: the catalog only ever appends, which is what lets a payload built against an
     * older catalog decode against a newer one.
     */
    private fun loadAttrIds(discoveredNames: List<String> = emptyList()): Map<String, Int> {
        val file = options["morpho.attrIdsFile"]?.let { File(it) } ?: return emptyMap()
        val map = if (file.isFile) AttrIdMap.parse(file.readText()) else AttrIdMap.parse("")
        for (error in map.errors) logger.error("attribute id catalog ${file.name}: $error")
        val names = LinkedHashSet(customAttrNames).apply { addAll(discoveredNames) }
        if (map.extend(names)) {
            file.writeText(map.serialize())
            logger.warn("attribute id catalog ${file.name}: new ids assigned, commit the file")
        }
        map.fullBandError?.let { logger.error("attribute id catalog ${file.name}: $it") }
        return map.entries
    }

    /**
     * Reads the committed view-type catalog and extends it with every adapter type this project
     * declares. Type ids travel in the binary format, so they follow the same rule as attribute
     * ids: assigned once, never reassigned.
     */
    private fun loadViewTypeIds(discoveredTypes: List<String> = emptyList()): Map<String, Int> {
        val file = options["morpho.viewTypeIdsFile"]?.let { File(it) } ?: return emptyMap()
        val map = if (file.isFile) ViewTypeIdMap.parse(file.readText()) else ViewTypeIdMap.parse("")
        for (error in map.errors) logger.error("view type id catalog ${file.name}: $error")
        val names = LinkedHashSet(adapters.map { it.type }).apply { addAll(discoveredTypes) }
        if (map.extend(names.distinct().sorted())) {
            file.writeText(map.serialize())
            logger.warn("view type id catalog ${file.name}: new ids assigned, commit the file")
        }
        map.fullBandError?.let { logger.error("view type id catalog ${file.name}: $it") }
        return map.entries
    }

    /**
     * Scans the dependency artifacts the build points at for Morpho annotations. Cached per
     * artifact, so an incremental build re-reads only what changed.
     */
    private fun loadDiscovered(): List<DependencyScanner.DiscoveredType> {
        val paths = options["morpho.dependencyScan"].orEmpty()
        if (paths.isBlank()) return emptyList()
        val artifacts = paths.split(File.pathSeparator, ";", ",").map { File(it.trim()) }.filter { it.exists() }
        if (artifacts.isEmpty()) return emptyList()
        val cache = options["morpho.discoveryCache"]?.let { File(it) }
        val types = DependencyScanner.scan(artifacts, cache)
        // A discovered name that the module also declares itself stays the module's: manual wins.
        return types.filter { it.type !in adapters.map { a -> a.type } }
    }

    private fun write(deps: Dependencies, name: String, source: String) {
        codeGenerator.createNewFile(deps, "com.morpho.generated", name)
            .use { it.write(source.toByteArray(Charsets.UTF_8)) }
    }

    private fun findLayouts(): Map<String, MorphoCodegen.LayoutNode> {
        val dir = options["morpho.assetsDir"]?.let { File(it) }
            ?: File(options["projectDir"] ?: ".", options["assetsDir"] ?: "src/main/assets/layouts")
        if (!dir.isDirectory) return emptyMap()
        val result = LinkedHashMap<String, MorphoCodegen.LayoutNode>()
        for ((name, file) in layoutFiles(dir) { logger.error(it) }) {
            try {
                parseLayout(file)?.let {
                    result[name] = it
                    fixedSizeErrors(name, it).forEach { message -> logger.warn(message) }
                }
            } catch (e: Exception) {
                logger.error("Failed to parse layout ${file.name}: ${e.message}")
            }
        }
        return result
    }

    companion object {
        /**
         * `hasFixedSize` is RecyclerView's own optimization - "RecyclerView can avoid invalidating the whole layout when
         * its adapter contents change" (RecyclerView.java, setHasFixedSize) - and Compose has no switch for it: a lazy
         * list's size already comes from its modifiers and constraints, never from its items. Accepting the attribute
         * would mean dropping it silently, so it is reported at build time with the attribute, the node and the layout
     * file named. A warning rather than an error because the View path still applies the flag to a real RecyclerView:
     * failing the build would break a layout that renders correctly on the platform.
         */
        internal fun fixedSizeErrors(
            name: String,
            node: MorphoCodegen.LayoutNode,
        ): List<String> {
            val out = ArrayList<String>()
            fun walk(n: MorphoCodegen.LayoutNode) {
                if (n.attributes?.containsKey("hasFixedSize") == true) {
                    out +=
                        "Layout \"$name\" sets hasFixedSize on <${n.type}>: Compose has no equivalent of RecyclerView's " +
                            "fixed-size layout-invalidation hint, so the attribute would be accepted and ignored. Remove it."
                }
                n.children?.forEach { walk(it) }
            }
            walk(node)
            return out
        }

        /**
         * Every `*.json` layout under [dir], at any depth, as blueprint name to file, in path order so a
         * build is deterministic. A layout's blueprint name is its file name without the extension, so two
         * files with the same base name in different folders cannot both compile; the first keeps the name
         * and the later one is reported instead of silently replacing it.
         */
        internal fun layoutFiles(
            dir: File,
            onDuplicate: (String) -> Unit,
        ): List<Pair<String, File>> {
            val seen = HashMap<String, File>()
            val out = ArrayList<Pair<String, File>>()
            for (file in dir.walkTopDown().filter { it.isFile && it.extension == "json" }.sortedBy { it.path }) {
                val name = file.nameWithoutExtension
                val first = seen.putIfAbsent(name, file)
                if (first != null) {
                    onDuplicate("Two layouts both compile to the blueprint \"$name\": ${first.path} was kept, ${file.path} was skipped")
                    continue
                }
                out += name to file
            }
            return out
        }

        internal fun parseLayoutForTest(file: File): MorphoCodegen.LayoutNode? = parseLayout(file)

        private fun parseLayout(file: File): MorphoCodegen.LayoutNode? {
            val reader = JsonReader.of(Buffer().write(file.readBytes()))
            reader.isLenient = true
            var root: MorphoCodegen.LayoutNode? = null
            var variables: Map<String, String>? = null
            var name: String? = null
            reader.beginObject()
            while (reader.hasNext()) {
                when (reader.nextName()) {
                    "root" -> root = readNode(reader)
                    "name" -> name = reader.nextString()
                    "data" -> {
                        val data = readMap(reader)
                        @Suppress("UNCHECKED_CAST")
                        val v = data["variables"] as? Map<String, Any?>
                        variables = v?.mapValues { it.value?.toString() ?: "" }
                    }
                    else -> reader.skipValue()
                }
            }
            reader.endObject()
            var out = if (variables.isNullOrEmpty()) root else root?.copy(dataVariables = variables)
            if (name != null) out = out?.copy(name = name)
            return out
        }

        private fun readNode(reader: JsonReader): MorphoCodegen.LayoutNode {
            var type = ""
            var id: String? = null
            var attributes: Map<String, Any?>? = null
            var layoutParams: Map<String, Any?>? = null
            var children: List<MorphoCodegen.LayoutNode>? = null
            var interactions: Map<String, Map<String, Any?>>? = null
            var persistence: String? = null
            var focusable: Boolean? = null
            var accessibility: Map<String, Any?>? = null
            var bindings: Map<String, String>? = null
            var touchMode: String? = null

            reader.beginObject()
            while (reader.hasNext()) {
                when (reader.nextName()) {
                    "type" -> type = reader.nextString()
                    "id" -> id = if (reader.peek() == JsonReader.Token.NULL) reader.nextNull<String?>() else reader.nextString()
                    "persistence" -> persistence = reader.nextString()
                    "focusable" -> focusable = reader.nextBoolean()
                    "touchMode" -> touchMode = reader.nextString()
                    "accessibility" -> accessibility = readMap(reader)
                    "bindings" -> bindings = readMap(reader).mapValues { it.value?.toString() ?: "" }
                    "attributes" -> attributes = readMap(reader)
                    "layoutParams" -> layoutParams = readMap(reader)
                    "children" -> {
                        val list = mutableListOf<MorphoCodegen.LayoutNode>()
                        reader.beginArray()
                        while (reader.hasNext()) list.add(readNode(reader))
                        reader.endArray()
                        children = list
                    }
                    "interaction" -> {
                        val map = LinkedHashMap<String, Map<String, Any?>>()
                        reader.beginObject()
                        while (reader.hasNext()) map[reader.nextName()] = readMap(reader)
                        reader.endObject()
                        interactions = map
                    }
                    else -> reader.skipValue()
                }
            }
            reader.endObject()
            return MorphoCodegen.LayoutNode(type, id, attributes, layoutParams, children, interactions, persistence, focusable, accessibility, bindings, touchMode)
        }

        private fun readMap(reader: JsonReader): Map<String, Any?> {
            val map = LinkedHashMap<String, Any?>()
            reader.beginObject()
            while (reader.hasNext()) map[reader.nextName()] = readAny(reader)
            reader.endObject()
            return map
        }

        private fun readAny(reader: JsonReader): Any? = when (reader.peek()) {
            JsonReader.Token.STRING -> reader.nextString()
            JsonReader.Token.NUMBER -> {
                val s = reader.nextString()
                s.toIntOrNull() ?: s.toLongOrNull() ?: s.toDoubleOrNull() ?: s
            }
            JsonReader.Token.BOOLEAN -> reader.nextBoolean()
            JsonReader.Token.NULL -> reader.nextNull<Any?>()
            JsonReader.Token.BEGIN_ARRAY -> {
                val list = mutableListOf<Any?>()
                reader.beginArray()
                while (reader.hasNext()) list.add(readAny(reader))
                reader.endArray()
                list
            }
            JsonReader.Token.BEGIN_OBJECT -> readMap(reader)
            else -> {
                reader.skipValue()
                null
            }
        }
    }
}

class MorphoProcessorProvider : SymbolProcessorProvider {
    override fun create(environment: SymbolProcessorEnvironment): SymbolProcessor =
        MorphoProcessor(environment.codeGenerator, environment.logger, environment.options)
}
