package com.morpho.core.patch

import com.morpho.core.parser.LayoutNode
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Test

/** Tree-level view ops: set attributes, replace and remove, targeted by id or child path. */
class ViewPatcherTest {

    private fun leaf(
        type: String,
        id: String? = null,
        attrs: Map<String, Any>? = null,
        layoutParams: Map<String, Any>? = null,
    ) = LayoutNode(type = type, id = id, attributes = attrs, layoutParams = layoutParams)

    private fun tree(): LayoutNode =
        LayoutNode(
            type = "LinearLayout",
            id = "root",
            children =
                listOf(
                    leaf("TextView", "title", mapOf("text" to "Hello", "textSize" to "14sp"), mapOf("layout_width" to "match_parent")),
                    LayoutNode(
                        type = "FrameLayout",
                        id = "box",
                        children = listOf(leaf("Button", "go", mapOf("text" to "Go"))),
                    ),
                    leaf("TextView", "footer", mapOf("text" to "Old")),
                ),
        )

    @Test fun setByIdMergesAttributesAndLayoutParams() {
        val r = ViewPatcher.apply(tree(), listOf(ViewOp.Set("id:title", attrs = mapOf("text" to "Hi"), layoutParams = mapOf("layout_height" to "wrap_content"))))
        assertEquals(1, r.appliedCount)
        val title = r.root.children!![0]
        assertEquals(mapOf("text" to "Hi", "textSize" to "14sp"), title.attributes)
        assertEquals(mapOf("layout_width" to "match_parent", "layout_height" to "wrap_content"), title.layoutParams)
    }

    @Test fun hashIdAliasWorks() {
        val r = ViewPatcher.apply(tree(), listOf(ViewOp.Set("#go", attrs = mapOf("enabled" to false))))
        val go = r.root.children!![1].children!![0]
        assertEquals(false to "Go", go.attributes!!["enabled"] to go.attributes!!["text"])
    }

    @Test fun nullValueRemovesTheKey() {
        val r = ViewPatcher.apply(tree(), listOf(ViewOp.Set("id:title", attrs = mapOf("textSize" to null))))
        assertEquals(mapOf("text" to "Hello"), r.root.children!![0].attributes)
    }

    @Test fun setByChildPath() {
        val r = ViewPatcher.apply(tree(), listOf(ViewOp.Set("1/0", attrs = mapOf("text" to "Stop"))))
        assertEquals("Stop", r.root.children!![1].children!![0].attributes!!["text"])
    }

    @Test fun setOnRoot() {
        val r = ViewPatcher.apply(tree(), listOf(ViewOp.Set("root", attrs = mapOf("background" to "#fff"))))
        assertEquals("#fff", r.root.attributes!!["background"])
    }

    @Test fun removeById() {
        val r = ViewPatcher.apply(tree(), listOf(ViewOp.Remove("id:footer")))
        assertEquals(1, r.appliedCount)
        assertEquals(listOf("title", "box"), r.root.children!!.map { it.id })
    }

    @Test fun removeNestedByPath() {
        val r = ViewPatcher.apply(tree(), listOf(ViewOp.Remove("path:1/0")))
        assertEquals(0, r.root.children!![1].children!!.size)
    }

    @Test fun removeRootIsRejected() {
        val t = tree()
        val r = ViewPatcher.apply(t, listOf(ViewOp.Remove("root")))
        assertEquals(ViewOpStatus.INVALID_OP, r.reports[0].status)
        assertEquals(0, r.appliedCount)
    }

    @Test fun replaceSwapsTheSubtreeAndInheritsLayoutParams() {
        val replacement = leaf("ImageView", "hero", mapOf("src" to "@drawable/x"))
        val r = ViewPatcher.apply(tree(), listOf(ViewOp.Replace("id:title", replacement)))
        val swapped = r.root.children!![0]
        assertEquals("ImageView", swapped.type)
        assertEquals("hero", swapped.id)
        assertEquals(mapOf("layout_width" to "match_parent"), swapped.layoutParams)
    }

    @Test fun replaceWithOwnLayoutParamsKeepsThem() {
        val replacement = leaf("ImageView", layoutParams = mapOf("layout_width" to "48dp"))
        val r = ViewPatcher.apply(tree(), listOf(ViewOp.Replace("id:title", replacement)))
        assertEquals(mapOf("layout_width" to "48dp"), r.root.children!![0].layoutParams)
    }

    @Test fun replaceRoot() {
        val r = ViewPatcher.apply(tree(), listOf(ViewOp.Replace("root", leaf("ScrollView", "scrolled"))))
        assertEquals("ScrollView", r.root.type)
    }

