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
@com.morpho.annot.MorphoInternalApi public class UrlConnectionLayoutClient(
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
            val body = if (code == HttpURLConnection.HTTP_OK) {
                c.inputStream.use { readBodyLimited(it) }
            } else null
            val h = HashMap<String, String>()
            c.getHeaderField("ETag")?.let { h["etag"] = it }
            c.getHeaderField("Last-Modified")?.let { h["last-modified"] = it }
            return LayoutHttpResponse(code, c.responseMessage, body, h)
        } finally {
            c.disconnect()
        }
    }

    @com.morpho.annot.MorphoInternalApi public companion object {
        /** Layouts are UI descriptions; anything past this is a server bug or attack (full review F12). */
        @com.morpho.annot.MorphoInternalApi public const val MAX_LAYOUT_BYTES: Int = 8 * 1024 * 1024

        @com.morpho.annot.MorphoInternalApi public fun readBodyLimited(input: java.io.InputStream): String {
            val out = java.io.ByteArrayOutputStream(64 * 1024)
            val buf = ByteArray(16 * 1024)
            var total = 0
            while (true) {
                val n = input.read(buf)
                if (n < 0) break
                total += n
                if (total > MAX_LAYOUT_BYTES) throw java.io.IOException("layout larger than $MAX_LAYOUT_BYTES bytes")
                out.write(buf, 0, n)
            }
            return out.toString(Charsets.UTF_8.name())
        }
    }
}
