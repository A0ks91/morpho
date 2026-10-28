package com.morpho.core.security

import android.util.Log
import java.security.Signature
import java.security.PublicKey
import java.util.Base64

/**
 * Verifies RSA/ECDSA signatures on source layout files to prevent tampering.
 */
object LayoutSignVerifier {
    private const val ALGORITHM = "SHA256withRSA"

    fun verify(data: ByteArray, signatureBase64: String, publicKey: PublicKey): Boolean {
        return try {
            val sig = Signature.getInstance(ALGORITHM)
            sig.initVerify(publicKey)
            sig.update(data)
            val signatureBytes = if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.O) {
                java.util.Base64.getDecoder().decode(signatureBase64)
            } else {
                android.util.Base64.decode(signatureBase64, android.util.Base64.DEFAULT)
            }
            sig.verify(signatureBytes)
        } catch (e: Exception) {
            Log.d("LayoutSignVerifier", "Signature verification failed", e)
            false
        }
    }
}
