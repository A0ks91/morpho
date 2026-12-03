package com.morpho.runtime

import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import java.io.File
import java.security.KeyPairGenerator
import java.security.MessageDigest
import java.security.Signature

@RunWith(RobolectricTestRunner::class)
class ModuleVerifierTest {
    private val ctx get() = RuntimeEnvironment.getApplication()
    private val sameLoader = ModuleClassLoaderFactory { _, _, parent -> parent }
    private val keys = KeyPairGenerator.getInstance("RSA").apply { initialize(2048) }.generateKeyPair()
    private val other = KeyPairGenerator.getInstance("RSA").apply { initialize(2048) }.generateKeyPair()

    @After fun cleanup() {
        MorphoModules.unload("sig")
        MorphoModules.unregisterService("greeter")
    }

    private fun file(text: String) = File.createTempFile("sig", ".jar").apply { writeText(text); deleteOnExit() }

    private fun sign(
        key: java.security.PrivateKey,
        name: String,
        f: File,
    ): ByteArray {
        val sha = MessageDigest.getInstance("SHA-256").digest(f.readBytes()).joinToString("") { "%02x".format(it) }
        return Signature.getInstance("SHA256withRSA").run {
            initSign(key)
            update(SignatureModuleVerifier.signedText(name, sha))
            sign()
        }
    }

    @Test fun validSignatureLoads() {
        val f = file("signed-1")
        val sig = sign(keys.private, "sig", f)
        MorphoModules.loadSigned(ctx, "sig", f, GreeterModuleEn::class.java.name, sig, SignatureModuleVerifier(keys.public), sameLoader)
        assertEquals("hello", MorphoModules.serviceAs<Greeter>("greeter")?.greet())
    }

    @Test fun wrongKeyIsRejectedAndNothingLoads() {
        val f = file("signed-2")
        val sig = sign(other.private, "sig", f)
        try {
            MorphoModules.loadSigned(ctx, "sig", f, GreeterModuleEn::class.java.name, sig, SignatureModuleVerifier(keys.public), sameLoader)
            fail("should be rejected")
        } catch (e: com.morpho.core.error.MorphoSignatureException) {
            assertNull(MorphoModules.get("sig"))
        }
    }

    @Test fun changedFileOrNameFailsTheSignature() {
        val f = file("signed-3")
        val sig = sign(keys.private, "sig", f)
        f.writeText("signed-3-tampered")
        val v = SignatureModuleVerifier(keys.public)
        assertFalse(v.verify("sig", MessageDigest.getInstance("SHA-256").digest(f.readBytes()).joinToString("") { "%02x".format(it) }, sig))
        val good = MessageDigest.getInstance("SHA-256").digest("signed-3".toByteArray()).joinToString("") { "%02x".format(it) }
        assertTrue(v.verify("sig", good, sig))
        assertFalse(v.verify("other", good, sig))
        assertFalse(v.verify("sig", good, ByteArray(5)))
    }
}
