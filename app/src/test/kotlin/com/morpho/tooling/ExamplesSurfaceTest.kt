package com.morpho.tooling

import android.content.Context
import android.widget.FrameLayout
import android.widget.TextView
import com.morpho.core.inflate.ViewInflator
import com.morpho.core.parser.BlueprintCompiler
import com.morpho.core.parser.JsonLayoutScanner
import com.morpho.core.parser.LayoutDocument
import com.morpho.core.parser.LayoutNode
import com.morpho.core.parser.MorphoBinary
import com.morpho.core.parser.MorphoCatalog
import com.morpho.core.parser.MoshiStreamingParser
import com.morpho.core.patch.ViewOp
import com.morpho.core.patch.ViewOpStatus
import com.morpho.core.patch.ViewPatchBinary
import com.morpho.core.patch.ViewPatcher
import com.morpho.core.pool.ViewPool
import com.morpho.core.render.attrs.CustomAttributes
import com.morpho.core.state.ScopedStateStore
import com.morpho.core.state.SealedStateStore
import com.morpho.core.view.BuiltinAdapters
import com.morpho.core.view.ViewFactoryRegistry
import com.morpho.view.adapter.CustomViews
import org.json.JSONArray
import org.json.JSONObject
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import java.io.File
import java.util.zip.CRC32

/**
 * The parts of the library the first examples leave out, each one small and checked: view patches
 * (inline JSON and the .mvp binary), a custom view with its own attributes, a multi-root document,
 * and rollback by scope. The files live under `examples/`; regenerate the binary ones with
 * `UPDATE_EXAMPLES=1 ./gradlew :app:testDebugUnitTest --tests '*ExamplesSurfaceTest'`.
 */
class ExampleGauge(context: Context) : TextView(context) {
    var max = 0
    var level = 0f
    var unit = ""
    var animated = true
}

@RunWith(RobolectricTestRunner::class)
class ExamplesSurfaceTest {
    private val dir = File("../examples")
    private fun file(path: String) = File(dir, path)
    private val update = System.getenv("UPDATE_EXAMPLES") == "1"
    private lateinit var context: Context

    @Before fun setUp() {
        context = android.view.ContextThemeWrapper(RuntimeEnvironment.getApplication(), com.google.android.material.R.style.Theme_Material3_DayNight)
        ViewFactoryRegistry.clear()
        BuiltinAdapters.registerAll(context)
        ViewPool.reset()
    }

    @After fun tearDown() {
        MorphoCatalog.clear()
        CustomAttributes.clearCustomAttrs()
        ViewFactoryRegistry.unregister("Gauge")
    }

    // ---- view patches -------------------------------------------------------------------------

    private fun parseOps(json: JSONArray): List<ViewOp> =
        (0 until json.length()).map { i ->
            val o = json.getJSONObject(i)
            val target = o.getString("target")
            when (o.getString("op")) {
                "set" -> ViewOp.Set(target, attrs = o.optJSONObject("attrs")?.toMap().orEmpty(), layoutParams = o.optJSONObject("layoutParams")?.toMap().orEmpty())
                "remove" -> ViewOp.Remove(target)
                "replace" -> ViewOp.Replace(target, MoshiStreamingParser().parse("{\"root\":${o.getJSONObject("view")}}".byteInputStream()))
                else -> error("unknown op ${o.getString("op")}")
            }
        }

    private fun JSONObject.toMap(): Map<String, Any?> = keys().asSequence().associateWith { get(it).takeIf { v -> v != JSONObject.NULL } }

    private val dashboard = JsonLayoutScanner(file("dashboard.json").readText()).parseDocument()
    private val patchJson = JSONObject(file("patches/dashboard.ops.json").readText())
    private val inlineOps = parseOps(patchJson.getJSONArray("ops"))

    private fun find(node: LayoutNode, id: String): LayoutNode? =
        if (node.id == id) node else node.children.orEmpty().firstNotNullOfOrNull { find(it, id) }

