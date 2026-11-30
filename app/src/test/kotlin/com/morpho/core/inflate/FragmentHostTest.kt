package com.morpho.core.inflate

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.TextView
import androidx.fragment.app.Fragment
import androidx.fragment.app.FragmentActivity
import com.morpho.api.Morpho
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner

class HostedFragment : Fragment() {
    override fun onCreateView(i: LayoutInflater, c: ViewGroup?, s: Bundle?): View = TextView(requireContext()).also { it.text = "hosted" }
}

@RunWith(RobolectricTestRunner::class)
class FragmentHostTest {
    private fun tree(activity: FragmentActivity, cls: String): ViewGroup {
        val root = FrameLayout(activity)
        activity.setContentView(root)
        Morpho.initialize(activity)
        Morpho.inflateSync(root, """{"version":1,"root":{"type":"LinearLayout","children":[
            {"type":"Fragment","id":"host","attributes":{"name":"$cls"}},{"type":"TextView"}]}}""".byteInputStream()).getOrThrow()
        return root
    }

    @Test fun fragmentIsCreatedAndAttachedFromTheTag() {
        val a = Robolectric.buildActivity(FragmentActivity::class.java).setup().get()
        val root = tree(a, HostedFragment::class.java.name)
        val r = Morpho.attachFragments(root, a)
        assertEquals(1, r.size); assertTrue(r[0].exceptionOrNull().toString(), r[0].isSuccess)
        val slot = FragmentHost.slots(root).single().first
        val frag = a.supportFragmentManager.findFragmentById(slot.id)
        assertTrue(frag is HostedFragment)
        assertEquals("hosted", (slot.getChildAt(0) as TextView).text.toString())
        // A second call finds the fragment already there and does not add another.
        assertTrue(Morpho.attachFragments(root, a)[0].isSuccess)
        assertEquals(1, a.supportFragmentManager.fragments.size)
    }

    @Test fun fragmentContainerViewWithANameHostsTheFragment() {
        val a = Robolectric.buildActivity(FragmentActivity::class.java).setup().get()
        val root = FrameLayout(a)
        a.setContentView(root)
        Morpho.initialize(a)
        Morpho.inflateSync(root, """{"version":1,"root":{"type":"LinearLayout","children":[
            {"type":"FragmentContainerView","id":"host","attributes":{"name":"${HostedFragment::class.java.name}"}},
            {"type":"FragmentContainerView","id":"bare"}]}}""".byteInputStream()).getOrThrow()
        val r = Morpho.attachFragments(root, a)
        assertEquals(1, r.size); assertTrue(r[0].exceptionOrNull().toString(), r[0].isSuccess)
        val slot = FragmentHost.slots(root).single().first
        assertEquals("hosted", (slot.getChildAt(0) as TextView).text.toString())
        // The nameless one is still a FragmentContainerView, left empty.
        assertEquals(1, a.supportFragmentManager.fragments.size)
    }

    @Test fun unknownClassFailsSoftly() {
        val a = Robolectric.buildActivity(FragmentActivity::class.java).setup().get()
        val r = Morpho.attachFragments(tree(a, "com.nope.Missing"), a)
        assertEquals(1, r.size); assertTrue(r[0].isFailure)
    }

    @Test fun plainActivityFailsSoftly() {
        val a = Robolectric.buildActivity(android.app.Activity::class.java).setup().get()
        val root = FrameLayout(a)
        Morpho.initialize(a)
        Morpho.inflateSync(root, """{"version":1,"root":{"type":"LinearLayout","children":[
            {"type":"Fragment","attributes":{"name":"x.Y"}},{"type":"TextView"}]}}""".byteInputStream()).getOrThrow()
        assertTrue(Morpho.attachFragments(root, a).single().isFailure)
    }

    @Test fun treeWithoutFragmentsIsANoOp() {
        val a = Robolectric.buildActivity(FragmentActivity::class.java).setup().get()
        assertTrue(Morpho.attachFragments(FrameLayout(a), a).isEmpty())
    }

    private fun treeUnnamed(activity: FragmentActivity, cls: String): ViewGroup {
        val root = FrameLayout(activity)
        activity.setContentView(root)
        Morpho.initialize(activity)
        Morpho.inflateSync(root, """{"version":1,"root":{"type":"LinearLayout","children":[
            {"type":"Fragment","attributes":{"name":"$cls"}},{"type":"TextView"}]}}""".byteInputStream()).getOrThrow()
        return root
    }

    @Test fun namedFragmentSurvivesAConfigChange() {
        val c = Robolectric.buildActivity(FragmentActivity::class.java).setup()
        Morpho.attachFragments(tree(c.get(), HostedFragment::class.java.name), c.get())
        c.recreate()
        val a2 = c.get()
        val root2 = tree(a2, HostedFragment::class.java.name)
        assertTrue(Morpho.attachFragments(root2, a2).single().isSuccess)
        assertEquals("exactly one fragment after recreation", 1, a2.supportFragmentManager.fragments.size)
        assertEquals("hosted", (FragmentHost.slots(root2).single().first.getChildAt(0) as TextView).text.toString())
    }

    @Test fun unnamedFragmentSurvivesAConfigChange() {
        val c = Robolectric.buildActivity(FragmentActivity::class.java).setup()
        Morpho.attachFragments(treeUnnamed(c.get(), HostedFragment::class.java.name), c.get())
        c.recreate()
        val a2 = c.get()
        val root2 = treeUnnamed(a2, HostedFragment::class.java.name)
        assertTrue(Morpho.attachFragments(root2, a2).single().isSuccess)
        assertEquals("exactly one fragment after recreation", 1, a2.supportFragmentManager.fragments.size)
        assertEquals("hosted", (FragmentHost.slots(root2).single().first.getChildAt(0) as TextView).text.toString())
    }

    @Test fun fragmentLifecycleReachesResumedAndDestroysWithTheActivity() {
        val c = Robolectric.buildActivity(FragmentActivity::class.java).setup()
        val a = c.get()
        Morpho.attachFragments(tree(a, HostedFragment::class.java.name), a)
        val f = a.supportFragmentManager.fragments.single()
        assertEquals(androidx.lifecycle.Lifecycle.State.RESUMED, f.lifecycle.currentState)
        c.pause().stop().destroy()
        assertTrue("fragment is removed with its activity", !f.isAdded)
    }

    @Test fun twoSlotsOfTheSameClassGetTwoFragments() {
        val a = Robolectric.buildActivity(FragmentActivity::class.java).setup().get()
        val root = FrameLayout(a); a.setContentView(root); Morpho.initialize(a)
        val cls = HostedFragment::class.java.name
        Morpho.inflateSync(root, """{"version":1,"root":{"type":"LinearLayout","children":[
            {"type":"Fragment","attributes":{"name":"$cls"}},{"type":"Fragment","attributes":{"name":"$cls"}}]}}""".byteInputStream()).getOrThrow()
        val r = Morpho.attachFragments(root, a)
        assertEquals(2, r.size); assertTrue(r.all { it.isSuccess })
        assertEquals(2, a.supportFragmentManager.fragments.size)
    }
}
