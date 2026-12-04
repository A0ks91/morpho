package com.morpho.core.startup

import android.os.Process
import android.os.SystemClock
import android.util.Log

/**
 * Startup phase timestamps, printed as one logcat line per phase.
 *
 * Off unless enabled, so a normal app pays one volatile read. When it is on, every mark prints the
 * phase, the milliseconds since process start and, for a span, the milliseconds the phase took.
 * That is enough to tell a slow generated-catalog init from a slow parse or a slow first draw
 * without a benchmark harness.
 */
public object MorphoStartup {
    public const val TAG: String = "MORPHO_STARTUP"

    @Volatile
    public var enabled: Boolean = false

    /** Uptime at process start; 0 on platforms without it, in which case marks use a zero origin. */
    private val processStart: Long =
        try {
            Process.getStartUptimeMillis()
        } catch (e: Throwable) {
            0L
        }

    private val origin: Long = if (processStart > 0L) processStart else SystemClock.uptimeMillis()

    /** Milliseconds since process start, the number every line is measured against. */
    public fun sinceProcessStart(): Long = SystemClock.uptimeMillis() - origin

    /** Records a phase boundary: "phase at +Nms". */
    public fun mark(phase: String) {
        if (!enabled) return
        Log.i(TAG, "$phase at +${sinceProcessStart()}ms")
    }

    /** Records a finished span: "phase took Nms (ends at +Mms)". */
    public fun span(
        phase: String,
        startedAtMs: Long,
    ) {
        if (!enabled) return
        val end = SystemClock.uptimeMillis()
        Log.i(TAG, "$phase took ${end - startedAtMs}ms (ends at +${sinceProcessStart()}ms)")
    }

    /** Records a value that is not a duration, such as a hold budget or a byte count. */
    public fun value(
        label: String,
        value: Long,
    ) {
        if (!enabled) return
        Log.i(TAG, "$label = $value (at +${sinceProcessStart()}ms)")
    }
}