    @Test fun missingTargetSkipsOnlyThatOp() {
        val r =
            ViewPatcher.apply(
                tree(),
                listOf(
                    ViewOp.Set("id:ghost", attrs = mapOf("text" to "x")),
                    ViewOp.Set("id:footer", attrs = mapOf("text" to "New")),
                ),
            )
        assertEquals(ViewOpStatus.TARGET_NOT_FOUND, r.reports[0].status)
        assertEquals(ViewOpStatus.APPLIED, r.reports[1].status)
        assertEquals("New", r.root.children!![2].attributes!!["text"])
        assertEquals(1, r.appliedCount)
    }

    @Test fun outOfRangePathIsNotFound() {
        val r = ViewPatcher.apply(tree(), listOf(ViewOp.Remove("9/9")))
        assertEquals(ViewOpStatus.TARGET_NOT_FOUND, r.reports[0].status)
    }

    @Test fun garbageTargetIsNotFound() {
        val r = ViewPatcher.apply(tree(), listOf(ViewOp.Remove("not-a-target")))
        assertEquals(ViewOpStatus.TARGET_NOT_FOUND, r.reports[0].status)
    }

    @Test fun opsApplyInOrderEachSeeingThePreviousResult() {
        val r =
            ViewPatcher.apply(
                tree(),
                listOf(
                    ViewOp.Replace("id:box", leaf("TextView", "renamed", mapOf("text" to "A"))),
                    ViewOp.Set("id:renamed", attrs = mapOf("text" to "B")),
                ),
            )
        assertEquals(2, r.appliedCount)
        assertEquals("B", r.root.children!![1].attributes!!["text"])
    }

    @Test fun inputTreeIsNeverMutated() {
        val t = tree()
        val before = t.toString()
        ViewPatcher.apply(t, listOf(ViewOp.Remove("id:footer"), ViewOp.Set("id:title", attrs = mapOf("text" to "Z"))))
        assertEquals(before, t.toString())
    }

    @Test fun noOpsReturnsTheSameInstance() {
        val t = tree()
        assertSame(t, ViewPatcher.apply(t, emptyList()).root)
    }

    @Test fun replaceCarriesOverOldAttributes() {
        val r = ViewPatcher.apply(tree(), listOf(ViewOp.Replace("id:title", leaf("ImageView", attrs = mapOf("src" to "@drawable/x")))))
        val swapped = r.root.children!![0]
        // The op's own attribute plus everything the old view had.
        assertEquals(mapOf("src" to "@drawable/x", "text" to "Hello", "textSize" to "14sp"), swapped.attributes)
    }

    @Test fun replaceOpsOwnAttributesWinOverCarriedOnes() {
        val r = ViewPatcher.apply(tree(), listOf(ViewOp.Replace("id:title", leaf("TextView", attrs = mapOf("text" to "New")))))
        assertEquals(mapOf("text" to "New", "textSize" to "14sp"), r.root.children!![0].attributes)
    }

    @Test fun replaceWithoutAnIdKeepsTheOldViewsId() {
        val r = ViewPatcher.apply(tree(), listOf(ViewOp.Replace("id:title", leaf("ImageView"))))
        assertEquals("title", r.root.children!![0].id)
    }

    @Test fun replaceOnRootCarriesTheRootIdAndAttributes() {
        val t = tree().copy(attributes = mapOf("padding" to 16))
        val r = ViewPatcher.apply(t, listOf(ViewOp.Replace("root", leaf("ScrollView"))))
        assertEquals("ScrollView", r.root.type)
        assertEquals("root", r.root.id)
        assertEquals(mapOf("padding" to 16), r.root.attributes)
    }

    @Test fun replaceNeverCarriesChildren() {
        val r = ViewPatcher.apply(tree(), listOf(ViewOp.Replace("id:box", leaf("TextView"))))
        val swapped = r.root.children!![1]
        assertEquals("box", swapped.id)
        assertNull(swapped.children)
    }

    @Test fun replaceCarriesAttributesIntoANestedTarget() {
        val r = ViewPatcher.apply(tree(), listOf(ViewOp.Replace("id:go", leaf("ImageView"))))
        // The old button had attributes; the result carries them.
        assertEquals(mapOf("text" to "Go"), r.root.children!![1].children!![0].attributes)
    }

