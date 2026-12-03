package com.morpho.runtime

import java.security.PublicKey
import java.security.Signature

/**
 * Decides whether a module file may be loaded. It gets the module name and the SHA-256 of the file
 * (computed by Morpho from the real bytes) plus the signature that came with the update.
 */
public fun interface ModuleVerifier {
    public fun verify(
        name: String,
        sha256: String,
        signature: ByteArray,
    ): Boolean
}

/**
 * Checks a public-key signature over `"morpho-module:<name>:<sha256>"`. Pin the public key inside the app,
 * not next to the module file. Default algorithm is SHA256withRSA; use "SHA256withECDSA" for EC keys.
 */
public class SignatureModuleVerifier
    @JvmOverloads
    public constructor(
        private val publicKey: PublicKey,
        private val algorithm: String = "SHA256withRSA",
    ) : ModuleVerifier {
        override fun verify(
            name: String,
            sha256: String,
            signature: ByteArray,
        ): Boolean =
            try {
                Signature.getInstance(algorithm).run {
                    initVerify(publicKey)
                    update(signedText(name, sha256))
                    verify(signature)
                }
            } catch (e: java.security.GeneralSecurityException) {
                false
            }

        public companion object {
            /** The exact bytes that are signed. Sign these on the build side. */
            public fun signedText(
                name: String,
                sha256: String,
            ): ByteArray = "morpho-module:$name:${sha256.lowercase()}".toByteArray(Charsets.UTF_8)
        }
    }
