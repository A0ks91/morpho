package com.morpho.core.benchmark

import android.os.Build
import android.util.Log
import java.util.concurrent.ConcurrentLinkedQueue

public object MorphoProfiler {
    @Volatile private var enabled = false
    private val markers = ConcurrentLinkedQueue<Marker>()
    private val frameTimes = ConcurrentLinkedQueue<Long>()
    private val allocations = ConcurrentLinkedQueue<Long>()
    private var frameStartTime = 0L

    private data class Marker(
        val name: String,
        val startTime: Long,
        val endTime: Long,
        val threadId: Long = currentThreadId(),
    )

    /** Thread.threadId() exists from API 36; older levels fall back to the deprecated Thread.getId(). */
    @Suppress("DEPRECATION")
    private fun currentThreadId(): Long =
        if (android.os.Build.VERSION.SDK_INT >= 36) {
            Thread.currentThread().threadId()
        } else {
            Thread.currentThread().id
        }

    public fun start() {
        enabled = true
    }

    public fun stop() {
        enabled = false
    }

    public fun beginFrame() {
        frameStartTime = System.nanoTime()
    }

    public fun endFrame() {
        if (!enabled) return
        val elapsed = System.nanoTime() - frameStartTime
        frameTimes.add(elapsed)
        if (frameTimes.size > 120) frameTimes.poll()
    }

    public fun mark(
        name: String,
        block: () -> Unit,
    ) {
        if (!enabled) {
            block()
            return
        }
        val start = System.nanoTime()
        block()
        val end = System.nanoTime()
        markers.add(Marker(name, start, end))
        if (markers.size > 1000) markers.poll()
    }

    public fun <T> measure(
        name: String,
        block: () -> T,
    ): T {
        if (!enabled) return block()
        val start = System.nanoTime()
        val result = block()
        val end = System.nanoTime()
        markers.add(Marker(name, start, end))
        if (markers.size > 1000) markers.poll()
        return result
    }

    public fun recordAllocation(bytes: Long) {
        if (!enabled) return
        allocations.add(bytes)
        if (allocations.size > 1000) allocations.poll()
    }

    public fun getMetrics(): ProfilingMetrics {
        val frameDurations = frameTimes.toList()
        val avgFrame = if (frameDurations.isNotEmpty()) frameDurations.average() else 0.0
        val markersList = markers.toList()
        val slowMarkers = markersList.filter { (it.endTime - it.startTime) > 16_000_000 }
        val totalAlloc = allocations.toList().sum()

        return ProfilingMetrics(
            totalFrames = frameDurations.size,
            averageFrameTimeNs = avgFrame.toLong(),
            maxFrameTimeNs = frameDurations.maxOrNull() ?: 0,
            p95FrameTimeNs = if (frameDurations.isEmpty()) 0 else frameDurations.sorted().let { it[(it.size * 0.95).toInt().coerceAtMost(it.size - 1)] },
            jankyFrames = frameDurations.count { it > 16_666_666 },
            markersCollected = markersList.size,
            slowOperations = slowMarkers.size,
            totalAllocationsBytes = totalAlloc,
            avgMarkersPerFrame = if (frameDurations.isNotEmpty()) markersList.size.toDouble() / frameDurations.size else 0.0,
        )
    }

    public fun logMetrics(tag: String = "MorphoProfiler") {
        val m = getMetrics()
        Log.d(tag, "=== Morpho Performance Metrics ===")
        Log.d(tag, "Frames: ${m.totalFrames} | Avg: ${m.averageFrameTimeNs / 1_000_000}ms | Max: ${m.maxFrameTimeNs / 1_000_000}ms")
        Log.d(tag, "P95: ${m.p95FrameTimeNs / 1_000_000}ms | Janky: ${m.jankyFrames}")
        Log.d(tag, "Markers: ${m.markersCollected} | Slow ops: ${m.slowOperations}")
        Log.d(tag, "Total alloc: ${m.totalAllocationsBytes / 1024}KB")
    }

    public fun reset() {
        markers.clear()
        frameTimes.clear()
        allocations.clear()
    }
}

public data class ProfilingMetrics(
    val totalFrames: Int,
    val averageFrameTimeNs: Long,
    val maxFrameTimeNs: Long,
    val p95FrameTimeNs: Long,
    val jankyFrames: Int,
    val markersCollected: Int,
    val slowOperations: Int,
    val totalAllocationsBytes: Long,
    val avgMarkersPerFrame: Double,
)
