package com.morpho.core.inflate

/**
 * Where an open spends its time, per view class and per stage. Off by default: production pays one boolean read per
 * stage, and nothing is allocated or recorded until [enabled] is set.
 *
 * The construct path is 99.8% of an open, and its cost is not spread evenly: a nine-node login screen costs 40% of a
 * 121-node tree, so the weight is in particular widgets. This is the instrument that says which ones.
 */
public object InflateProfile {
    public const val ACQUIRE: Int = 0
    public const val APPLY: Int = 1
    public const val STATE: Int = 2
    public const val INTERACT: Int = 3
    public const val A11Y: Int = 4
    public const val CHILDREN: Int = 5
    public const val STAGES: Int = 6

    public val stageNames: Array<String> = arrayOf("acquire", "apply", "state", "interact", "a11y", "children")

    @JvmField public var enabled: Boolean = false

    private val nanos = HashMap<String, LongArray>()
    private val nodes = HashMap<String, Int>()
    private val reused = HashMap<String, Int>()

    /** Nodes that came back from the pool already showing this exact node, so their subtree was skipped. */
    public fun countReused(type: String) {
        reused[type] = (reused[type] ?: 0) + 1
    }

    public fun reset() {
        nanos.clear()
        nodes.clear()
        reused.clear()
    }

    public fun add(
        type: String,
        stage: Int,
        ns: Long,
    ) {
        val row = nanos.getOrPut(type) { LongArray(STAGES) }
        row[stage] += ns
    }

    public fun countNode(type: String) {
        nodes[type] = (nodes[type] ?: 0) + 1
    }

    /** One line per view class, heaviest first: node count, total microseconds, then each stage's share. */
    public fun report(limit: Int = 10): String {
        val rows =
            nanos.entries
                .map { (type, row) -> Triple(type, row, row.sum()) }
                .sortedByDescending { it.third }
                .take(limit)
        val out = StringBuilder()
        for ((type, row, total) in rows) {
            out.append(type).append(" nodes=").append(nodes[type] ?: 0)
            out.append(" reused=").append(reused[type] ?: 0)
            out.append(" total=").append(total / 1000).append("us")
            for (s in 0 until STAGES) {
                if (row[s] == 0L) continue
                out.append(' ').append(stageNames[s]).append('=').append(row[s] / 1000).append("us")
            }
            out.append('\n')
        }
        return out.toString()
    }
}
