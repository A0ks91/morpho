package com.morpho.core.util

import java.security.MessageDigest

/**
 * SHA-256 as lowercase hex. The state seals, the layout caches and the patch checks all need exactly this, and each
 * of them had its own copy of the digest loop.
 */
@com.morpho.annot.MorphoInternalApi public object Hashes {
    // getInstance does a provider lookup every call, and a digest is not thread safe, so it lives in a ThreadLocal.
    private val digest = ThreadLocal.withInitial { MessageDigest.getInstance("SHA-256") }

    public fun sha256Hex(bytes: ByteArray): String {
        val d = digest.get()!!.digest(bytes)
        val sb = StringBuilder(d.size * 2)
        for (b in d) {
            val v = b.toInt() and 0xff
            sb.append(HEX[v ushr 4]).append(HEX[v and 15])
        }
        return sb.toString()
    }

    public fun sha256Hex(text: String): String = sha256Hex(text.toByteArray(Charsets.UTF_8))

    private const val HEX = "0123456789abcdef"
}
