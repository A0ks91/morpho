package com.morpho.core.inflate

import android.widget.FrameLayout
import com.morpho.bench.sampleTree
import com.morpho.core.parser.BlueprintCompiler
import com.morpho.core.parser.MorphoCatalog
import com.morpho.core.parser.PlanDocument
import com.morpho.core.parser.ViewBlueprint
import com.morpho.core.startup.MorphoStartup
import com.morpho.core.view.BuiltinAdapters
import com.morpho.core.view.ViewFactoryRegistry
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import org.junit.After
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.shadows.ShadowLog

/**
 * The service's cold-start line, which is the evidence item 24 needs: what a first open spends, phase by phase, and
 * what a second open of the same document spends instead. Every span is off unless [MorphoStartup] is enabled, so this
 * test turns it on and reads the log back.
 */
@RunWith(RobolectricTestRunner::class)
class ServiceColdStartSpansTest {
    private val attributes = listOf("text", "textSize", "orientation", "padding", "background", "marginBottom")
    private val types = listOf("LinearLayout", "TextView", "Button")
    private val ctx get() = RuntimeEnvironment.getApplication()

    private class MapCache : BlueprintCache {
        val map = HashMap<String, ViewBlueprint>()

        override fun get(key: String) = map[key]

        override fun put(
            key: String,
            blueprint: ViewBlueprint,
        ) {
            map[key] = blueprint
        }

        override fun contains(key: String) = map.containsKey(key)

        override fun clear() = map.clear()
    }

    @Before
    fun setUp() {
        ViewFactoryRegistry.clear()
        BuiltinAdapters.registerAll(ctx)
        MorphoCatalog.installAttributes(0x51A7, IntArray(attributes.size) { 2048 + it }, attributes.toTypedArray())
        MorphoCatalog.installViewTypes(0x51A7, IntArray(types.size) { 1 + it }, types.toTypedArray())
        ShadowLog.clear()
        MorphoStartup.enabled = true
    }

    @After
    fun tearDown() {
        MorphoStartup.enabled = false
        MorphoCatalog.clear()
        ViewFactoryRegistry.clear()
    }

    private fun service(): LayoutInflationService =
        LayoutInflationService(BlueprintCompiler(), MapCache(), scope = CoroutineScope(Dispatchers.Unconfined))

    /** The view build is posted to the main dispatcher, so the looper has to run before the log is read. */
    private fun settle() {
        shadowOf(android.os.Looper.getMainLooper()).idle()
    }

    private fun lines(): List<String> =
        ShadowLog.getLogsForTag(MorphoStartup.TAG).map { it.msg }

    @Test
    fun aFirstOpenAndASecondOpenLeaveTheirPhasesInTheLog() {
        val bytes = PlanDocument.encode(BlueprintCompiler().compile(sampleTree(4)))
        val service = service()
        val container = FrameLayout(ctx)

        service.inflateAsync(container, bytes.inputStream(), cacheKey = "screen", onComplete = {})
        settle()
        val cold = lines()
        println("COLDSTART first open: $cold")
        assertTrue("a first open reads the document", cold.any { it.startsWith("read-bytes took") })
        assertTrue("a plan document is decoded, not compiled", cold.any { it.startsWith("plan-decode took") })
        assertTrue("the views are built", cold.any { it.startsWith("build-views took") })
        assertTrue("a first open misses the cache", cold.any { it.startsWith("cache-miss") })
        assertTrue("a plan document never runs the tree compiler", cold.none { it.startsWith("compile took") })

        ShadowLog.clear()
        service.inflateAsync(container, bytes.inputStream(), cacheKey = "screen", onComplete = {})
        settle()
        val warm = lines()
        println("COLDSTART second open: $warm")
        assertTrue("a second open hits the cache", warm.any { it.startsWith("cache-hit") })
        assertTrue("a second open decodes nothing", warm.none { it.startsWith("plan-decode took") })
        assertTrue("a second open still builds views", warm.any { it.startsWith("build-views took") })
    }

    @Test
    fun theNodeCountIsLoggedWithTheScreen() {
        val root = BlueprintCompiler().compile(sampleTree(4))
        val bytes = PlanDocument.encode(root)
        service().inflateAsync(FrameLayout(ctx), bytes.inputStream(), cacheKey = "screen", onComplete = {})
        val nodes = lines().firstOrNull { it.startsWith("plan-nodes = ") }
        println("COLDSTART nodes line: $nodes")
        assertTrue("the node count is on the cold-start line", nodes != null)
        assertTrue(
            "the count is the tree's: $nodes against ${count(root)}",
            nodes!!.removePrefix("plan-nodes = ").substringBefore(" ") == count(root).toString(),
        )
    }

    private fun count(frame: com.morpho.core.parser.ViewFrame): Int {
        var n = 1
        for (child in frame.children) n += count(child)
        return n
    }
}
