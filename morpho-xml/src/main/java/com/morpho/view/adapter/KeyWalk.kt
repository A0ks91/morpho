package com.morpho.view.adapter

import com.morpho.core.parser.ViewFrame
import com.morpho.core.pool.ThreadLocalBuffers

/**
 * Walks a node's attribute keys in the apply path without allocating an `IntArray` per node.
 *
 * `ViewFrame.attrKeys()` allocates two arrays per call (the capacity buffer and the trimmed copy), and the apply path
 * called it once per node per pass. This walks the node's own stores through [ViewFrame.collectKeys] into a reused
 * thread-local buffer instead.
 *
 * Reentrancy: a row can inflate, and that inner inflate applies its own nodes on the same thread, which would
 * overwrite the buffer the outer loop is still reading. The depth guard falls back to a private copy in that case,
 * so the fast path is the common one and correctness does not depend on rows being simple.
 */
@com.morpho.annot.MorphoInternalApi
public object KeyWalk {
    @PublishedApi internal val depth: ThreadLocal<Int> = ThreadLocal.withInitial { 0 }

    public inline fun forEach(
        frame: ViewFrame,
        body: (key: Int) -> Unit,
    ) {
        val d = depth.get()!!
        if (d != 0) {
            val keys = frame.attrKeys()
            for (i in keys.indices) body(keys[i])
            return
        }
        depth.set(1)
        try {
            val buf = ThreadLocalBuffers.intArray(frame.keyCapacity())
            val n = frame.collectKeys(buf, 0)
            for (i in 0 until n) body(buf[i])
        } finally {
            depth.set(0)
        }
    }
}
