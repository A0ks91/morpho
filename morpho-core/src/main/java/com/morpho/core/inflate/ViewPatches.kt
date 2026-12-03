package com.morpho.core.inflate

import com.morpho.core.patch.ViewOp
import com.morpho.core.patch.ViewOpStatus
import com.morpho.core.patch.ViewPatcher
import com.morpho.core.parser.LayoutNode

/**
 * The runtime registry of view-level layout patches, keyed by layout name (the same name used as the
 * cacheKey when inflating, or the include/LayoutSources name). The update client (morpho-update) fills
 * this from manifest `layoutPatches` entries; every render path (XML views and Compose) applies the
 * registered ops right after parsing, so a patched layout renders changed everywhere it appears.
 *
 * A registered patch makes cached and precompiled blueprints of that layout stale: reads consult
 * [generation], which bumps on every change, and precompiled roots are re-parsed while a patch targets
 * them. Patches never throw at render time; an op that finds no target is logged and skipped.
 */
public object ViewPatches {
    @Volatile private var patches: Map<String, List<ViewOp>> = emptyMap()

    /** Bumps on every registry change; blueprint caches compare against it. */
    @Volatile public var generation: Int = 0
        private set

    /** Registers [ops] for [layout], replacing any patch already registered under that name. */
    public fun register(
        layout: String,
        ops: List<ViewOp>,
    ) {
        patches = patches + (layout to ops.toList())
        generation++
    }

    /** Drops the patch for [layout], if any. */
    public fun unregister(layout: String) {
        if (patches.containsKey(layout)) {
            patches = patches - layout
            generation++
        }
    }

    /** Drops every registered patch. */
    public fun clear() {
        if (patches.isNotEmpty()) {
            patches = emptyMap()
            generation++
        }
    }

    /** The ops registered for [layout], or null. */
    public fun patch(layout: String): List<ViewOp>? = patches[layout]

    /** Applies the patch registered for [layout] to [node]; returns [node] itself when there is none. */
    public fun apply(
        layout: String?,
        node: LayoutNode,
    ): LayoutNode {
        val ops = layout?.let { patches[it] } ?: return node
        if (ops.isEmpty()) return node
        val result = ViewPatcher.apply(node, ops)
        for (report in result.reports) {
            if (report.status != ViewOpStatus.APPLIED) {
                android.util.Log.w("Morpho", "View patch on \"$layout\" skipped an op on \"${report.op.target}\": ${report.status} ${report.detail}")
            }
        }
        return result.root
    }
}
