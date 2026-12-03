package com.morpho.runtime

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import java.io.File
import java.security.KeyStore
import java.security.MessageDigest
import java.security.SecureRandom
import javax.crypto.KeyGenerator
import javax.crypto.Mac
import javax.crypto.SecretKey
import javax.crypto.spec.SecretKeySpec

/**
 * A local integrity seal (HMAC-SHA256) for persisted layout patches: a tamper check, not a
 * signature. It is what makes a tampered stored patch detectable even when the app does not verify
 * updates with [Config.publicKey]: a plain sha256 in the file only detects corruption, because
 * anyone editing the file can recompute it, while an HMAC needs the key, which lives outside the
 * file. The publisher signature stays the strong guarantee; this only fills the gap without one.
 *
 * The key is an AndroidKeyStore HMAC key when the device offers one (non-exportable, so even reading
 * the app's files does not reveal it; whether it is hardware-backed depends on the device and key),
 * and otherwise a random per-install key in the app's private files. A patch sealed by another install never verifies, so backup-transported or hand-placed
 * files are dropped and re-fetched by the next update check. The seal covers the layout identity and
 * the sha256 of its canonical ops ([sealText]); it complements, never replaces, the sha256 check and
 * the optional signature check.
 */
internal object LayoutPatchSeal {

    private const val KEYSTORE = "AndroidKeyStore"
    private const val ALIAS = "morpho-update-layout-patch-seal"
    private const val KEY_DIR = "morpho-update"
    private const val KEY_FILE = "patch-seal.key"
    private const val KEY_BYTES = 32

    /** A key plus the JCA provider its Mac must come from (a keystore key only works with its own store). */
    private class KeySource(val key: SecretKey, val macProvider: String?)

    /** The text the seal covers, mirroring the signature texts of [SignatureModuleVerifier]. */
    private fun sealText(layout: String, sha256: String): String = "morpho-update-layout-patch-seal:v1:$layout:$sha256"

    /** Hex HMAC of [sealText] under this install's key, or null when no key can be made. */
    fun seal(app: Context, layout: String, sha256: String): String? = key(app)?.let { hmacHex(it, sealText(layout, sha256)) }

    /** Constant-time check of [sealHex] against this install's key. */
    fun verify(app: Context, layout: String, sha256: String, sealHex: String): Boolean {
        val expected = seal(app, layout, sha256) ?: return false
        return MessageDigest.isEqual(expected.toByteArray(Charsets.UTF_8), sealHex.toByteArray(Charsets.UTF_8))
    }

    // Read fresh on every use (no cache): sealing and verifying happen at update-check and app-start
    // scale, and a fresh read means a wiped or replaced key is seen immediately, never masked by a
    // stale in-memory copy.
    private fun key(app: Context): KeySource? =
        keystoreKey()?.let { KeySource(it, KEYSTORE) } ?: softwareKey(app)?.let { KeySource(it, null) }

    /** The AndroidKeyStore key, created on first use; null where no such store exists. */
    private fun keystoreKey(): SecretKey? =
        try {
            val ks = KeyStore.getInstance(KEYSTORE).apply { load(null) }
            (ks.getEntry(ALIAS, null) as? KeyStore.SecretKeyEntry)?.secretKey ?: run {
                val gen = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_HMAC_SHA256, KEYSTORE)
                gen.init(
                    KeyGenParameterSpec.Builder(ALIAS, KeyProperties.PURPOSE_SIGN or KeyProperties.PURPOSE_VERIFY)
                        .setDigests(KeyProperties.DIGEST_SHA256)
                        .build(),
                )
                gen.generateKey()
            }
        } catch (t: Throwable) {
            null
        }

    /** A random key private to this install, created on first use; the fallback where no keystore exists. */
    private fun softwareKey(app: Context): SecretKey? =
        try {
            val f = File(File(app.filesDir, KEY_DIR), KEY_FILE)
            val bytes =
                if (f.isFile) {
                    f.readBytes()
                } else {
                    ByteArray(KEY_BYTES).also { b ->
                        SecureRandom().nextBytes(b)
                        f.parentFile?.mkdirs()
                        f.writeBytes(b)
                    }
                }
            if (bytes.isEmpty()) null else SecretKeySpec(bytes, "HmacSHA256")
        } catch (t: Throwable) {
            null
        }

    private fun hmacHex(source: KeySource, text: String): String? =
        try {
            val mac = if (source.macProvider != null) Mac.getInstance("HmacSHA256", source.macProvider) else Mac.getInstance("HmacSHA256")
            mac.init(source.key)
            mac.doFinal(text.toByteArray(Charsets.UTF_8)).joinToString("") { "%02x".format(it) }
        } catch (t: Throwable) {
            null
        }
}
