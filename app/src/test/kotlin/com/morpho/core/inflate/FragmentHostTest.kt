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
}