    @Test fun inlinePatchEditsReplacesAndRemoves() {
        val result = ViewPatcher.apply(dashboard, inlineOps)
        assertEquals(3, result.appliedCount)
        assertTrue(result.reports.all { it.status == ViewOpStatus.APPLIED })
        assertEquals("24sp", find(result.root, "headline")!!.attributes!!["textSize"])
        assertEquals("the untouched attribute survives a set", "@{user.profile.name}", find(result.root, "headline")!!.bindings!!["text"])
        val replaced = find(result.root, "filterChip")!!
        assertEquals("MaterialButton", replaced.type)
        assertEquals("the replacement keeps the old view's attributes it does not say", true, replaced.attributes!!["checkable"])
        assertEquals("Filters", replaced.attributes!!["text"])
        assertNull(find(result.root, "threshold"))
    }

    @Test fun aPatchWhoseTargetIsMissingIsSkippedNotFatal() {
        val result = ViewPatcher.apply(dashboard, listOf(ViewOp.Remove("id:nope"), ViewOp.Remove("id:threshold")))
        assertEquals(ViewOpStatus.TARGET_NOT_FOUND, result.reports[0].status)
        assertEquals(1, result.appliedCount)
    }

    @Test fun theMvpFileIsTheSamePatchAsTheJson() {
        val bytes = file("patches/dashboard.mvp").readBytes()
        assertTrue(ViewPatchBinary.isViewPatchBinary(bytes))
        val (layout, ops) = ViewPatchBinary.decode(bytes)
        assertEquals(patchJson.getString("layout"), layout)
        assertEquals(ViewPatcher.apply(dashboard, inlineOps).root, ViewPatcher.apply(dashboard, ops).root)
    }

    @Test fun theCommittedMvpIsWhatTheEncoderProduces() {
        val expected = ViewPatchBinary.encode("dashboard", inlineOps)
        if (update) file("patches/dashboard.mvp").writeBytes(expected)
        assertTrue(file("patches/dashboard.mvp").readBytes().contentEquals(expected))
    }

    // ---- a custom view with its own attributes ------------------------------------------------

    private fun catalog(path: String): Pair<Int, List<Pair<String, Int>>> {
        val text = file(path).readText()
        val rows = text.lines().filter { it.isNotBlank() && !it.startsWith("#") }.map { it.split('\t').let { p -> p[0] to p[1].toInt() } }
        val id = CRC32().apply { update(text.toByteArray()) }.value.toInt() and 0x7FFFFFFF
        return id to rows
    }

    @Test fun aCustomViewReadsItsOwnAttributesFromItsOwnCatalog() {
        val (_, attrs) = catalog("custom-view/morpho-attr-ids.txt")
        attrs.forEach { (name, id) -> CustomAttributes.seed(name, id) }
        CustomViews.register("Gauge", { ExampleGauge(it) }) {
            intAttr("gaugeMax", default = 100) { v, x -> v.max = x }
            floatAttr("gaugeLevel", default = 0f) { v, x -> v.level = x }
            stringAttr("gaugeUnit") { v, x -> v.unit = x }
            boolAttr("gaugeAnimated", default = true) { v, x -> v.animated = x }
        }
        val node = JsonLayoutScanner(file("custom-view/gauge.json").readText()).parseDocument()
        val gauge = ViewInflator(context).inflate(BlueprintCompiler().compile(node)) as ExampleGauge
        assertEquals(240, gauge.max)
        assertEquals(0.4f, gauge.level, 0.001f)
        assertEquals("km/h", gauge.unit)
        assertFalse(gauge.animated)
    }

    // ---- a multi-root document ----------------------------------------------------------------

    private fun multiRoot() =
        LayoutDocument(
            listOf(
                LayoutNode(type = "LinearLayout", id = "toolbar", children = listOf(LayoutNode(type = "TextView", id = "title", attributes = mapOf("text" to "Inbox")))),
                LayoutNode(type = "FrameLayout", id = "content", children = listOf(LayoutNode(type = "TextView", id = "body", attributes = mapOf("text" to "No messages")))),
                LayoutNode(type = "TextView", id = "footer", attributes = mapOf("text" to "Synced")),
            ),
        )

    private fun installMultiRootCatalogs() {
        val (attrCatalog, attrs) = catalog("multi-root/morpho-attr-ids.txt")
        val (typeCatalog, types) = catalog("multi-root/morpho-view-type-ids.txt")
        MorphoCatalog.installAttributes(attrCatalog, attrs.map { it.second }.toIntArray(), attrs.map { it.first }.toTypedArray())
        MorphoCatalog.installViewTypes(typeCatalog, types.map { it.second }.toIntArray(), types.map { it.first }.toTypedArray())
    }

