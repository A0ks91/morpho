package com.morpho.core.patch

/**
 * Decides when to ask the server for an update again. After each failure the wait doubles (up to [maxMs]);
 * after a success it goes back to [baseMs]. A random part ([jitter], 0..1) spreads many phones apart so they do not all
 * call at the same second. Not thread safe: use it from one thread or guard it.
 */
public class UpdateBackoff
    @JvmOverloads
    public constructor(
        private val baseMs: Long = 60_000L,
        private val maxMs: Long = 3_600_000L,
        private val jitter: Double = 0.2,
        private val random: () -> Double = { Math.random() },
        private val clock: () -> Long = { System.currentTimeMillis() },
    ) {
        init {
            if (!(baseMs > 0 && maxMs >= baseMs)) throw com.morpho.core.error.MorphoException(com.morpho.core.error.MorphoException.Code.ARGUMENT, "Need 0 < baseMs <= maxMs")
            if (jitter !in 0.0..1.0) throw com.morpho.core.error.MorphoException(com.morpho.core.error.MorphoException.Code.ARGUMENT, "jitter must be between 0 and 1")
        }

        private var failures = 0
        private var nextAt = 0L

        /** True when it is time to check again. */
        public fun due(): Boolean = clock() >= nextAt

        /** Milliseconds until the next check (0 when due). */
        public fun waitMs(): Long = (nextAt - clock()).coerceAtLeast(0L)

        public fun onSuccess() {
            failures = 0
            schedule(baseMs)
        }

        public fun onFailure() {
            if (failures < 62) failures++
            val shift = failures - 1
            // baseMs * 2^shift is at most maxMs exactly when baseMs <= maxMs / 2^shift; this never overflows.
            val grown = if (shift >= 62 || baseMs > (maxMs ushr shift)) maxMs else baseMs shl shift
            schedule(grown)
        }

        /** Server asked us to wait (for example a Retry-After header). Never shorter than the normal wait. */
        public fun onRetryAfter(ms: Long) {
            schedule(maxOf(ms.coerceAtLeast(0L), if (failures == 0) baseMs else 0L))
        }

        private fun schedule(ms: Long) {
            val extra = (ms * jitter * random().coerceIn(0.0, 1.0)).toLong()
            nextAt = clock() + ms + extra
        }
    }
