package com.morpho.sdui

import java.net.HttpURLConnection
import java.net.URL

/** Response of a layout GET. Header names are looked up case-insensitively. */
public class LayoutHttpResponse(
    public val code: Int,
    public val message: String?,
    public val body: String?,
    headers: Map<String, String> = emptyMap()
) {
    private val headers: Map<String, String> = headers.mapKeys { it.key.lowercase() }
    public fun header(name: String): String? = headers[name.lowercase()]
}

/**
 * Pluggable transport for [SduiEngine]. Implement it with OkHttp, Ktor, etc.
 * Called off the main thread. Throw an IOException on network failure so the
 * engine can fall back to the cached layout.
 */
public fun interface LayoutHttpClient {
    public fun get(url: String, headers: Map<String, String>): LayoutHttpResponse
}

/** Default transport based on HttpURLConnection (no extra dependencies). */
internal class UrlConnectionLayoutClient(
    private val connectTimeoutMs: Int = 5000,
    private val readTimeoutMs: Int = 10000
) : LayoutHttpClient {
    override fun get(url: String, headers: Map<String, String>): LayoutHttpResponse {
        val c = URL(url).openConnection() as HttpURLConnection
        try {
            c.connectTimeout = connectTimeoutMs
            c.readTimeout = readTimeoutMs
            c.requestMethod = "GET"
            headers.forEach { (k, v) -> c.setRequestProperty(k, v) }
            val code = c.responseCode
            val body = if (code == HttpURLConnection.HTTP_OK) c.inputStream.bufferedReader().use { it.readText() } else null
            val h = HashMap<String, String>()
            c.getHeaderField("ETag")?.let { h["etag"] = it }
            c.getHeaderField("Last-Modified")?.let { h["last-modified"] = it }
            return LayoutHttpResponse(code, c.responseMessage, body, h)
        } finally {
            c.disconnect()
        }
    }
}
