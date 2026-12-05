package com.morpho.ksp

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class MorphoCodegenTest {

    @Test
    fun `both catalogs publish the members the runtime calls`() {
        val ids = linkedMapOf("cardColor" to 2048, "badgeColor" to 2049)
        val attrs = MorphoCodegen.attrIdsSource(ids)
        val types = MorphoCodegen.viewTypeIdsSource(linkedMapOf("CardView" to 1, "Chip" to 2))
        for (src in listOf(attrs, types)) {
            assertTrue(src.contains("CATALOG_ID"))
            assertTrue(src.contains("public fun idOf(name: String): Int = byName[name] ?: 0"))
            assertTrue(src.contains("public val all: IntArray = intArrayOf("))
        }
        assertTrue(attrs.contains("public object MorphoAttrIds"))
        assertTrue(attrs.contains("public fun register()"))
        assertTrue(attrs.contains("put(\"cardColor\", CARDCOLOR)"))
        assertTrue(types.contains("public object MorphoViewTypeIds"))
        assertTrue(types.contains("public fun nameOf(id: Int): String? = byId[id]"))
    }

    @Test
    fun `a double too large for a float is written as the infinity the runtime scanner makes of it`() {
        val layout =
            MorphoCodegen.LayoutNode(
                type = "TextView",
                id = null,
                attributes = mapOf("alpha" to 1e300, "small" to 0.5),
                layoutParams = null,
                children = null,
            )
        val src = MorphoCodegen.precompiledBlueprintsSource(mapOf("screen" to layout), emptySet())
        assertTrue(src.contains("java.lang.Float.POSITIVE_INFINITY"))
        assertFalse(src.contains("1.0E300"))
        assertTrue(src.contains("0.5f"))
    }

    // ── name mapping ────────────────────────────────────────────────────────

    @Test
    fun `toConstName converts json names to Attr constant names`() {
        assertEquals("TEXT_SIZE", MorphoCodegen.toConstName("textSize"))
        assertEquals("ON_CLICK", MorphoCodegen.toConstName("onClick"))
        assertEquals("FOCUSABLE_IN_TOUCH_MODE", MorphoCodegen.toConstName("focusableInTouchMode"))
        assertEquals("SINGLE_SELECTION", MorphoCodegen.toConstName("singleSelection"))
        assertEquals("PADDING", MorphoCodegen.toConstName("padding"))
    }

    /**
     * Drift guard: every JSON name in Attr's nameMap must reference a const
     * that is actually declared, and JSON names must be unique. The processor
     * parses this same table, so a bad entry here means broken generated code.
     */
    @Test
    fun `every Attr nameMap entry references a declared constant`() {
        val source = File("../morpho-core/src/main/java/com/morpho/core/render/MorphoAttributes.kt")
        assertTrue("Attr source not found at ${source.absolutePath}", source.isFile)
        val text = source.readText()
        val pairs = Regex("""(\w+)\s+to\s+"([^"]+)"""").findAll(text)
            .map { it.groupValues[1] to it.groupValues[2] }.toList()
        assertTrue("expected Attr nameMap entries", pairs.size > 200)
        val declaredConsts = Regex("""const val (\w+)\s*:\s*Int""").findAll(text)
            .map { it.groupValues[1] }.toSet()
        val undeclared = pairs.filter { (constName, _) -> constName !in declaredConsts }
        assertEquals("nameMap entries without a declared const: $undeclared", 0, undeclared.size)
        val jsonNames = pairs.map { it.second }
        val dupes = jsonNames.groupBy { it }.filterValues { it.size > 1 }.keys
        assertEquals("duplicate JSON names in nameMap: $dupes", 0, dupes.size)
    }

    @Test
    fun `attrRef uses the nameMap mapping when the JSON name is not derivable`() {
        assertEquals(
            "Attr.SWIPE_REFRESHING",
            MorphoCodegen.attrRef("refreshing", emptySet(), mapOf("refreshing" to "SWIPE_REFRESHING"))
        )
        assertEquals(
            "Attr.TEXT_SIZE",
            MorphoCodegen.attrRef("textSize", emptySet(), mapOf("textSize" to "TEXT_SIZE"))
        )
    }

    // ── attrRef ─────────────────────────────────────────────────────────────

    @Test
    fun `attrRef resolves builtins and declared attributes to constants, never to a runtime registration`() {
        assertEquals("Attr.TEXT_SIZE", MorphoCodegen.attrRef("textSize", emptySet()))
        MorphoCodegen.customAttrConsts = mapOf("cardColor" to "CARD_COLOR")
        try {
            assertEquals("MorphoAttrIds.CARD_COLOR", MorphoCodegen.attrRef("cardColor", setOf("cardColor")))
        } finally {
            MorphoCodegen.customAttrConsts = emptyMap()
        }
    }

    @Test(expected = IllegalArgumentException::class)
    fun `a declared attribute with no catalog id fails the build instead of registering at runtime`() {
        MorphoCodegen.attrRef("cardColor", setOf("cardColor"))
    }

    // ── stringLiteral ───────────────────────────────────────────────────────

    @Test
    fun `stringLiteral escapes quotes slashes dollars and controls`() {
        assertEquals("\"plain\"", MorphoCodegen.stringLiteral("plain"))
        assertEquals("\"say \\\"hi\\\"\"", MorphoCodegen.stringLiteral("say \"hi\""))
        assertEquals("\"c:\\\\path\"", MorphoCodegen.stringLiteral("c:\\path"))
        assertEquals("\"a\\nb\"", MorphoCodegen.stringLiteral("a\nb"))
        assertEquals("\"no \\\$interpolation\"", MorphoCodegen.stringLiteral("no \$interpolation"))
    }

    @Test
    fun `generated attribute values cannot break out of the string literal`() {
        val node = MorphoCodegen.LayoutNode(
            type = "TextView", id = null,
            attributes = mapOf("text" to "\"); hack(\""),
            layoutParams = null, children = null
        )
        val src = MorphoCodegen.precompiledBlueprintsSource(mapOf("l" to node), emptySet())
        assertFalse(src.contains("\"); hack(\""))
        val expected = "put(Attr.TEXT, " + '"' + '\\' + '"' + "); hack(" + '\\' + '"' + '"'
        assertTrue(src.contains(expected))
    }

    // ── adapters ────────────────────────────────────────────────────────────

    @Test
    fun `compiledAdapters registers by descending priority`() {
        val src = MorphoCodegen.compiledAdaptersSource(
            listOf(
                MorphoCodegen.AdapterInfo("com.x.LowAdapter", "low", 1),
                MorphoCodegen.AdapterInfo("com.x.HighAdapter", "high", 10)
            )
        )
        val highIdx = src.indexOf("\"high\" to HighAdapter()")
        val lowIdx = src.indexOf("\"low\" to LowAdapter()")
        assertTrue(highIdx in 1 until lowIdx)
        assertTrue(src.contains("ViewFactoryRegistry.batchRegister(adapters)"))
    }

    @Test
    fun `compiledAdapters with no adapters still generates a valid object`() {
        val src = MorphoCodegen.compiledAdaptersSource(emptyList())
        assertTrue(src.contains("object CompiledAdapters"))
        assertTrue(src.contains("fun registerAll()"))
    }

    // ── setters ─────────────────────────────────────────────────────────────

    @Test
    fun `compiledSetters emits method and property setters`() {
        MorphoCodegen.customAttrConsts = mapOf("title" to "TITLE")
        val src = try {
            MorphoCodegen.compiledSettersSource(
                listOf(
                    MorphoCodegen.DirectSetterInfo("title", "com.x.Card", true, "setTitle", "String"),
                    MorphoCodegen.DirectSetterInfo("elevation", "com.x.Card", false, "elevation", "Float")
                ),
                customAttrNames = setOf("title")
            )
        } finally {
            MorphoCodegen.customAttrConsts = emptyMap()
        }
        assertTrue(src.contains("DirectAttributeSetters.register(MorphoAttrIds.TITLE)"))
        assertTrue(src.contains("(view as com.x.Card).setTitle(value as String)"))
        assertTrue(src.contains("DirectAttributeSetters.registerFloat(Attr.ELEVATION)"))
        assertTrue(src.contains("(view as com.x.Card).elevation = value"))
        // A Float setter takes the primitive: no boxed value, no cast.
        assertFalse(src.contains("elevation = value as Float"))
    }

    // ── blueprints ──────────────────────────────────────────────────────────

    private fun loginNode() = MorphoCodegen.LayoutNode(
        type = "LinearLayout", id = "root",
        attributes = mapOf("orientation" to "vertical", "padding" to 24),
        layoutParams = mapOf("width" to "match_parent", "height" to "wrap_content", "marginTop" to 80),
        children = listOf(
            MorphoCodegen.LayoutNode(
                type = "Button", id = "btn",
                attributes = mapOf("text" to "Sign In", "clickable" to true),
                layoutParams = null, children = null,
                interactions = mapOf("onClick" to mapOf("action" to "toast", "target" to "Hi"))
            )
        )
    )

    @Test
    fun `blueprints contain the full tree with escaped strings and layout params`() {
        val src = MorphoCodegen.precompiledBlueprintsSource(mapOf("sample_login" to loginNode()), emptySet())
        assertTrue(src.contains("m[\"sample_login\"]"))
        assertTrue(src.contains("type = \"LinearLayout\""))
        assertTrue(src.contains("put(Attr.ORIENTATION, \"vertical\")"))
        assertTrue(src.contains("LayoutParamsBlueprint(width = -1, height = -2, margins = Margins(0, 80, 0, 0, -2147483648, -2147483648), weight = 0.0f, gravity = -1, extras = null)"))
        assertTrue(src.contains("ActionBinding(\"toast\", target = \"Hi\")"))
        assertTrue(src.contains("Attr.ON_CLICK"))
    }

    @Test
    fun `all attribute values stay in the sparse array so reads are correct`() {
        val src = MorphoCodegen.precompiledBlueprintsSource(mapOf("l" to loginNode()), emptySet())
        // No packed table: PackedAttributeArray returns the default for missing
        // keys without falling back, so a partial pack would corrupt reads.
        assertFalse(src.contains("PackedAttributeArray.from("))
        assertTrue(src.contains("put(Attr.PADDING, 24)"))
        assertTrue(src.contains("put(Attr.CLICKABLE, true)"))
    }

    @Test
    fun `document names are emitted for precompiled layouts`() {
        val named = MorphoCodegen.LayoutNode(
            type = "TextView", id = "t",
            attributes = mapOf("text" to "hi"), layoutParams = null, children = null, name = "home"
        )
        val src = MorphoCodegen.precompiledBlueprintsSource(mapOf("home" to named, "plain" to loginNode()), emptySet())
        assertTrue(src.contains("fun getDocumentName(name: String): String? = documentNames[name]"))
        assertTrue(src.contains("\"home\" to \"home\""))
        assertFalse(src.contains("\"plain\" to"))
    }

    @Test(expected = IllegalArgumentException::class)
    fun `layout file names that are not identifiers are rejected`() {
        MorphoCodegen.precompiledBlueprintsSource(mapOf("../evil" to loginNode()), emptySet())
    }

    @Test(expected = IllegalArgumentException::class)
    fun `style references require the resources class arg`() {
        val node = loginNode().copy(attributes = mapOf("background" to "@style/Dark"))
        MorphoCodegen.precompiledBlueprintsSource(mapOf("l" to node), emptySet(), resourcesClass = null)
    }

    @Test
    fun `custom attribute in a layout is written as its catalog id`() {
        val node = loginNode().copy(attributes = mapOf("cardColor" to "#FF0000"))
        MorphoCodegen.customAttrConsts = mapOf("cardColor" to "CARD_COLOR")
        val src = try {
            MorphoCodegen.precompiledBlueprintsSource(mapOf("l" to node), setOf("cardColor"))
        } finally {
            MorphoCodegen.customAttrConsts = emptyMap()
        }
        assertTrue(src.contains("put(MorphoAttrIds.CARD_COLOR, \"#FF0000\")"))
    }

    @Test
    fun `identifier validation`() {
        assertTrue(MorphoCodegen.isValidIdentifier("sample_login"))
        assertFalse(MorphoCodegen.isValidIdentifier("2bad"))
        assertFalse(MorphoCodegen.isValidIdentifier("with space"))
        assertFalse(MorphoCodegen.isValidIdentifier("class"))
    }
}

/** Full review #10: generated layout params must match the runtime compiler. */
class KspLayoutParamsParityTest {

    private fun src(lp: Map<String, Any?>): String = MorphoCodegen.precompiledBlueprintsSource(
        mapOf("l" to MorphoCodegen.LayoutNode(type = "TextView", id = null, attributes = null, layoutParams = lp, children = null)),
        emptySet()
    )

    @Test fun `start end margins and horizontal vertical are carried`() {
        val s = src(mapOf(
            "width" to "match_parent", "height" to "wrap_content",
            "marginHorizontal" to 8, "marginTop" to 2, "marginStart" to 4
        ))
        assertTrue(s, s.contains("Margins(8, 2, 8, 0, 4, -2147483648)"))
    }

    @Test fun `gravity names go through the runtime parser`() {
        val s = src(mapOf("gravity" to "center|start"))
        assertTrue(s, s.contains("gravity = com.morpho.core.parser.PrecompiledSupport.gravity(\"center|start\")"))
        val numeric = src(mapOf("layoutGravity" to 17))
        assertTrue(numeric, numeric.contains("gravity = 17"))
    }

    @Test fun `parent specific params land in extras`() {
        val s = src(mapOf("layout_constraintTop_toTopOf" to "parent", "width" to "wrap_content", "height" to "wrap_content"))
        assertTrue(s, s.contains("extras = mapOf(\"layout_constraintTop_toTopOf\" to \"parent\")"))
    }

    @Test fun `string dimensions resolve at runtime like the compiler does`() {
        val s = src(mapOf("width" to "16dp", "height" to "wrap_content"))
        assertTrue(s, s.contains("com.morpho.core.parser.PrecompiledSupport.dimensionPx(\"16dp\")"))
    }

    @Test fun `all zero margins collapse to the shared Margins ZERO`() {
        val s = src(mapOf("width" to "wrap_content", "height" to "wrap_content"))
        assertTrue(s, s.contains("Margins.ZERO"))
    }
}

/** Full review #10 part 2: node-level keys must survive precompilation. */
class KspNodeKeysParityTest {

    private fun src(node: MorphoCodegen.LayoutNode): String =
        MorphoCodegen.precompiledBlueprintsSource(mapOf("l" to node), emptySet())

    @Test fun `accessibility emits access keys and values like the runtime compiler`() {
        val s = src(MorphoCodegen.LayoutNode(
            type = "Button", id = null, attributes = null, layoutParams = null, children = null,
            accessibility = mapOf("contentDescription" to "Send", "nextFocusDown" to "btn2", "nextFocusLeft" to "lft", "nextFocusRight" to "rgt", "nextFocusForward" to "fwd", "bogus" to "ignored")
        ))
        assertTrue(s, s.contains("accessKeys = intArrayOf(Attr.CONTENT_DESCRIPTION, Attr.NEXT_FOCUS_DOWN, Attr.NEXT_FOCUS_LEFT, Attr.NEXT_FOCUS_RIGHT, Attr.NEXT_FOCUS_FORWARD)"))
        assertTrue(s, s.contains("accessValues = arrayOf(\"Send\", \"btn2\", \"lft\", \"rgt\", \"fwd\")"))
    }

    @Test fun `no accessibility emits empty arrays`() {
        val s = src(MorphoCodegen.LayoutNode(type = "Button", id = null, attributes = null, layoutParams = null, children = null))
        assertTrue(s, s.contains("accessKeys = intArrayOf()"))
        assertTrue(s, s.contains("accessValues = emptyArray()"))
    }

    @Test fun `persistent nodes keep their persistence mode`() {
        val s = src(MorphoCodegen.LayoutNode(
            type = "Switch", id = "sw", attributes = null, layoutParams = null, children = null,
            persistence = "persistent"
        ))
        assertTrue(s, s.contains("persistence = com.morpho.core.lifecycle.PersistenceMode.PERSISTENT"))
    }

    @Test fun `unknown persistence fails at codegen time`() {
        val ex = runCatching {
            src(MorphoCodegen.LayoutNode(
                type = "Switch", id = null, attributes = null, layoutParams = null, children = null,
                persistence = "forever"
            ))
        }.exceptionOrNull()
        assert(ex is IllegalArgumentException) { "expected IllegalArgumentException, got $ex" }
    }

    @Test fun `top level focusable sets the flag like the runtime compiler`() {
        val s = src(MorphoCodegen.LayoutNode(
            type = "EditText", id = null, attributes = null, layoutParams = null, children = null,
            focusable = true
        ))
        assertTrue(s, s.contains("flags = 1"))
    }
}

/** Precompiled bindings: the generated table must key and order entries like BlueprintCompiler. */
class KspBindingTableTest {

    private fun tv(id: String?, attrs: Map<String, Any?>? = null, bindings: Map<String, String>? = null) =
        MorphoCodegen.LayoutNode("TextView", id, attrs, null, null, bindings = bindings)

    private fun src(node: MorphoCodegen.LayoutNode) =
        MorphoCodegen.precompiledBlueprintsSource(mapOf("l" to node), emptySet())

    private val root = MorphoCodegen.LayoutNode(
        "LinearLayout", "root", null, null,
        listOf(
            tv("title", mapOf("text" to "Hi @{name}")),
            tv(null, mapOf("text" to "@{name}"), mapOf("visibility" to "@{name}")),
            MorphoCodegen.LayoutNode("EditText", "edit", null, null, null, bindings = mapOf("text" to "@={name}"))
        ),
        dataVariables = mapOf("name" to "String")
    )

    @Test fun `table keys by id or tree path with inline entries before bindings entries`() {
        val s = src(root)
        assertTrue(s, s.contains("\"title\" to listOf(arrayOf(\"text\", \"Hi @{name}\", \"a\"))"))
        assertTrue(s, s.contains("\"root/TextView[1]\" to listOf(arrayOf(\"text\", \"@{name}\", \"a\"), arrayOf(\"visibility\", \"@{name}\", \"b\"))"))
        assertTrue(s, s.contains("\"edit\" to listOf(arrayOf(\"text\", \"@={name}\", \"b\"))"))
        assertTrue(s, s.contains("fun getBindingTable(name: String)"))
    }

    @Test fun `data variables are emitted`() {
        val s = src(root)
        assertTrue(s, s.contains("mapOf(\"name\" to \"String\")"))
        assertTrue(s, s.contains("fun getDataVariables(name: String)"))
    }

    @Test fun `layouts without bindings emit no table entries`() {
        val s = src(tv(null, mapOf("text" to "plain")))
        assertFalse(s, s.contains("arrayOf(\"text\", \"plain\""))
    }

    @Test fun `empty single child wrappers are flattened like the runtime compiler`() {
        val wrapped = MorphoCodegen.LayoutNode(
            "FrameLayout", null, null, null, listOf(tv("t", mapOf("text" to "@{x}")))
        )
        val s = src(wrapped)
        assertTrue(s, s.contains("type = \"TextView\""))
        assertFalse(s, s.contains("type = \"FrameLayout\""))
    }

    @Test fun `wrappers carrying data are not flattened`() {
        val wrapped = MorphoCodegen.LayoutNode(
            "FrameLayout", "keep", null, null, listOf(tv("t"))
        )
        assertTrue(src(wrapped).contains("type = \"FrameLayout\""))
    }

    @Test fun `child behind a flattened wrapper keeps the wrapper type in its path`() {
        val inner = MorphoCodegen.LayoutNode("FrameLayout", null, null, null, listOf(tv(null, mapOf("text" to "@{x}"))))
        val parent = MorphoCodegen.LayoutNode("LinearLayout", "p", null, null, listOf(inner))
        val s = src(parent)
        assertTrue(s, s.contains("\"root/FrameLayout[0]\" to listOf(arrayOf(\"text\", \"@{x}\", \"a\"))"))
    }

    @Test
    fun hugeLayoutIsSplitIntoSmallFunctions() {
        fun leaf(i: Int) = MorphoCodegen.LayoutNode("TextView", "t$i", mapOf("text" to "x$i", "padding" to 4), null, null)
        val root = MorphoCodegen.LayoutNode("LinearLayout", "root", mapOf("orientation" to "vertical"), null, (0 until 600).map { leaf(it) })
        val s = MorphoCodegen.precompiledBlueprintsSource(mapOf("big" to root), emptySet())
        assertTrue(s, s.contains("private fun layout_0(): ViewBlueprint"))
        assertTrue(s, s.contains("private fun node_0(): ViewBlueprint"))
        assertTrue(s, s.contains("m[\"big\"] = layout_0()"))
    }
}
