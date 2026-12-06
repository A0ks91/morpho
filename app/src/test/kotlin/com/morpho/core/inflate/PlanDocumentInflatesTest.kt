package com.morpho.core.inflate

import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import com.morpho.bench.sampleTree
import com.morpho.core.parser.BlueprintCompiler
import com.morpho.core.parser.MorphoCatalog
import com.morpho.core.parser.PlanDocument
import com.morpho.core.parser.ViewBlueprint
import com.morpho.core.view.BuiltinAdapters
import com.morpho.core.view.ViewFactoryRegistry
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment

/**
 * A version 6 document goes from bytes to views without a tree and without the compiler: the service reads the
 * plan and hands the blueprint straight to the inflator.
 */
@RunWith(RobolectricTestRunner::class)
class PlanDocumentInflatesTest {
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
    }

    @After
    fun tearDown() {
        MorphoCatalog.clear()
        ViewFactoryRegistry.clear()
    }

    private fun service(): LayoutInflationService =
        LayoutInflationService(BlueprintCompiler(), MapCache(), scope = CoroutineScope(Dispatchers.Unconfined))

    @Test
    fun aPlanDocumentIsReadStraightIntoABlueprint() {
        val compiled = BlueprintCompiler().compile(sampleTree(2))
        val parsed = service().parseBlueprint(PlanDocument.encode(compiled).inputStream())
        assertNull(parsed.exceptionOrNull()?.toString(), parsed.exceptionOrNull())
        val back = parsed.getOrThrow()
        assertEquals(compiled.type, back.type)
        assertEquals(compiled.children.size, back.children.size)
        assertEquals(compiled.getAttrCount(), back.getAttrCount())
    }

    @Test
    fun aPlanDocumentInflatesWithoutATree() {
        val compiled = BlueprintCompiler().compile(sampleTree(2))
        val result = service().inflateBlocking(FrameLayout(ctx), PlanDocument.encode(compiled).inputStream())
        val view = (result as? InflationResult.Success)?.view
        assertNotNull("a plan document has to produce a view: $result", view)
        val group = view as ViewGroup
        assertEquals("the root's children come from the plan", compiled.children.size, group.childCount)
        assertEquals("LinearLayout", group.javaClass.simpleName)
    }

    @Test
    fun aTreeDocumentStillInflatesThroughTheCompiler() {
        val result = service().inflateBlocking(FrameLayout(ctx), com.morpho.core.parser.MorphoBinary.encode(sampleTree(2)).inputStream())
        val view = (result as? InflationResult.Success)?.view
        assertNotNull("$result", view)
        assertEquals(2, (view as ViewGroup).childCount)
    }

    @Test
    fun aPlanFromAnotherBuildFailsLoudlyInsteadOfInflatingWrong() {
        val bytes = PlanDocument.encode(BlueprintCompiler().compile(sampleTree(1)))
        MorphoCatalog.clear()
        MorphoCatalog.installAttributes(0x9999, IntArray(attributes.size) { 2048 + it }, attributes.toTypedArray())
        MorphoCatalog.installViewTypes(0x9999, IntArray(types.size) { 1 + it }, types.toTypedArray())
        val result = service().inflateBlocking(FrameLayout(ctx), bytes.inputStream())
        assertTrue("a refused plan must report, got $result", result is InflationResult.Failure)
    }
}
