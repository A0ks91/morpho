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
 * Checks a public-key signature over `"morpho-module:<name>:<sha256>"` (module files), or over
 * [signedEntryText] (update manifests: name, version, entry class and hash all signed). Pin the public key inside the app,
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

        /** Verifies a manifest entry signature: [signedEntryText] bound to name, version, entry class and hash. */
        public fun verifyEntry(
            name: String,
            version: Int,
            entryClass: String,
            sha256: String,
            signature: ByteArray,
        ): Boolean =
            try {
                Signature.getInstance(algorithm).run {
                    initVerify(publicKey)
                    update(signedEntryText(name, version, entryClass, sha256))
                    verify(signature)
                }
            } catch (e: java.security.GeneralSecurityException) {
                false
            }

        /** Verifies a layout-patch signature: [signedLayoutPatchText] bound to layout name and ops hash. */
        public fun verifyLayoutPatch(
            layout: String,
            sha256: String,
            signature: ByteArray,
        ): Boolean =
            try {
                Signature.getInstance(algorithm).run {
                    initVerify(publicKey)
                    update(signedLayoutPatchText(layout, sha256))
                    verify(signature)
                }
            } catch (e: java.security.GeneralSecurityException) {
                false
            }

        /** Verifies a layout-patch clear signature: [signedLayoutPatchClearText] bound to the layout name. */
        public fun verifyLayoutPatchClear(
            layout: String,
            signature: ByteArray,
        ): Boolean =
            try {
                Signature.getInstance(algorithm).run {
                    initVerify(publicKey)
                    update(signedLayoutPatchClearText(layout))
                    verify(signature)
                }
            } catch (e: java.security.GeneralSecurityException) {
                false
            }

        public companion object {
            /**
             * The exact bytes signed for a manifest `layoutPatches` entry:
             * `morpho-update-layoutpatch:v1:<layout>:<sha256>`, where the hash is over the canonical
             * ops JSON (see MorphoUpdate). Sign these on the build side.
             */
            public fun signedLayoutPatchText(
                layout: String,
                sha256: String,
            ): ByteArray = "morpho-update-layoutpatch:v1:$layout:${sha256.trim().lowercase()}".toByteArray(Charsets.UTF_8)

            /**
             * The exact bytes signed for a `layoutPatches` clear entry:
             * `morpho-update-layoutpatch-clear:v1:<layout>`. A different prefix from
             * [signedLayoutPatchText], so a patch signature can never be replayed as a retraction.
             */
            public fun signedLayoutPatchClearText(layout: String): ByteArray =
                "morpho-update-layoutpatch-clear:v1:$layout".toByteArray(Charsets.UTF_8)

            /**
             * The exact bytes signed for an update manifest entry:
             * `morpho-update-entry:v2:<name>:<version>:<entryClass>:<sha256>`. Changing any field
             * (a different version or entry class under the same name and hash) breaks the signature.
             */
            public fun signedEntryText(
                name: String,
                version: Int,
                entryClass: String,
                sha256: String,
            ): ByteArray = "morpho-update-entry:v2:$name:$version:$entryClass:${sha256.trim().lowercase()}".toByteArray(Charsets.UTF_8)

            /** The exact bytes that are signed. Sign these on the build side. */
            public fun signedText(
                name: String,
                sha256: String,
            ): ByteArray = "morpho-module:$name:${sha256.lowercase()}".toByteArray(Charsets.UTF_8)
        }
    }