    @Test fun aMultiRootDocumentRoundTripsAndInflatesRootByRoot() {
        installMultiRootCatalogs()
        val expected = MorphoBinary.encodeDocument(multiRoot())
        if (update) file("multi-root/document.mrph").writeBytes(expected)
        val bytes = file("multi-root/document.mrph").readBytes()
        assertTrue("the committed binary is what the encoder writes", bytes.contentEquals(expected))
        val document = MorphoBinary.decodeDocument(bytes)
        assertEquals(multiRoot(), document)
        assertEquals(listOf("toolbar", "content", "footer"), document.roots.map { it.id })

        val all = ViewInflator(context).inflateDocument(document)
        assertEquals(3, all.size)
        val content = ViewInflator(context).inflateRoot(document, "content") as FrameLayout
        assertEquals("No messages", (content.getChildAt(0) as TextView).text.toString())
    }

    // ---- rollback by scope --------------------------------------------------------------------

    private val activity = "activity.main"
    private val page = "$activity.page.home"
    private val area = "$page.area.feed"
    private val view = "$area.view.card"

    private fun headline(size: String) = ViewPatchBinary.encode("dashboard", listOf(ViewOp.Set("id:headline", attrs = mapOf("textSize" to size))))

    @Test fun theRollbackPatchFilesAreWhatTheEncoderProduces() {
        if (update) {
            file("rollback/headline-v1.mvp").writeBytes(headline("22sp"))
            file("rollback/headline-v2.mvp").writeBytes(headline("28sp"))
        }
        assertTrue(file("rollback/headline-v1.mvp").readBytes().contentEquals(headline("22sp")))
        assertTrue(file("rollback/headline-v2.mvp").readBytes().contentEquals(headline("28sp")))
    }

    private fun sizeOf(bytes: ByteArray) = ViewPatcher.apply(dashboard, ViewPatchBinary.decode(bytes).second).root.let { find(it, "headline")!!.attributes!!["textSize"] }

    private fun store(): Pair<ScopedStateStore, File> {
        val root = File(System.getProperty("java.io.tmpdir"), "morpho-example-rollback-" + System.nanoTime())
        val s = ScopedStateStore(root)
        val v1 = file("rollback/headline-v1.mvp").readBytes()
        val v2 = file("rollback/headline-v2.mvp").readBytes()
        for (scope in listOf(activity, page, area, view)) {
            s.save(scope, "patch", v1)
            s.save(scope, "patch", v2)
        }
        return s to root
    }

    @Test fun rollingBackOneViewLeavesEveryOtherScopeAlone() {
        val (s, root) = store()
        try {
            s.rollback(view, "patch")
            assertEquals("22sp", sizeOf(s.lastGood(view, "patch")!!))
            for (scope in listOf(activity, page, area)) assertEquals("28sp", sizeOf(s.lastGood(scope, "patch")!!))
        } finally {
            root.deleteRecursively()
        }
    }

    @Test fun rollingBackAPageOrAnActivityReachesOnlyItsOwnFiles() {
        val (s, root) = store()
        try {
            assertEquals(mapOf("patch" to 1), s.rollbackScope(page))
            assertEquals("22sp", sizeOf(s.lastGood(page, "patch")!!))
            assertEquals("the area under the page keeps its patch", "28sp", sizeOf(s.lastGood(area, "patch")!!))
            s.rollbackScope(activity)
            assertEquals("22sp", sizeOf(s.lastGood(activity, "patch")!!))
            assertEquals("28sp", sizeOf(s.lastGood(view, "patch")!!))
        } finally {
            root.deleteRecursively()
        }
    }

    @Test fun aPatchThatDoesNotDecodeRollsBackAutomatically() {
        val (s, root) = store()
        try {
            val failure = runCatching { s.applyOrRollback(area, "patch", "not an mvp".toByteArray()) { ViewPatchBinary.decode(it) } }.exceptionOrNull()
            assertTrue(failure is SealedStateStore.RollbackAppliedException)
            assertEquals("28sp", sizeOf(s.lastGood(area, "patch")!!))
        } finally {
            root.deleteRecursively()
        }
    }
}