    @Test fun idLookupStaysCorrectAfterRemoveShiftsSiblings() {
        val t = LayoutNode(
            type = "LinearLayout",
            id = "root",
            children = listOf(
                leaf("TextView", "a", mapOf("text" to "A")),
                leaf("TextView", "b", mapOf("text" to "B")),
                leaf("TextView", "c", mapOf("text" to "C")),
                leaf("TextView", "d", mapOf("text" to "D")),
            ),
        )
        // The first op builds the index; the removal then shifts d from child 3 to child 2.
        val r = ViewPatcher.apply(
            t,
            listOf(
                ViewOp.Set("id:a", attrs = mapOf("seen" to true)),
                ViewOp.Remove("id:b"),
                ViewOp.Set("id:d", attrs = mapOf("text" to "D2")),
            ),
        )
        assertEquals(3, r.appliedCount)
        val texts = r.root.children!!.map { it.id to it.attributes?.get("text") }
        assertEquals(listOf("a" to "A", "c" to "C", "d" to "D2"), texts)
    }

    @Test fun idLookupFindsIdsInsideAReplacement() {
        val r = ViewPatcher.apply(
            tree(),
            listOf(
                ViewOp.Set("id:title", attrs = mapOf("seen" to true)),
                ViewOp.Replace("id:box", LayoutNode(type = "FrameLayout", id = "box2", children = listOf(leaf("Button", "inner", mapOf("text" to "In"))))),
                ViewOp.Set("id:inner", attrs = mapOf("text" to "In2")),
            ),
        )
        assertEquals(3, r.appliedCount)
        val box2 = r.root.children!![1]
        assertEquals("box2", box2.id)
        assertEquals("In2", box2.children!![0].attributes?.get("text"))
    }

    @Test fun idFromReplacedSubtreeIsGone() {
        val r = ViewPatcher.apply(
            tree(),
            listOf(
                ViewOp.Set("id:go", attrs = mapOf("seen" to true)),
                ViewOp.Replace("id:box", leaf("Button", "fresh")),
                ViewOp.Set("id:go", attrs = mapOf("text" to "Ghost")),
            ),
        )
        assertEquals(ViewOpStatus.APPLIED, r.reports[0].status)
        assertEquals(ViewOpStatus.APPLIED, r.reports[1].status)
        assertEquals(ViewOpStatus.TARGET_NOT_FOUND, r.reports[2].status)
    }

    @Test fun duplicateIdFallsBackToAFreshWalk() {
        val t = LayoutNode(
            type = "LinearLayout",
            id = "root",
            children = listOf(
                LayoutNode(type = "FrameLayout", id = "branchA", children = listOf(leaf("TextView", "dup", mapOf("text" to "one")))),
                leaf("TextView", "dup", mapOf("text" to "two")),
            ),
        )
        val r = ViewPatcher.apply(
            t,
            listOf(
                ViewOp.Set("id:dup", attrs = mapOf("text" to "first")),
                ViewOp.Remove("id:branchA"),
                ViewOp.Set("id:dup", attrs = mapOf("text" to "second")),
            ),
        )
        assertEquals(3, r.appliedCount)
        // The first dup took the first set; after its branch is removed, the surviving dup takes the next.
        assertEquals(1, r.root.children!!.size)
        assertEquals("second", r.root.children!![0].attributes?.get("text"))
    }

    @Test fun replaceIntroducingAnExistingIdResolvesFirstOccurrence() {
        val t = LayoutNode(
            type = "LinearLayout",
            id = "root",
            children = listOf(
                LayoutNode(type = "FrameLayout", id = "slot", children = listOf(leaf("TextView", "y"))),
                leaf("TextView", "x", mapOf("text" to "late")),
            ),
        )
        val r = ViewPatcher.apply(
            t,
            listOf(
                ViewOp.Set("id:y", attrs = mapOf("seen" to true)),
                ViewOp.Replace("id:slot", LayoutNode(type = "FrameLayout", id = "slot2", children = listOf(leaf("TextView", "x", mapOf("text" to "early"))))),
                ViewOp.Set("id:x", attrs = mapOf("text" to "hit")),
            ),
        )
        assertEquals(3, r.appliedCount)
        // The replacement's x now comes first in depth-first order, so it takes the set.
        assertEquals("hit", r.root.children!![0].children!![0].attributes?.get("text"))
        assertEquals("late", r.root.children!![1].attributes?.get("text"))
    }

    @Test fun emptyAttributesAfterRemovalBecomeNull() {
        val r = ViewPatcher.apply(tree(), listOf(ViewOp.Set("id:go", attrs = mapOf("text" to null))))
        assertNull(r.root.children!![1].children!![0].attributes)
    }
}
