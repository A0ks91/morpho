package com.morpho.core.security

import android.content.Context
import java.nio.ByteBuffer
import javax.crypto.Mac
import javax.crypto.spec.SecretKeySpec
import java.security.MessageDigest

/**
 * Handles SHA-256 hashing and HMAC-SHA256 integrity checks for layouts and IR cache.
 */
object IntegrityChecker {
    private const val ALGORITHM = "HmacSHA256"

    /**
     * Computes SHA-256 hash of the given bytes.
     */
    fun computeHash(data: ByteArray): String {
        val digest = MessageDigest.getInstance("SHA-256")
        val hash = digest.digest(data)
        return hash.joinToString("") { "%02x".format(it) }
    }

    /**
     * Computes HMAC-SHA256 signature for the given buffer.
     * In a production app, the key would be stored in Android Keystore.
     */
    fun computeHmac(data: ByteBuffer, secret: String = "morpho_default_secret"): String {
        val mac = Mac.getInstance(ALGORITHM)
        val keySpec = SecretKeySpec(secret.toByteArray(), ALGORITHM)
        mac.init(keySpec)
        
        val currentPos = data.position()
        data.rewind()
        mac.update(data)
        data.position(currentPos)
        
        return mac.doFinal().joinToString("") { "%02x".format(it) }
    }
}
