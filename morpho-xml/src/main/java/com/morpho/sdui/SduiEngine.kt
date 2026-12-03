package com.morpho.sdui

import android.content.Context
import android.util.Log
import android.view.View
import com.morpho.api.Morpho
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import java.io.ByteArrayInputStream
import java.net.HttpURLConnection
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicInteger

/**
 * Enhanced Server-Driven UI Engine with:
 * - ETag/Last-Modified caching support
 * - Exponential backoff retry logic
 * - Configurable timeouts
 * - Cache persistence
 * - Request deduplication
 * - Metrics tracking
 */
public class SduiEngine(
    private val context: Context,
    private val baseUrl: String,
    private val cacheScope: CoroutineScope = CoroutineScope(Dispatchers.IO),
    private val config: SduiConfig = SduiConfig(),
    private val client: LayoutHttpClient = UrlConnectionLayoutClient(config.connectTimeoutMs, config.readTimeoutMs, config.allowInsecureHttp, config.allowedHosts),
) {
    private val disk: DiskLayoutCache? =
        if (config.enableDiskCache) DiskLayoutCache(java.io.File(context.cacheDir, "morpho-sdui")) else null

    private fun cachedEntry(key: String): CachedLayout? =
        synchronized(layoutCacheLock) { layoutCache[key] } ?: disk?.read(key)?.also {
            synchronized(layoutCacheLock) { layoutCache[key] = it }
        }

    private fun store(
        key: String,
        v: CachedLayout,
    ) {
        synchronized(layoutCacheLock) { layoutCache[key] = v }
        disk?.write(key, v)
    }

    // Bounded (review memory notes): oldest entries are evicted past the cap.
    private val layoutCache =
        object : LinkedHashMap<String, CachedLayout>(32, 0.75f, true) {
            override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, CachedLayout>?): Boolean = size > 64
        }
    private val layoutCacheLock = Any()

    /**
     * One in-flight fetch with the callbacks waiting on it. [tryJoin] and [close] share a lock,
     * so a caller either gets in before the result is delivered or is told to start its own
     * request. It can never be added after delivery and silently lost.
     */
    private class Pending {
        private val ok = ArrayList<(String) -> Unit>()
        private val err = ArrayList<(Exception) -> Unit>()
        private var closed = false

        @Synchronized
        fun tryJoin(
            onSuccess: (String) -> Unit,
            onError: ((Exception) -> Unit)?,
        ): Boolean {
            if (closed) return false
            ok.add(onSuccess)
            onError?.let { err.add(it) }
            return true
        }

        @Synchronized
        fun close(): Pair<List<(String) -> Unit>, List<(Exception) -> Unit>> {
            closed = true
            return ArrayList(ok) to ArrayList(err)
        }
    }

    private val pendingRequests = ConcurrentHashMap<String, Pending>()
    private val metrics = SduiMetrics()

    public data class CachedLayout(
        val json: String,
        val version: Int,
        val etag: String? = null,
        val lastModified: String? = null,
        val cachedAt: Long = System.currentTimeMillis(),
        /** The same layout as MRPH binary (data block included), or null when it could not be parsed. */
        val binary: ByteArray? = null,
    ) {
        override fun equals(other: Any?): Boolean =
            other is CachedLayout &&
                json == other.json &&
                version == other.version &&
                etag == other.etag &&
                lastModified == other.lastModified &&
                cachedAt == other.cachedAt &&
                (binary?.contentEquals(other.binary ?: return false) ?: (other.binary == null))

        override fun hashCode(): Int = json.hashCode() * 31 + cachedAt.hashCode()
    }

    /** Parses [json] once and returns it as MRPH bytes, or null if it is not a parseable layout. */
    private fun toBinaryOrNull(json: String): ByteArray? =
        try {
            val parser =
                com.morpho.core.parser
                    .MoshiStreamingParser()
            val node = parser.parse(ByteArrayInputStream(json.toByteArray()))
            com.morpho.core.parser.MorphoBinary
                .encode(node, parser.getDataBlock())
        } catch (e: Exception) {
            null
        }

    public data class SduiConfig(
        val connectTimeoutMs: Int = 5000,
        val readTimeoutMs: Int = 10000,
        val maxRetries: Int = 3,
        val baseRetryDelayMs: Long = 500,
        val maxCacheAgeMs: Long = 24 * 60 * 60 * 1000, // 24 hours
        val enableEtagSupport: Boolean = true,
        val enableLastModifiedSupport: Boolean = true,
        val enableDiskCache: Boolean = false,
        /**
         * Also store each layout pre-compiled to MRPH binary beside its text. Off by default: nothing
         * is converted unless the developer asks. On, warm starts decode binary instead of parsing text
         * (about 8x faster) at the cost of extra work and storage when a layout is fetched.
         */
        val storeBinary: Boolean = false,
        val userAgent: String = "Morpho-SduiEngine/1.0",
        /** Opt in to plain http for layout downloads (built-in client only). Off by default. */
        val allowInsecureHttp: Boolean = false,
        /** When not empty, the built-in client only talks to these hosts and does not follow redirects. */
        val allowedHosts: Set<String> = emptySet(),
        /** When set, every downloaded layout must carry a valid signature or it is rejected and never cached. */
        val layoutVerifier: com.morpho.sdui.LayoutVerifier? = null,
    )

    public data class SduiMetrics(
        val cacheHits: AtomicInteger = AtomicInteger(0),
        val cacheMisses: AtomicInteger = AtomicInteger(0),
        val networkRequests: AtomicInteger = AtomicInteger(0),
        val networkErrors: AtomicInteger = AtomicInteger(0),
        val retries: AtomicInteger = AtomicInteger(0),
        val totalBytesReceived: AtomicInteger = AtomicInteger(0),
    ) {
        public fun hitRate(): Double {
            val total = cacheHits.get() + cacheMisses.get()
            return if (total > 0) cacheHits.get().toDouble() / total else 0.0
        }
    }

    /**
     * Fetches a layout from the server with full caching and retry support.
     */
    public fun fetchLayout(
        path: String,
        variant: LayoutVariant = LayoutVariant.Default,
        onSuccess: (String) -> Unit,
        onError: ((Exception) -> Unit)? = null,
    ) {
        cacheScope.launch {
            val cacheKey = buildCacheKey(path, variant)

            val pending = Pending()
            pending.tryJoin(onSuccess, onError)
            while (true) {
                val existing = pendingRequests.putIfAbsent(cacheKey, pending) ?: break
                if (existing.tryJoin(onSuccess, onError)) return@launch
                // The in-flight request already delivered; clear it and take over.
                pendingRequests.remove(cacheKey, existing)
            }

            val json =
                try {
                    fetchWithRetry(path, variant, cacheKey)
                } catch (e: Exception) {
                    Log.e("SduiEngine", "Failed to fetch layout: $path", e)
                    metrics.networkErrors.incrementAndGet()
                    val (_, errors) = finish(cacheKey, pending)
                    // One failing callback must not skip the rest.
                    errors.forEach { cb ->
                        try {
                            cb(e)
                        } catch (t: Exception) {
                            Log.e("SduiEngine", "onError callback threw", t)
                        }
                    }
                    return@launch
                }
            val (callbacks, _) = finish(cacheKey, pending)
            // The fetch worked: an app callback that throws is the app's bug, not a fetch failure, and must not stop the others.
            callbacks.forEach { cb ->
                try {
                    cb(json)
                } catch (t: Exception) {
                    Log.e("SduiEngine", "onSuccess callback threw", t)
                }
            }
        }
    }

    /**
     * Bytes [s] takes as UTF-8, counted instead of encoded: `toByteArray()` allocated a copy of the whole
     * layout only to read its size, on every fetch.
     */
    private fun utf8Length(s: String): Int {
        var n = 0
        for (c in s) {
            n += when {
                c.code < 0x80 -> 1
                c.code < 0x800 -> 2
                // A surrogate pair is four bytes, two per half.
                c.isSurrogate() -> 2
                else -> 3
            }
        }
        return n
    }

    private fun finish(
        key: String,
        pending: Pending,
    ): Pair<List<(String) -> Unit>, List<(Exception) -> Unit>> {
        val result = pending.close()
        pendingRequests.remove(key, pending)
        return result
    }

    /**
     * Fetches layout with retry logic and conditional requests.
     */
    private suspend fun fetchWithRetry(
        path: String,
        variant: LayoutVariant,
        cacheKey: String,
    ): String {
        var attempt = 0
        var lastException: Exception? = null

        while (attempt <= config.maxRetries) {
            try {
                metrics.networkRequests.incrementAndGet()
                return fetchSync(path, variant, cacheKey)
            } catch (e: Exception) {
                lastException = e
                // A 4xx answer will not change on retry (bad path or request); 408 and 429 can.
                if (e is SduiException && e.responseCode in 400..499 && e.responseCode != 408 && e.responseCode != 429) throw e
                attempt++
                metrics.retries.incrementAndGet()

                if (attempt <= config.maxRetries) {
                    val delayMs = config.baseRetryDelayMs * (1L shl (attempt - 1)) // Exponential backoff
                    Log.w("SduiEngine", "Fetch attempt $attempt failed for $path, retrying in ${delayMs}ms", e)
                    delay(delayMs)
                }
            }
        }

        throw lastException ?: com.morpho.core.error.MorphoNetworkException("Unknown error after ${config.maxRetries} retries")
    }

    /**
     * Performs a single network request with conditional headers.
     */
    private fun fetchSync(
        path: String,
        variant: LayoutVariant,
        cacheKey: String,
    ): String {
        val cached = cachedEntry(cacheKey)
        val url = "$baseUrl/layouts/$path?variant=${variant.name}"

        val headers = HashMap<String, String>()
        headers["User-Agent"] = config.userAgent
        headers["Accept"] = "application/json"
        if (cached != null) {
            if (config.enableEtagSupport && cached.etag != null) headers["If-None-Match"] = cached.etag
            if (config.enableLastModifiedSupport && cached.lastModified != null) headers["If-Modified-Since"] = cached.lastModified
        }

        val response =
            try {
                client.get(url, headers)
            } catch (e: java.io.IOException) {
                // Offline: a stale layout beats an error screen.
                if (cached != null) {
                    metrics.cacheHits.incrementAndGet()
                    return cached.json
                }
                throw e
            }

        if (response.code == HttpURLConnection.HTTP_NOT_MODIFIED && cached != null) {
            metrics.cacheHits.incrementAndGet()
            // Server confirmed it is still current: restart its freshness window.
            store(cacheKey, cached.copy(cachedAt = System.currentTimeMillis()))
            return cached.json
        }
        val json = response.body
        if (response.code != HttpURLConnection.HTTP_OK || json == null) {
            throw SduiException("HTTP ${response.code}: ${response.message}", response.code)
        }
        config.layoutVerifier?.let { v ->
            if (!v.verify(url, json.toByteArray(Charsets.UTF_8), response.header("X-Morpho-Signature"))) {
                throw com.morpho.core.error.MorphoNetworkException("Layout signature is missing or invalid", null, com.morpho.core.error.ErrorContext(url = url, source = "layout payload"), com.morpho.core.error.MorphoException.Code.PAYLOAD_SIGNATURE)
            }
        }
        metrics.totalBytesReceived.addAndGet(utf8Length(json))
        metrics.cacheMisses.incrementAndGet()

        val etag = if (config.enableEtagSupport) response.header("ETag") else null
        val lastModified = if (config.enableLastModifiedSupport) response.header("Last-Modified") else null
        store(cacheKey, CachedLayout(json, 1, etag, lastModified, binary = if (config.storeBinary) toBinaryOrNull(json) else null))
        return json
    }

    /**
     * Inflates a remote layout with full async support.
     */
    public fun inflateRemote(
        path: String,
        variant: LayoutVariant = LayoutVariant.Default,
        cacheKey: String? = null,
        onComplete: (View) -> Unit,
        onError: ((Exception) -> Unit)? = null,
    ) {
        cacheScope.launch {
            try {
                val cacheKeyStr = buildCacheKey(path, variant)
                val cached = cachedEntry(cacheKeyStr)
                // maxCacheAgeMs is enforced here: an expired entry goes back to the server
                // (which still falls back to the stale copy when offline).
                val fresh = cached?.takeIf { System.currentTimeMillis() - it.cachedAt <= config.maxCacheAgeMs }
                val json = fresh?.json ?: fetchSync(path, variant, cacheKeyStr)
                // Warm path: the pre-compiled MRPH binary when the cache has one, else the text.
                val stream = ByteArrayInputStream((cachedEntry(cacheKeyStr)?.takeIf { it.json == json }?.binary) ?: json.toByteArray())

                val holder = android.widget.FrameLayout(context)
                Morpho.inflateAsync(
                    holder,
                    stream,
                    cacheKey ?: cacheKeyStr,
                    onError = { e ->
                        Log.e("SduiEngine", "Failed to inflate remote layout: $path", e)
                        // Failure is failure (review round 1 #13): no empty
                        // View masquerading as success.
                        onError?.invoke(e)
                    },
                ) { view ->
                    // Detach from the throwaway holder so callers can add the
                    // view to their own container without "already has a
                    // parent" (review round 1 #13).
                    holder.removeView(view)
                    onComplete(view)
                }
            } catch (e: Exception) {
                Log.e("SduiEngine", "Failed to inflate remote layout: $path", e)
                onError?.invoke(e)
            }
        }
    }

    /**
     * Preloads multiple layouts in parallel with concurrency control.
     */
    public fun preload(
        paths: List<String>,
        maxConcurrent: Int = 5,
    ) {
        cacheScope.launch {
            val semaphore = kotlinx.coroutines.sync.Semaphore(maxConcurrent)
            val jobs = mutableListOf<kotlinx.coroutines.Job>()

            paths.forEach { path ->
                jobs.add(
                    cacheScope.launch {
                        semaphore.withPermit {
                            try {
                                // Same key shape as fetchLayout, otherwise the
                                // preload never hits the cache (review round 1 #13).
                                val key = buildCacheKey(path, LayoutVariant.Default)
                                fetchSync(path, LayoutVariant.Default, key)
                                Log.d("SduiEngine", "Preloaded layout: $path")
                            } catch (e: Exception) {
                                Log.w("SduiEngine", "Failed to preload layout: $path", e)
                            }
                        }
                    },
                )
            }

            jobs.forEach { it.join() }
        }
    }

    /**
     * Clears all caches.
     */
    public fun clearCache() {
        synchronized(layoutCacheLock) { layoutCache.clear() }
        disk?.clear()
    }

    /**
     * Returns current metrics.
     */
    public fun getMetrics(): SduiMetrics = metrics

    /**
     * Returns cache statistics.
     */
    public fun getCacheStats(): CacheStats {
        var totalSize = 0
        var oldestEntry = Long.MAX_VALUE
        var newestEntry = Long.MIN_VALUE

        synchronized(layoutCacheLock) { layoutCache.values }.forEach { entry ->
            totalSize += entry.json.length
            oldestEntry = minOf(oldestEntry, entry.cachedAt)
            newestEntry = maxOf(newestEntry, entry.cachedAt)
        }

        return CacheStats(
            entryCount = synchronized(layoutCacheLock) { layoutCache.size },
            totalJsonSizeBytes = totalSize,
            oldestEntryAgeMs = if (oldestEntry != Long.MAX_VALUE) System.currentTimeMillis() - oldestEntry else 0,
            newestEntryAgeMs = if (newestEntry != Long.MIN_VALUE) System.currentTimeMillis() - newestEntry else 0,
            hitRate = metrics.hitRate(),
        )
    }

    /**
     * Removes expired entries from cache.
     */
    public fun evictExpiredEntries() {
        val now = System.currentTimeMillis()
        val expiredKeys =
            synchronized(layoutCacheLock) { layoutCache.entries.toList() }
                .filter {
                    now - it.value.cachedAt > config.maxCacheAgeMs
                }.map { it.key }

        expiredKeys.forEach { synchronized(layoutCacheLock) { layoutCache.remove(it) } }
        Log.d("SduiEngine", "Evicted ${expiredKeys.size} expired cache entries")
    }

    private fun buildCacheKey(
        path: String,
        variant: LayoutVariant,
    ): String = "$path:${variant.name}"

    public data class CacheStats(
        val entryCount: Int,
        val totalJsonSizeBytes: Int,
        val oldestEntryAgeMs: Long,
        val newestEntryAgeMs: Long,
        val hitRate: Double,
    )
}

public class SduiException(
    message: String,
    public val responseCode: Int,
) : com.morpho.core.error.MorphoNetworkException(message)

public enum class LayoutVariant(
    public val displayName: String,
) {
    Default("default"),
    Tablet("tablet"),
    Landscape("landscape"),
    DarkMode("dark"),
    Foldable("foldable"),
    Compact("compact"),
    Accessibility("a11y"),
}
