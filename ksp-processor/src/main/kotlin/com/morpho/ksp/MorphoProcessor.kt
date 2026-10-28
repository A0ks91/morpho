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
        // Common attributes (1-27)
        "visibility" to 1, "alpha" to 2, "background" to 3,
        "padding" to 4, "paddingLeft" to 5, "paddingTop" to 6,
        "paddingRight" to 7, "paddingBottom" to 8, "enabled" to 9, "clickable" to 10,
        "longClickable" to 11, "focusable" to 12, "focusableInTouchMode" to 13,
        "elevation" to 14, "paddingStart" to 15, "paddingEnd" to 16,
        "paddingHorizontal" to 17, "paddingVertical" to 18, "foreground" to 19,
        "minWidth" to 20, "minHeight" to 21, "overScrollMode" to 22,
        "importantForAccessibility" to 23, "layerType" to 24, "transitionName" to 25,
        "fitsSystemWindows" to 26, "clipToPadding" to 27,

        // Text attributes (100-121)
        "text" to 100, "textSize" to 101, "textColor" to 102,
        "textAllCaps" to 103, "hint" to 104, "textColorHint" to 105,
        "fontFamily" to 106, "letterSpacing" to 107, "lineSpacingExtra" to 108,
        "lineSpacingMultiplier" to 109, "shadowColor" to 110, "shadowDx" to 111,
        "shadowDy" to 112, "shadowRadius" to 113, "textScaleX" to 114,
        "textStyle" to 115, "maxLines" to 116, "singleLine" to 117,
        "inputType" to 118, "cursorVisible" to 119, "maxLength" to 120, "editable" to 121,

        // Image attributes (200-205)
        "scaleType" to 200, "src" to 201, "adjustViewBounds" to 202,
        "cropToPadding" to 203, "maxWidth" to 204, "maxHeight" to 205,

        // Layout attributes (300-312)
        "orientation" to 300, "gravity" to 301, "layoutGravity" to 302,
        "layoutMargin" to 303, "layoutMarginLeft" to 304, "layoutMarginTop" to 305,
        "layoutMarginRight" to 306, "layoutMarginBottom" to 307, "layoutMarginStart" to 308,
        "layoutMarginEnd" to 309, "weight" to 310, "fillViewport" to 311,
        "measureAllChildren" to 312,

        // Event attributes (400-403)
        "onClick" to 400, "onLongClick" to 401, "onFocusChange" to 402, "onTextChanged" to 403,

        // Accessibility attributes (500-505)
        "contentDescription" to 500, "nextFocusDown" to 501, "nextFocusUp" to 502,
        "nextFocusLeft" to 503, "nextFocusRight" to 504, "nextFocusForward" to 505,

        // Transform attributes (600-609)
        "translationX" to 600, "translationY" to 601, "translationZ" to 602,
        "scaleX" to 603, "scaleY" to 604, "rotation" to 605,
        "rotationX" to 606, "rotationY" to 607, "transformPivotX" to 608, "transformPivotY" to 609,

        // ViewGroup attributes (700-705)
        "clipChildren" to 700, "animateLayoutChanges" to 701, "splitMotionEvents" to 702,
        "layoutAnimation" to 703, "statusBarBackground" to 704, "nestedScrollingEnabled" to 705,

        // Widget attributes (800-817)
        "switchTextOn" to 800, "switchTextOff" to 801, "progress" to 802,
        "progressMax" to 803, "numColumns" to 804, "columnWidth" to 805,
        "horizontalSpacing" to 806, "verticalSpacing" to 807, "stretchMode" to 808,
        "checked" to 809, "rating" to 810, "offscreenPageLimit" to 811,
        "title" to 812, "subtitle" to 813, "titleTextColor" to 814,
        "subtitleTextColor" to 815, "navigationIcon" to 816, "logo" to 817,

        // ConstraintLayout attributes (900-921)
        "constrainLeftToLeft" to 900, "constrainLeftToRight" to 901, "constrainRightToLeft" to 902,
        "constrainRightToRight" to 903, "constrainTopToTop" to 904, "constrainTopToBottom" to 905,
        "constrainBottomToTop" to 906, "constrainBottomToBottom" to 907, "constrainStartToStart" to 908,
        "constrainStartToEnd" to 909, "constrainEndToStart" to 910, "constrainEndToEnd" to 911,
        "constrainBaselineToBaseline" to 912, "constrainHorizontalBias" to 913,
        "constrainVerticalBias" to 914, "constrainWidthPercent" to 915, "constrainHeightPercent" to 916,
        "constrainDimensionRatio" to 917, "constrainHorizontalChainStyle" to 918,
        "constrainVerticalChainStyle" to 919, "constrainWidth" to 920, "constrainHeight" to 921,

        // Material attributes (1300-1399)
        "cornerRadius" to 1300, "rippleColor" to 1301, "backgroundTint" to 1302,
        "strokeColor" to 1303, "strokeWidth" to 1304, "icon" to 1305, "iconGravity" to 1306,
        "iconTint" to 1307, "iconSize" to 1308, "fabSize" to 1309, "shapeAppearance" to 1310,
        "elevationOverlayEnabled" to 1311, "ensureMinTouchTargetSize" to 1312,
        "backgroundTintList" to 1313, "strokeTint" to 1314, "iconTintList" to 1315,
        "helperText" to 1316, "errorText" to 1317, "counterEnabled" to 1318,
        "counterMaxLength" to 1319, "boxBackgroundMode" to 1320,
        "boxCornerRadiusTopStart" to 1321, "boxCornerRadiusTopEnd" to 1322,
        "boxCornerRadiusBottomStart" to 1323, "boxCornerRadiusBottomEnd" to 1324,
        "boxBackgroundColor" to 1325, "boxStrokeColor" to 1326, "boxStrokeWidth" to 1327,
        "hintEnabled" to 1328, "hintAnimationEnabled" to 1329, "placeholderText" to 1330,
        "startIconDrawable" to 1331, "endIconDrawable" to 1332, "prefixText" to 1333,
        "suffixText" to 1334, "boxStrokeWidthFocused" to 1335, "chipText" to 1336,
        "chipIcon" to 1337, "chipIconEnabled" to 1338, "closeIcon" to 1339,
        "closeIconEnabled" to 1340, "chipBackgroundColor" to 1341, "chipStrokeColor" to 1342,
        "chipStrokeWidth" to 1343, "checkedIcon" to 1344, "checkedIconVisible" to 1345,
        "chipCornerRadius" to 1346, "chipMinHeight" to 1347, "chipSpacing" to 1348,
        "closeIconEndPadding" to 1349, "closeIconStartPadding" to 1350, "closeIconSize" to 1351,
        "chipMinTouchTargetSize" to 1352, "checkedIconTint" to 1353,
        "chipSpacingHorizontal" to 1354, "chipSpacingVertical" to 1355,
        "singleSelection" to 1355, "selectionRequired" to 1356, "chipGroupSingleLine" to 1357,
        "itemIconTint" to 1358, "itemTextColor" to 1359, "itemRippleColor" to 1360,
        "itemBackground" to 1361, "labelVisibilityMode" to 1362, "tabGravity" to 1363,
        "tabMode" to 1364, "tabIndicatorColor" to 1365, "tabIndicatorHeight" to 1366,
        "tabTextColor" to 1367, "tabSelectedTextColor" to 1368, "tabRippleColor" to 1369,
        "tabIndicatorFullWidth" to 1370, "tabInlineLabel" to 1371, "tabMultiSelect" to 1372,
        "tabIndicatorAnimationDuration" to 1373, "tabBackground" to 1374, "tabUnboundedRipple" to 1375,

        // CardView attributes (1400-1412)
        "cardCornerRadius" to 1400, "cardElevation" to 1401, "cardBackgroundColor" to 1402,
        "cardPreventCornerOverlap" to 1403, "cardUseCompatPadding" to 1404, "contentPadding" to 1405,
        "contentPaddingLeft" to 1406, "contentPaddingTop" to 1407, "contentPaddingRight" to 1408,
        "contentPaddingBottom" to 1409, "contentPaddingStart" to 1410, "contentPaddingEnd" to 1411,
        "cardMaxElevation" to 1412,

        // FlexboxLayout attributes (1420-1429)
        "flexDirection" to 1420, "flexWrap" to 1421, "justifyContent" to 1422,
        "alignItems" to 1423, "alignContent" to 1424, "order" to 1425,
        "flexGrow" to 1426, "flexShrink" to 1427, "alignSelf" to 1428, "flexBasisPercent" to 1429,

        // GridLayout attributes (1440-1443)
        "gridColumnCount" to 1440, "gridRowCount" to 1441, "gridAlignmentMode" to 1442,
        "useDefaultMargins" to 1443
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
