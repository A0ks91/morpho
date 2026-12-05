package com.morpho.bench

import androidx.compose.animation.core.MutableTransitionState
import com.morpho.compose.nativeui.NativeSpec
import com.morpho.compose.nativeui.TransitionChild
import com.morpho.compose.nativeui.syncTransitionChildren
import org.junit.Assert.assertEquals
import org.junit.Assume.assumeTrue
import org.junit.Test

/**
 * The slot sync behind `android:animateLayoutChanges`, old against new, on the same input in the same run: the old
 * version searched the current slot list for every child (quadratic, and it hashed whole specs while doing it), the new
 * one looks the slot up in a map built once. Plain JVM, opt-in: MORPHO_BENCH=1.
 */
class TransitionSyncBenchmark {
    private val rounds = 200

    private fun children(n: Int, tag: String): List<NativeSpec> =
        (0 until n).map { i -> NativeSpec.Text(text = "$tag-$i", paddingDp = i.toFloat()) }

    private fun initial(children: List<NativeSpec>): List<TransitionChild> {
        val keys = oldKeys(children)
        return children.mapIndexed { i, c -> TransitionChild(keys[i], c, MutableTransitionState(true)) }
    }

    // The algorithm the renderer used before the change, kept here as the before side of the measurement.
    private fun oldKeys(children: List<NativeSpec>): List<Int> {
        val seen = HashMap<NativeSpec, Int>()
        return children.map { c ->
            val k = seen[c] ?: 0
            seen[c] = k + 1
            c.hashCode() * 31 + k
        }
    }

    private fun oldSync(
        current: List<TransitionChild>,
        children: List<NativeSpec>,
    ): List<TransitionChild> {
        val keys = oldKeys(children)
        val byKey = keys.mapIndexed { i, k -> k to children[i] }.toMap()
        val next =
            keys.map { k ->
                current.find { it.key == k }?.let { TransitionChild(k, byKey.getValue(k), it.visible) }
                    ?: TransitionChild(k, byKey.getValue(k), MutableTransitionState(false).apply { targetState = true })
            }.toMutableList()
        current.forEachIndexed { oldIdx, slot ->
            if (slot.key !in byKey) {
                slot.visible.targetState = false
                next.add(minOf(oldIdx, next.size), slot)
            }
        }
        return next
    }

    private inline fun medianUs(block: () -> Unit): Double {
        repeat(20) { block() }
        val t = DoubleArray(rounds)
        for (r in 0 until rounds) {
            val t0 = System.nanoTime()
            block()
            t[r] = (System.nanoTime() - t0) / 1000.0
        }
        t.sort()
        return t[rounds / 2]
    }

    @Test
    fun run() {
        assumeTrue(System.getenv("MORPHO_BENCH") == "1")
        for (n in intArrayOf(100, 300)) {
            // A container where one child was removed and one added, which is what a state change looks like.
            val before = children(n, "a")
            val after = (children(n, "a").drop(1) + children(1, "b")).toList()
            val current = initial(before)
            assertEquals("both versions agree on the slot count", oldSync(current, after).size, syncTransitionChildren(current, after).size)
            val old = medianUs { oldSync(current, after) }
            val now = medianUs { syncTransitionChildren(current, after) }
            println("MORPHO_TRANSITION children=$n old_us=%.1f new_us=%.1f".format(old, now))
        }
    }
}
