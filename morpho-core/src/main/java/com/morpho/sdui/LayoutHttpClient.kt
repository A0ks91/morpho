package com.morpho.sdui

import java.net.HttpURLConnection
import java.net.URL

/** Response of a layout GET. Header names are looked up case-insensitively. */
public class LayoutHttpResponse(
    public val code: Int,
    public val message: String?,
    public val body: String?,
    headers: Map<String, String> = emptyMap(),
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
    public fun get(
        url: String,
        headers: Map<String, String>,
    ): LayoutHttpResponse
}

/**
 * Checks a layout body against the signature the server sent (header `X-Morpho-Signature`, base64).
 * Return false to reject the layout.
 */
public fun interface LayoutVerifier {
    public fun verify(
        url: String,
        body: ByteArray,
        signature: String?,
    ): Boolean
}

/** [LayoutVerifier] using a public key pinned in the app. A missing signature is a rejection. */
public class SignatureLayoutVerifier(
    private val publicKey: java.security.PublicKey,
    private val algorithm: String = "SHA256withRSA",
) : LayoutVerifier {
    override fun verify(
        url: String,
        body: ByteArray,
        signature: String?,
    ): Boolean {
        if (signature == null) return false
        return try {
            java.security.Signature.getInstance(algorithm).run {
                initVerify(publicKey)
                update(body)
                verify(java.util.Base64.getDecoder().decode(signature.trim()))
            }
        } catch (e: java.security.GeneralSecurityException) {
            false
        } catch (e: IllegalArgumentException) {
            false
        }
    }
}

/**
 * Default transport based on HttpURLConnection (no extra dependencies). Only https is allowed unless
 * [allowInsecureHttp] is set; when [allowedHosts] is not empty, other hosts and redirects are refused.
 */
public class UrlConnectionLayoutClient(
    private val connectTimeoutMs: Int = 5000,
    private val readTimeoutMs: Int = 10000,
    private val allowInsecureHttp: Boolean = false,
    private val allowedHosts: Set<String> = emptySet(),
) : LayoutHttpClient {
    override fun get(
        url: String,
        headers: Map<String, String>,
    ): LayoutHttpResponse {
        val uri = java.net.URI(url)
        if (uri.scheme != "https" && !(allowInsecureHttp && uri.scheme == "http")) {
            throw com.morpho.core.error.MorphoNetworkException("Only https layout URLs are allowed", null, com.morpho.core.error.ErrorContext(url = url, expected = "https", actual = uri.scheme ?: "none"), com.morpho.core.error.MorphoException.Code.NETWORK_POLICY)
        }
        if (allowedHosts.isNotEmpty() && allowedHosts.none { it.equals(uri.host, ignoreCase = true) }) {
            throw com.morpho.core.error.MorphoNetworkException("Layout host is not allowed", null, com.morpho.core.error.ErrorContext(url = url, expected = allowedHosts.joinToString(", "), actual = uri.host ?: "none"), com.morpho.core.error.MorphoException.Code.NETWORK_POLICY)
        }
        val c = URL(url).openConnection() as HttpURLConnection
        try {
            if (allowedHosts.isNotEmpty()) c.instanceFollowRedirects = false
            c.connectTimeout = connectTimeoutMs
            c.readTimeout = readTimeoutMs
            c.requestMethod = "GET"
            headers.forEach { (k, v) -> c.setRequestProperty(k, v) }
            val code = c.responseCode
            val body =
                if (code == HttpURLConnection.HTTP_OK) {
                    c.inputStream.use { readBodyLimited(it) }
                } else {
                    null
                }
            val h = HashMap<String, String>()
            c.getHeaderField("ETag")?.let { h["etag"] = it }
            c.getHeaderField("Last-Modified")?.let { h["last-modified"] = it }
            c.getHeaderField("X-Morpho-Signature")?.let { h["x-morpho-signature"] = it }
            return LayoutHttpResponse(code, c.responseMessage, body, h)
        } finally {
            c.disconnect()
        }
    }

    public companion object {
        /** Layouts are UI descriptions; anything past this is a server bug or attack (full review F12). */
        public const val MAX_LAYOUT_BYTES: Int = 8 * 1024 * 1024

        public fun readBodyLimited(input: java.io.InputStream): String {
            val out = java.io.ByteArrayOutputStream(64 * 1024)
            val buf = ByteArray(16 * 1024)
            var total = 0
            while (true) {
                val n = input.read(buf)
                if (n < 0) break
                total += n
                if (total > MAX_LAYOUT_BYTES) throw com.morpho.core.error.MorphoNetworkException("layout larger than $MAX_LAYOUT_BYTES bytes")
                out.write(buf, 0, n)
            }
            return out.toString(Charsets.UTF_8.name())
        }
    }
}
