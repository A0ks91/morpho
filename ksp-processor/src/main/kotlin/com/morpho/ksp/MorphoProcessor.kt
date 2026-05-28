package com.morpho.ksp

import com.google.devtools.ksp.processing.*
import com.google.devtools.ksp.symbol.KSClassDeclaration
import com.google.devtools.ksp.symbol.KSDeclaration
import com.google.devtools.ksp.symbol.KSFunctionDeclaration
import com.google.devtools.ksp.symbol.KSPropertyDeclaration
import com.google.devtools.ksp.symbol.KSAnnotated
import com.squareup.moshi.JsonReader
import okio.Buffer
import java.io.File

class MorphoProcessor(
    private val codeGenerator: CodeGenerator,
    private val logger: KSPLogger,
    private val options: Map<String, String>
) : SymbolProcessor {

    private data class AdapterInfo(val className: String, val type: String, val priority: Int)
    private data class AttrInfo(val name: String, val type: String, val adapterType: String)
    private data class DirectSetterInfo(
        val attrName: String,
        val enclosingClass: String,
        val isMethod: Boolean,
        val targetName: String,
        val propertyType: String
    )
    private data class KspLayoutNode(
        val type: String, val id: String?, val attributes: Map<String, Any>?,
        val layoutParams: Map<String, Any>?, val children: List<KspLayoutNode>?,
        val interactions: Map<String, Map<String, Any>>? = null
    )

    private val adapters = mutableListOf<AdapterInfo>()
    private val customAttrs = mutableListOf<AttrInfo>()
    private val directSetters = mutableListOf<DirectSetterInfo>()
    private val customIds = mutableMapOf<String, Int>()
    private var processed = false

    companion object {
        private val builtinConstMap: Map<String, String> = mapOf(
            "visibility" to "Attr.VISIBILITY",
            "alpha" to "Attr.ALPHA",
            "background" to "Attr.BACKGROUND",
            "padding" to "Attr.PADDING",
            "paddingLeft" to "Attr.PADDING_LEFT",
            "paddingTop" to "Attr.PADDING_TOP",
            "paddingRight" to "Attr.PADDING_RIGHT",
            "paddingBottom" to "Attr.PADDING_BOTTOM",
            "enabled" to "Attr.ENABLED",
            "clickable" to "Attr.CLICKABLE",
            "text" to "Attr.TEXT",
            "textSize" to "Attr.TEXT_SIZE",
            "textColor" to "Attr.TEXT_COLOR",
            "textAllCaps" to "Attr.TEXT_ALL_CAPS",
            "hint" to "Attr.HINT",
            "scaleType" to "Attr.SCALE_TYPE",
            "src" to "Attr.SRC",
            "orientation" to "Attr.ORIENTATION",
            "gravity" to "Attr.GRAVITY",
            "onClick" to "Attr.ON_CLICK",
            "onLongClick" to "Attr.ON_LONG_CLICK",
            "onFocusChange" to "Attr.ON_FOCUS_CHANGE",
            "onTextChanged" to "Attr.ON_TEXT_CHANGED",
            "contentDescription" to "Attr.CONTENT_DESCRIPTION",
            "nextFocusDown" to "Attr.NEXT_FOCUS_DOWN",
            "nextFocusUp" to "Attr.NEXT_FOCUS_UP",
            "translationX" to "Attr.TRANSLATION_X",
            "translationY" to "Attr.TRANSLATION_Y",
            "translationZ" to "Attr.TRANSLATION_Z",
            "scaleX" to "Attr.SCALE_X",
            "scaleY" to "Attr.SCALE_Y",
            "rotation" to "Attr.ROTATION",
            "rotationX" to "Attr.ROTATION_X",
            "rotationY" to "Attr.ROTATION_Y"
        )
    }

    private fun customConstName(name: String): String =
        name.replace(Regex("([a-z])([A-Z])")) { "${it.groupValues[1]}_${it.groupValues[2]}" }.uppercase()

    private fun attrConstRef(name: String): String =
        builtinConstMap[name] ?: "CompiledAttrs.${customConstName(name)}"

    override fun process(resolver: Resolver): List<KSAnnotated> {
        if (processed) return emptyList()

        resolver.getSymbolsWithAnnotation("com.morpho.annot.MorphoView")
            .filterIsInstance<KSClassDeclaration>()
            .forEach { cls ->
                val simpleName = cls.simpleName.asString()
                val qName = cls.qualifiedName?.asString() ?: return@forEach
                cls.annotations.forEach { ann ->
                    if (ann.shortName.asString() == "MorphoView") {
                        var type = simpleName.removeSuffix("Adapter")
                        var priority = 0
                        val attrNames = mutableListOf<String>()
                        ann.arguments.forEach { arg ->
                            when (arg.name?.asString()) {
                                "type" -> type = (arg.value as? String) ?: type
                                "priority" -> priority = (arg.value as? Int) ?: 0
                                "attrs" -> {
                                    @Suppress("UNCHECKED_CAST")
                                    (arg.value as? List<String>)?.let { attrNames.addAll(it) }
                                }
                            }
                        }
                        adapters.add(AdapterInfo(qName, type, priority))
                        attrNames.forEach { name ->
                            customAttrs.add(AttrInfo(name, "String", type))
                        }
                    }
                }
            }

        resolver.getSymbolsWithAnnotation("com.morpho.annot.MorphoAttr")
            .forEach { sym ->
                val ann = sym.annotations.firstOrNull { it.shortName.asString() == "MorphoAttr" } ?: return@forEach
                val name = ann.arguments.firstOrNull { it.name?.asString() == "value" || it.name == null }?.value as? String ?: return@forEach
                var attrType = "String"
                ann.arguments.firstOrNull { it.name?.asString() == "type" }?.let {
                    attrType = when (it.value?.toString()) {
                        "STRING" -> "String"
                        "INT" -> "Int"
                        "FLOAT" -> "Float"
                        "COLOR" -> "Int"
                        "DIMENSION" -> "Int"
                        "BOOLEAN" -> "Boolean"
                        else -> "String"
                    }
                }
                customAttrs.add(AttrInfo(name, attrType, "*"))

                val enclosingClass = (sym as? KSDeclaration)?.parentDeclaration as? KSClassDeclaration
                if (enclosingClass != null) {
                    val qName = enclosingClass.qualifiedName?.asString() ?: return@forEach
                    when (sym) {
                        is KSPropertyDeclaration -> {
                            if (sym.setter == null) return@forEach
                            val propType = sym.type.resolve().declaration.simpleName.asString()
                            directSetters.add(DirectSetterInfo(
                                attrName = name,
                                enclosingClass = qName,
                                isMethod = false,
                                targetName = sym.simpleName.asString(),
                                propertyType = propType.removeSuffix("?")
                            ))
                        }
                        is KSFunctionDeclaration -> {
                            val params = sym.parameters.filter { it.name?.asString() != "this" }
                            if (params.isEmpty()) return@forEach
                            val paramType = params.first().type.resolve().declaration.simpleName.asString()
                            directSetters.add(DirectSetterInfo(
                                attrName = name,
                                enclosingClass = qName,
                                isMethod = true,
                                targetName = sym.simpleName.asString(),
                                propertyType = paramType.removeSuffix("?")
                            ))
                        }
                    }
                }
            }

        generateAll()
        processed = true
        return emptyList()
    }

    private fun generateAll() {
        val assetsDir = options["assetsDir"] ?: "src/main/assets/layouts"
        val projectDir = options["projectDir"] ?: "."

        var nextCustomId = 1000
        customIds.clear()
        for (attr in customAttrs.sortedBy { it.name }) {
            if (!customIds.containsKey(attr.name)) {
                customIds[attr.name] = nextCustomId++
            }
        }

        val assetsPath = File(projectDir, assetsDir)
        val layouts = findLayouts(assetsPath)

        generateCompiledAttrs()
        generateCompiledAdapters()
        generateCompiledSetters()
        generatePrecompiledBlueprints(layouts)
    }

    // ── Layout parsing (same as before, enhanced with interactions) ─────────
    private fun findLayouts(assetsDir: File): Map<String, KspLayoutNode> {
        val result = mutableMapOf<String, KspLayoutNode>()
        if (!assetsDir.exists() || !assetsDir.isDirectory) return result
        assetsDir.listFiles { _, name -> name.endsWith(".json") }?.forEach { file ->
            try {
                val reader = JsonReader.of(Buffer().write(file.readText().toByteArray(Charsets.UTF_8)))
                reader.beginObject()
                var root: KspLayoutNode? = null
                while (reader.hasNext()) {
                    if (reader.nextName() == "root") {
                        root = readNode(reader)
                    } else { reader.skipValue() }
                }
                reader.endObject()
                if (root != null) result[file.nameWithoutExtension] = root
            } catch (e: Exception) {
                logger.error("Failed to parse layout ${file.name}: ${e.message}")
            }
        }
        return result
    }

    private fun readNode(reader: JsonReader): KspLayoutNode {
        var type = ""; var id: String? = null
        var attributes: Map<String, Any>? = null
        var layoutParams: Map<String, Any>? = null
        var children: List<KspLayoutNode>? = null
        var interactions: Map<String, Map<String, Any>>? = null

        reader.beginObject()
        while (reader.hasNext()) {
            when (reader.nextName()) {
                "type" -> type = reader.nextString()
                "id" -> id = reader.nextString()
                "attributes" -> attributes = readAnyMap(reader)
                "layoutParams" -> layoutParams = readAnyMap(reader)
                "children" -> {
                    children = mutableListOf()
                    reader.beginArray()
                    while (reader.hasNext()) children.add(readNode(reader))
                    reader.endArray()
                }
                "interaction" -> interactions = readInteractionMap(reader)
                else -> reader.skipValue()
            }
        }
        reader.endObject()
        return KspLayoutNode(type, id, attributes, layoutParams, children, interactions)
    }

    private fun readAnyMap(reader: JsonReader): Map<String, Any> {
        val map = mutableMapOf<String, Any>()
        reader.beginObject()
        while (reader.hasNext()) {
            val key = reader.nextName()
            map[key] = readAny(reader)
        }
        reader.endObject()
        return map
    }

    private fun readInteractionMap(reader: JsonReader): Map<String, Map<String, Any>> {
        val map = mutableMapOf<String, Map<String, Any>>()
        reader.beginObject()
        while (reader.hasNext()) {
            val key = reader.nextName()
            val inner = mutableMapOf<String, Any>()
            reader.beginObject()
            while (reader.hasNext()) inner[reader.nextName()] = readAny(reader)
            reader.endObject()
            map[key] = inner
        }
        reader.endObject()
        return map
    }

    private fun readAny(reader: JsonReader): Any = when (reader.peek()) {
        JsonReader.Token.STRING -> reader.nextString()
        JsonReader.Token.NUMBER -> {
            val s = reader.nextString()
            s.toIntOrNull() ?: s.toDoubleOrNull() ?: s
        }
        JsonReader.Token.BOOLEAN -> reader.nextBoolean()
        JsonReader.Token.NULL -> { reader.nextNull<Any>(); Any() }
        JsonReader.Token.BEGIN_ARRAY -> {
            val list = mutableListOf<Any>()
            reader.beginArray()
            while (reader.hasNext()) list.add(readAny(reader))
            reader.endArray(); list
        }
        JsonReader.Token.BEGIN_OBJECT -> readAnyMap(reader)
        else -> { reader.skipValue(); Any() }
    }

    // ── 1. CompiledAttrs: full fromString()/nameFor() when-table ────────────
    private val builtinAttrs = listOf(
        "visibility" to 1, "alpha" to 2, "background" to 3,
        "padding" to 4, "paddingLeft" to 5, "paddingTop" to 6,
        "paddingRight" to 7, "paddingBottom" to 8, "enabled" to 9, "clickable" to 10,
        "text" to 100, "textSize" to 101, "textColor" to 102,
        "textAllCaps" to 103, "hint" to 104,
        "scaleType" to 200, "src" to 201,
        "orientation" to 300, "gravity" to 301,
        "onClick" to 400, "onLongClick" to 401, "onFocusChange" to 402, "onTextChanged" to 403,
        "contentDescription" to 500, "nextFocusDown" to 501, "nextFocusUp" to 502,
        "translationX" to 600, "translationY" to 601, "translationZ" to 602,
        "scaleX" to 603, "scaleY" to 604, "rotation" to 605,
        "rotationX" to 606, "rotationY" to 607
    )

    private fun generateCompiledAttrs() {
        val allAttrs = builtinAttrs.toMutableList()
        allAttrs.addAll(customIds.map { it.key to it.value })

        val code = buildString {
            appendLine("package com.morpho.generated")
            appendLine()
            appendLine("// Compiled attribute resolution — generated by KSP")
            appendLine("object CompiledAttrs {")

            // const val for each custom attribute
            for ((name, id) in customIds) {
                appendLine("    const val ${customConstName(name)}: Int = $id")
            }
            if (customIds.isNotEmpty()) appendLine()

            // nameFor() — reverse when table
            appendLine("    @JvmStatic")
            appendLine("    fun nameFor(id: Int): String? = when (id) {")
            for ((name, id) in allAttrs.sortedBy { it.second }) {
                appendLine("        $id -> \"$name\"")
            }
            appendLine("        else -> null")
            appendLine("    }")
            appendLine("}")
        }

        codeGenerator.createNewFile(
            Dependencies(aggregating = true),
            "com.morpho.generated", "CompiledAttrs"
        ).use { it.write(code.toByteArray()) }
    }

    // ── 2. CompiledAdapters: registerAll() with batchRegister ──────────────
    private fun generateCompiledAdapters() {
        val sorted = adapters.sortedByDescending { it.priority }

        val code = buildString {
            appendLine("package com.morpho.generated")
            appendLine()
            appendLine("import com.morpho.core.view.ViewFactoryRegistry")
            for (a in sorted) {
                appendLine("import ${a.className}")
            }
            appendLine()
            appendLine("object CompiledAdapters {")
            appendLine("    @JvmStatic")
            appendLine("    fun registerAll() {")
            appendLine("        ViewFactoryRegistry.batchRegister(mapOf(")
            for ((i, a) in sorted.withIndex()) {
                val comma = if (i < sorted.size - 1) "," else ""
                appendLine("            \"${a.type}\" to ${a.className.substringAfterLast('.')}()$comma")
            }
            appendLine("        ))")
            appendLine("    }")
            appendLine("}")
        }

        codeGenerator.createNewFile(
            Dependencies(aggregating = true),
            "com.morpho.generated", "CompiledAdapters"
        ).use { it.write(code.toByteArray()) }
    }

    // ── 3. CompiledAttributeSetters: direct property/function setters ────────
    private fun generateCompiledSetters() {
        if (directSetters.isEmpty()) {
            codeGenerator.createNewFile(
                Dependencies(aggregating = true),
                "com.morpho.generated", "CompiledAttributeSetters"
            ).use { it.write("""
                package com.morpho.generated
                object CompiledAttributeSetters {
                    @JvmStatic fun registerAll() {}
                }
            """.trimIndent().toByteArray()) }
            return
        }

        val code = buildString {
            appendLine("package com.morpho.generated")
            appendLine()
            appendLine("import android.view.View")
            appendLine("import com.morpho.core.render.Attr")
            appendLine("import com.morpho.core.render.DirectAttributeSetters")
            appendLine()
            appendLine("object CompiledAttributeSetters {")
            appendLine("    @JvmStatic")
            appendLine("    fun registerAll() {")
            for (s in directSetters) {
                val target = s.targetName
                val viewClass = s.enclosingClass
                val typeCast = s.propertyType
                val attrRef = attrConstRef(s.attrName)
                if (s.isMethod) {
                    appendLine("        DirectAttributeSetters.register($attrRef) { view, value ->")
                    appendLine("            (view as $viewClass).$target(value as $typeCast)")
                    appendLine("        }")
                } else {
                    appendLine("        DirectAttributeSetters.register($attrRef) { view, value ->")
                    appendLine("            (view as $viewClass).$target = value as $typeCast")
                    appendLine("        }")
                }
            }
            appendLine("    }")
            appendLine("}")
        }

        codeGenerator.createNewFile(
            Dependencies(aggregating = true),
            "com.morpho.generated", "CompiledAttributeSetters"
        ).use { it.write(code.toByteArray()) }
    }

    // ── 5. PrecompiledBlueprints — enhanced ────────────────────────────────
    private fun generatePrecompiledBlueprints(
        layouts: Map<String, KspLayoutNode>
    ) {
        val usesMorphoResources = layouts.values.any { node -> usesStyleRef(node) }

        val code = buildString {
            appendLine("package com.morpho.generated")
            appendLine()
            appendLine("import android.util.SparseArray")
            appendLine("import com.morpho.core.parser.ViewBlueprint")
            appendLine("import com.morpho.core.parser.LayoutParamsBlueprint")
            appendLine("import com.morpho.core.parser.Margins")
            appendLine("import com.morpho.core.parser.ActionBinding")
            appendLine("import com.morpho.core.parser.PackedAttributeArray")
            appendLine("import com.morpho.core.render.Attr")
            appendLine("import com.morpho.core.lifecycle.PersistenceMode")
            if (usesMorphoResources) {
                appendLine("import com.morpho.generated.MorphoResources")
            }
            appendLine()
            appendLine("object PrecompiledBlueprints {")
            appendLine("    private val blueprints = mutableMapOf<String, ViewBlueprint>()")
            appendLine("    private val packedBlueprints = mutableMapOf<String, PackedAttributeArray?>()")
            appendLine()
            appendLine("    init {")
            layouts.forEach { (name, node) ->
                val packed = buildPackedAttrs(node.attributes)
                appendLine("        val bp$name = ${compileBlueprint(node, packed)}")
                appendLine("        blueprints[\"$name\"] = bp$name")
                appendLine("        packedBlueprints[\"$name\"] = bp$name.packedAttrs")
            }
            appendLine("    }")
            appendLine()
            appendLine("    @JvmStatic")
            appendLine("    fun getBlueprint(name: String): ViewBlueprint? = blueprints[name]")
            appendLine("    @JvmStatic")
            appendLine("    fun getPackedAttrs(name: String): PackedAttributeArray? = packedBlueprints[name]")
            appendLine("    @JvmStatic")
            appendLine("    fun getAllBlueprints(): Map<String, ViewBlueprint> = blueprints.toMap()")
            appendLine("}")
        }

        codeGenerator.createNewFile(
            Dependencies(aggregating = true),
            "com.morpho.generated", "PrecompiledBlueprints"
        ).use { it.write(code.toByteArray()) }
    }

    private fun usesStyleRef(node: KspLayoutNode): Boolean {
        if (hasStyleRefs(node.attributes)) return true
        for (child in node.children.orEmpty()) {
            if (usesStyleRef(child)) return true
        }
        return false
    }

    private fun hasStyleRefs(attrs: Map<String, Any>?): Boolean {
        if (attrs.isNullOrEmpty()) return false
        for (v in attrs.values) {
            if (v is String && (v.startsWith("@style/") || v.startsWith("@color/") || v.startsWith("@string/"))) return true
        }
        return false
    }

    private fun compileBlueprint(
        node: KspLayoutNode, packedExpr: String
    ): String {
        val attrs = buildAttrSparse(node.attributes)
        val flags = calculateFlags(node.attributes)
        val lp = node.layoutParams
        val w = parseDim(lp?.get("width"))
        val h = parseDim(lp?.get("height"))
        val weight = (lp?.get("weight") as? Number)?.toFloat() ?: 0f
        val margin = (lp?.get("margin") as? Number)?.toInt() ?: 0
        val marginLeft = (lp?.get("marginLeft") as? Number)?.toInt() ?: margin
        val marginTop = (lp?.get("marginTop") as? Number)?.toInt() ?: margin
        val marginRight = (lp?.get("marginRight") as? Number)?.toInt() ?: margin
        val marginBottom = (lp?.get("marginBottom") as? Number)?.toInt() ?: margin
        val children = if (node.children.isNullOrEmpty()) "emptyList()"
        else "listOf(${node.children.mapIndexed { i, c -> compileBlueprint(c, buildPackedAttrs(c.attributes)) }.joinToString(", ")})"

        val interactions = node.interactions
        val iKeys = if (interactions.isNullOrEmpty()) "intArrayOf()" else {
            "intArrayOf(${interactions.keys.joinToString(", ") { attrIdForInteraction(it) }})"
        }
        val iActions = if (interactions.isNullOrEmpty()) "emptyArray<ActionBinding>()" else {
            "arrayOf(${interactions.values.joinToString(", ") { action ->
                val actionName = action["action"] as? String ?: ""
                "ActionBinding(\"$actionName\")"
            }})"
        }

        return """ViewBlueprint(
            type = "${node.type}",
            id = ${if (node.id != null) "\"${node.id}\"" else "null"},
            persistence = PersistenceMode.TRANSIENT,
            attrs = $attrs,
            packedAttrs = $packedExpr,
            interactKeys = $iKeys,
            interactActions = $iActions,
            accessKeys = intArrayOf(),
            accessValues = emptyArray(),
            layoutParams = LayoutParamsBlueprint($w, $h, Margins($marginLeft, $marginTop, $marginRight, $marginBottom), ${weight}f, -1),
            children = $children,
            flags = $flags
        )"""
    }

    private fun buildAttrSparse(attrs: Map<String, Any>?): String {
        if (attrs.isNullOrEmpty()) return "SparseArray<Any?>(0).apply { }"
        val entries = attrs.entries.joinToString("") { (k, v) ->
            val resolved = resolveStyleRef(k, v)
            "put(${attrConstRef(k)}, $resolved); "
        }
        return "SparseArray<Any?>(${attrs.size}).apply { $entries }"
    }

    private fun buildPackedAttrs(attrs: Map<String, Any>?): String {
        if (attrs.isNullOrEmpty()) return "null"
        val keys = mutableListOf<String>()
        val values = mutableListOf<String>()
        for ((k, v) in attrs) {
            val packed = packCompileTimeValue(v) ?: continue
            keys.add(attrConstRef(k))
            values.add(packed)
        }
        if (keys.isEmpty()) return "null"
        return "PackedAttributeArray.from(intArrayOf(${keys.joinToString()}), intArrayOf(${values.joinToString()}))"
    }

    private fun packCompileTimeValue(v: Any): String? = when (v) {
        is Int -> v.toString()
        is Boolean -> if (v) "1" else "0"
        is Float -> "(${v}f).toRawBits()"
        is Double -> "(${v}f).toRawBits()"
        is Long -> v.toString()
        else -> null
    }

    private fun resolveStyleRef(key: String, value: Any): String {
        if (value is String && value.startsWith("@style/")) {
            val styleName = value.removePrefix("@style/")
            return "MorphoResources.getResId(com.morpho.core.resource.ResourcesTypes.STYLE, \"$styleName\")"
        }
        if (value is String && value.startsWith("@color/")) {
            val colorName = value.removePrefix("@color/")
            return "MorphoResources.getResId(com.morpho.core.resource.ResourcesTypes.COLOR, \"$colorName\")"
        }
        if (value is String && value.startsWith("@string/")) {
            val strName = value.removePrefix("@string/")
            return "MorphoResources.getResId(com.morpho.core.resource.ResourcesTypes.STRING, \"$strName\")"
        }
        return formatValue(value)
    }

    private fun formatValue(v: Any?): String = when (v) {
        is String -> "\"$v\""
        is Boolean -> v.toString()
        is Int -> v.toString()
        is Number -> "${v}f"
        else -> "null"
    }

    private fun attrIdForInteraction(event: String): String = when (event) {
        "onClick" -> "Attr.ON_CLICK"
        "onLongClick" -> "Attr.ON_LONG_CLICK"
        "onFocusChange" -> "Attr.ON_FOCUS_CHANGE"
        else -> "0"
    }

    private fun calculateFlags(attrs: Map<String, Any>?): Int {
        var flags = 0
        if (attrs?.get("focusable") == true) flags = flags or 1
        if (attrs?.get("clickable") == true) flags = flags or 2
        val visibility = when (attrs?.get("visibility")) {
            "invisible" -> 1; "gone" -> 2; else -> 0
        }
        flags = flags or (visibility shl 2)
        return flags
    }

    private fun parseDim(v: Any?): Int = when (v) {
        "match_parent" -> -1; "wrap_content" -> -2; is Number -> v.toInt(); else -> -2
    }

}

class MorphoProcessorProvider : SymbolProcessorProvider {
    override fun create(environment: SymbolProcessorEnvironment): SymbolProcessor {
        return MorphoProcessor(environment.codeGenerator, environment.logger, environment.options)
    }
}
