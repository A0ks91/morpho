package com.morpho.core.inflate

import android.content.Context
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.TextView
import com.morpho.core.parser.BlueprintCompiler
import com.morpho.core.parser.MoshiStreamingParser
import com.morpho.core.parser.ViewBlueprint
import com.morpho.core.pool.ViewPool
import com.morpho.core.view.BuiltinAdapters
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotSame
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment

@RunWith(RobolectricTestRunner::class)
class ViewPatcherTest {
    private lateinit var context: Context

    @Before fun setUp() {
        context = RuntimeEnvironment.getApplication()
        BuiltinAdapters.registerAll(context)
        ViewPool.reset()
    }

    private fun bp(json: String): ViewBlueprint =
        BlueprintCompiler().compile(MoshiStreamingParser().parse(json.byteInputStream()))

    private fun layout(title: String, extra: String = "", orientation: String = "vertical") = """
        {"version":1,"root":{"type":"LinearLayout","id":"root","attributes":{"orientation":"$orientation"},
         "children":[
          {"type":"TextView","id":"title","attributes":{"text":"$title"}},
          {"type":"TextView","id":"sub","attributes":{"text":"fixed"}}
          $extra
         ]}}
    """.trimIndent()

    private fun show(json: String): Pair<FrameLayout, ViewBlueprint> {
        val container = FrameLayout(context)
        val b = bp(json)
        container.addView(ViewInflator(context).inflate(b))
        return container to b
    }

    private fun text(view: View, i: Int) = ((view as ViewGroup).getChildAt(i) as TextView).text.toString()

    @Test fun textChangeKeepsEveryViewInstance() {
        val (container, _) = show(layout("one"))
        val root = container.getChildAt(0) as LinearLayout
        val titleView = root.getChildAt(0)
        val subView = root.getChildAt(1)

        val stats = ViewPatcher.Stats()
        val result = ViewPatcher(context).patch(root, bp(layout("two")), stats)

        assertSame(root, result)
        assertSame(titleView, root.getChildAt(0))
        assertSame(subView, root.getChildAt(1))
        assertEquals("two", text(root, 0))
        assertEquals("fixed", text(root, 1))
        assertEquals(0, stats.rebuilt)
    }

    @Test fun addedChildIsAppendedOthersKept() {
        val (container, _) = show(layout("one"))
        val root = container.getChildAt(0) as ViewGroup
        val first = root.getChildAt(0)
        val extra = """,{"type":"TextView","id":"third","attributes":{"text":"new"}}"""
        ViewPatcher(context).patch(root, bp(layout("one", extra)))
        assertEquals(3, root.childCount)
        assertSame(first, root.getChildAt(0))
        assertEquals("new", text(root, 2))
    }

    @Test fun removedChildIsDropped() {
        val extra = """,{"type":"TextView","id":"third","attributes":{"text":"new"}}"""
        val (container, _) = show(layout("one", extra))
        val root = container.getChildAt(0) as ViewGroup
        ViewPatcher(context).patch(root, bp(layout("one")))
        assertEquals(2, root.childCount)
    }

    @Test fun changedChildTypeRebuildsOnlyThatChild() {
        val (container, _) = show(layout("one"))
        val root = container.getChildAt(0) as ViewGroup
        val title = root.getChildAt(0)
        val changed = layout("one").replace(
            """{"type":"TextView","id":"sub","attributes":{"text":"fixed"}}""",
            """{"type":"LinearLayout","id":"sub"}"""
        )
        val result = ViewPatcher(context).patch(root, bp(changed))
        assertSame(root, result)
        assertSame(title, root.getChildAt(0))
        assertNotSame(TextView::class.java, root.getChildAt(1).javaClass)
        assertEquals(LinearLayout::class.java, root.getChildAt(1).javaClass)
    }

    @Test fun rootTypeChangeReturnsNullForFullRebuild() {
        val (container, _) = show(layout("one"))
        val root = container.getChildAt(0)
        val other = bp("""{"version":1,"root":{"type":"FrameLayout","id":"root"}}""")
        assertNull(ViewPatcher(context).patch(root, other))
    }

    @Test fun identicalBlueprintIsSkipped() {
        val b = bp(layout("one"))
        val container = FrameLayout(context)
        container.addView(ViewInflator(context).inflate(b))
        val stats = ViewPatcher.Stats()
        ViewPatcher(context).patch(container.getChildAt(0), b, stats)
        assertEquals(1, stats.skipped)
        assertEquals(0, stats.reused)
    }

    @Test fun viewWithoutAppliedBlueprintIsNotPatched() {
        assertNull(ViewPatcher(context).patch(TextView(context), bp(layout("x"))))
    }

    @Test fun differReportsNoChangeForSeparatelyCompiledIdenticalLayouts() {
        val a = bp(layout("same"))
        val b = bp(layout("same"))
        assertEquals(false, BlueprintDiffer.diff(a, b).attrsChanged)
        assertEquals(false, BlueprintDiffer.diff(a.children[0], b.children[0]).attrsChanged)
        assertEquals(true, BlueprintDiffer.diff(a.children[0], bp(layout("other")).children[0]).attrsChanged)
    }

    @Test fun sameKeySetAcrossDifferentStoresStillPatches() {
        val (container, _) = show(layout("one"))
        val root = container.getChildAt(0) as LinearLayout
        val old = com.morpho.core.inflate.MorphoTags.getAppliedBlueprint(root)!!
        // Same attribute keys, but carried only in packedAttrs instead of attrs/typedAttrs.
        val n = old.attrs.size()
        val keys = IntArray(n) { old.attrs.keyAt(it) }
        val vals = IntArray(n) { i ->
            when (val v = old.attrs.valueAt(i)) {
                is Int -> v
                is Boolean -> if (v) 1 else 0
                is Float -> java.lang.Float.floatToRawIntBits(v)
                else -> 0
            }
        }
        val packedOnly = old.copy(
            attrs = android.util.SparseArray(),
            typedAttrs = null,
            packedAttrs = com.morpho.core.parser.PackedAttributeArray.from(keys, vals),
        )
        val stats = ViewPatcher.Stats()
        assertSame(root, ViewPatcher(context).patch(root, packedOnly, stats))
    }

    @Test fun changedAttributeKeySetReturnsNullForRebuild() {
        val (container, _) = show(layout("one"))
        val root = container.getChildAt(0)
        val changed = bp(layout("one").replace(
            """"orientation":"vertical"""",
            """"orientation":"vertical","padding":8"""
        ))
        assertNull(ViewPatcher(context).patch(root, changed))
    }
}
