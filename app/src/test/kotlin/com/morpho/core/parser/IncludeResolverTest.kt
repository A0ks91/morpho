package com.morpho.core.parser

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class IncludeResolverTest {
    private fun n(type: String, id: String? = null, attrs: Map<String, Any>? = null, lp: Map<String, Any>? = null, kids: List<LayoutNode>? = null) =
        LayoutNode(type = type, id = id, attributes = attrs, layoutParams = lp, children = kids)

    private val layouts = mapOf(
        "row" to n("LinearLayout", "innerRoot", lp = mapOf("width" to "match_parent", "height" to "wrap_content"), kids = listOf(n("TextView", "t"))),
        "a" to n("FrameLayout", kids = listOf(n("Include", attrs = mapOf("layout" to "@layout/b")))),
        "b" to n("FrameLayout", kids = listOf(n("Include", attrs = mapOf("layout" to "a")))),
        "self" to n("FrameLayout", kids = listOf(n("Include", attrs = mapOf("layout" to "self"))))
    )
    private val load = { name: String -> layouts[name] }

    @Test fun includeIsReplacedAndOverridesIdParamsVisibility() {
        val root = n("LinearLayout", kids = listOf(
            n("Include", id = "mine", attrs = mapOf("layout" to "@layout/row", "visibility" to "invisible"), lp = mapOf("height" to "40dp"))))
        val r = IncludeResolver.expand(root, load)
        val c = r.root.children!!.single()
        assertEquals("LinearLayout", c.type); assertEquals("mine", c.id)
        assertEquals(mapOf("width" to "match_parent", "height" to "40dp"), c.layoutParams)
        assertEquals("invisible", c.attributes!!["visibility"])
        assertEquals("t", c.children!!.single().id)
        assertTrue(r.warnings.isEmpty())
    }

    @Test fun includeKeepsLoadedIdWhenNoOverride() {
        val r = IncludeResolver.expand(n("FrameLayout", kids = listOf(n("Include", attrs = mapOf("layout" to "row")))), load)
        assertEquals("innerRoot", r.root.children!!.single().id)
    }

    @Test fun cyclesStopWithAWarningInsteadOfLooping() {
        val r = IncludeResolver.expand(n("Include", attrs = mapOf("layout" to "a")), load)
        assertTrue(r.warnings.single(), r.warnings.single().contains("cycle"))
        val s = IncludeResolver.expand(n("Include", attrs = mapOf("layout" to "self")), load)
        assertTrue(s.warnings.single().contains("cycle"))
    }

    @Test fun missingAndBlankReferencesNeverThrow() {
        val r = IncludeResolver.expand(n("FrameLayout", kids = listOf(
            n("Include", attrs = mapOf("layout" to "nope")), n("Include"))), { throw IllegalStateException("io") })
        assertEquals(2, r.warnings.size)
        assertEquals(listOf("FrameLayout", "FrameLayout"), r.root.children!!.map { it.type })
    }

    @Test fun deepChainsAreCapped() {
        val chain = (0..40).associate { "l$it" to n("FrameLayout", kids = listOf(n("Include", attrs = mapOf("layout" to "l${it + 1}")))) }
        val r = IncludeResolver.expand(n("Include", attrs = mapOf("layout" to "l0")), { chain[it] })
        assertTrue(r.warnings.single().contains("deeper"))
    }

    @Test fun viewStubStaysLazyAndHidden() {
        val r = IncludeResolver.expand(n("LinearLayout", kids = listOf(
            n("ViewStub", id = "stub", attrs = mapOf("layout" to "@layout/row"), lp = mapOf("width" to "match_parent")))), load)
        val s = r.root.children!!.single()
        assertEquals("FrameLayout", s.type); assertEquals("stub", s.id)
        assertEquals("gone", s.attributes!!["visibility"])
        assertEquals(IncludeResolver.STUB_TAG_PREFIX + "row", s.attributes!!["tag"])
        assertEquals("match_parent", s.layoutParams!!["width"])
    }

    @Test fun fragmentBecomesATaggedContainer() {
        val r = IncludeResolver.expand(n("Fragment", id = "host", attrs = mapOf("name" to "com.app.HomeFragment")), load)
        assertEquals("FrameLayout", r.root.type); assertEquals("host", r.root.id)
        assertEquals(IncludeResolver.FRAGMENT_TAG_PREFIX + "com.app.HomeFragment", r.root.attributes!!["tag"])
    }

    @Test fun treesWithoutSpecialNodesAreReturnedAsIs() {
        val t = n("LinearLayout", kids = listOf(n("TextView")))
        assertTrue(!IncludeResolver.needsExpansion(t))
        assertTrue(IncludeResolver.expand(t, load).root === t)
    }

    @Test fun hostileFanOutStopsAtTheIncludeBudget() {
        // 12 levels, each holding 10 includes of the next: 10^12 nodes if unchecked.
        val fan = (0 until 12).associate { i ->
            "l$i" to n("FrameLayout", kids = (0 until 10).map { n("Include", attrs = mapOf("layout" to "l${i + 1}")) })
        } + ("l12" to n("TextView"))
        val r = IncludeResolver.expand(n("FrameLayout", kids = listOf(n("Include", attrs = mapOf("layout" to "l0")))), { fan[it] })
        assertTrue(r.warnings.any { it.contains("includes") })
        fun count(x: LayoutNode): Int = 1 + (x.children?.sumOf { count(it) } ?: 0)
        assertTrue(count(r.root) < 50_000)
    }
}
