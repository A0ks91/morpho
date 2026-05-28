package com.morpho.sdui

import android.content.Context
import android.view.View
import com.morpho.api.Morpho
import com.morpho.core.parser.ViewBlueprint
import java.io.ByteArrayInputStream
import java.io.InputStream
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class SduiEngine(
    private val context: Context,
    private val baseUrl: String,
    private val cacheScope: CoroutineScope = CoroutineScope(Dispatchers.IO)
) {
    private val layoutCache = mutableMapOf<String, CachedLayout>()
    private val httpClient = SduiHttpClient()

    data class CachedLayout(
        val json: String,
        val version: Int,
        val cachedAt: Long = System.currentTimeMillis()
    )

    fun fetchLayout(
        path: String,
        variant: LayoutVariant = LayoutVariant.Default,
        onSuccess: (String) -> Unit,
        onError: ((Exception) -> Unit)? = null
    ) {
        cacheScope.launch {
            try {
                val cacheKey = buildCacheKey(path, variant)
                layoutCache[cacheKey]?.let {
                    onSuccess(it.json)
                    return@launch
                }
                val url = "$baseUrl/layouts/$path?variant=${variant.name}"
                val response = httpClient.get(url)
                layoutCache[cacheKey] = CachedLayout(response, 1)
                onSuccess(response)
            } catch (e: Exception) {
                onError?.invoke(e)
            }
        }
    }

    fun inflateRemote(
        path: String,
        variant: LayoutVariant = LayoutVariant.Default,
        cacheKey: String? = null,
        onComplete: (View) -> Unit
    ) {
        cacheScope.launch {
            try {
                val cacheKeyStr = buildCacheKey(path, variant)
                val cached = layoutCache[cacheKeyStr]
                val json = cached?.json ?: fetchSync(path, variant)
                val stream = ByteArrayInputStream(json.toByteArray())
                Morpho.inflateAsync(
                    android.widget.FrameLayout(context),
                    stream,
                    cacheKey ?: cacheKeyStr
                ) { view -> onComplete(view) }
            } catch (e: Exception) {
                onComplete(android.view.View(context))
            }
        }
    }

    fun preload(paths: List<String>) {
        cacheScope.launch {
            for (path in paths) {
                try {
                    val response = httpClient.get("$baseUrl/layouts/$path")
                    layoutCache[path] = CachedLayout(response, 1)
                } catch (_: Exception) { }
            }
        }
    }

    private fun fetchSync(path: String, variant: LayoutVariant): String {
        val url = "$baseUrl/layouts/$path?variant=${variant.name}"
        return httpClient.get(url)
    }

    private fun buildCacheKey(path: String, variant: LayoutVariant): String = "$path:${variant.name}"

    fun clearCache() { layoutCache.clear() }
}

enum class LayoutVariant(val displayName: String) {
    Default("default"),
    Tablet("tablet"),
    Landscape("landscape"),
    DarkMode("dark"),
    Foldable("foldable"),
    Compact("compact"),
    Accessibility("a11y")
}

private class SduiHttpClient {
    fun get(url: String): String {
        if (!url.startsWith("http")) throw IllegalArgumentException("Invalid URL: $url")
        val connection = java.net.URL(url).openConnection() as java.net.HttpURLConnection
        connection.connectTimeout = 5000
        connection.readTimeout = 5000
        return connection.inputStream.bufferedReader().use { it.readText() }
    }
}
