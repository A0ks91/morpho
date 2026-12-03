package com.morpho.runtime

import com.morpho.core.error.MorphoException
import com.morpho.core.error.MorphoUpdateException
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import java.security.KeyPairGenerator
import java.security.MessageDigest
import java.security.PublicKey

@RunWith(RobolectricTestRunner::class)
class UpdateSecurityTest {
    private fun cfg(
        endpoint: String = "https://updates.example.com/m.json",
        hosts: Set<String> = emptySet(),
        http: Boolean = false,
    ) = MorphoUpdate.Config(endpoint = endpoint, allowUnsigned = true, allowedHosts = hosts, allowInsecureHttp = http)

    @Test fun configureRefusesNoKeyUnlessUnsignedIsExplicit() {
        try {
            MorphoUpdate.configure(MorphoUpdate.Config(endpoint = "https://a.example/m.json"))
            fail("must refuse")
        } catch (e: MorphoUpdateException) {
            assertEquals(MorphoException.Code.CONFIG, e.code)
        }
    }

    @Test fun plainHttpIsRefusedByDefault() {
        try {
            MorphoUpdate.checkTransport(cfg(), "http://updates.example.com/a.dex")
            fail("must refuse")
        } catch (e: MorphoUpdateException) {
            assertEquals(MorphoException.Code.UPDATE_POLICY, e.code)
            assertEquals("https", e.context.expected)
        }
        MorphoUpdate.checkTransport(cfg(http = true), "http://updates.example.com/a.dex")
    }

    @Test fun onlyTheEndpointHostIsAllowedUnlessOthersAreListed() {
        MorphoUpdate.checkTransport(cfg(), "https://updates.example.com/a.dex")
        try {
            MorphoUpdate.checkTransport(cfg(), "https://evil.example.net/a.dex")
            fail("must refuse")
        } catch (e: MorphoUpdateException) {
            assertEquals(MorphoException.Code.UPDATE_POLICY, e.code)
            assertEquals("evil.example.net", e.context.actual)
        }
        MorphoUpdate.checkTransport(cfg(hosts = setOf("cdn.example.com")), "https://cdn.example.com/a.dex")
    }

    private class FakeCert(
        private val key: PublicKey,
    ) : java.security.cert.Certificate("X.509") {
        override fun getEncoded(): ByteArray = key.encoded

        override fun verify(key: PublicKey?) {}

        override fun verify(
            key: PublicKey?,
            sigProvider: String?,
        ) {}

        override fun toString(): String = "fake"

        override fun getPublicKey(): PublicKey = key
    }

    @Test fun pinsMatchOnlyTheRightKey() {
        val g = KeyPairGenerator.getInstance("RSA").apply { initialize(1024) }
        val good = g.generateKeyPair().public
        val other = g.generateKeyPair().public
        val pin = MessageDigest.getInstance("SHA-256").digest(good.encoded).joinToString("") { "%02x".format(it) }
        assertTrue(MorphoUpdate.matchesPin(listOf(FakeCert(good)), setOf(pin)))
        assertFalse(MorphoUpdate.matchesPin(listOf(FakeCert(other)), setOf(pin)))
        assertTrue(MorphoUpdate.matchesPin(listOf(FakeCert(other)), emptySet()))
    }

    @Test fun entryClassOutsideTheAllowedPackagesIsRefusedBeforeAnyDownload() {
        val json = """{"version": 1, "channel": "stable", "modules": [{"name": "a", "version": 1, "entryClass": "evil.Payload", "sha256": "${"0".repeat(64)}", "url": "u"}]}"""
        var downloads = 0
        MorphoUpdate.configure(
            MorphoUpdate.Config(
                endpoint = "e",
                allowUnsigned = true,
                allowedEntryPackages = listOf("good."),
                fetch = { url, _, _ ->
                    if (url == "e") json.toByteArray() else { downloads++; ByteArray(0) }
                },
            ),
        )
        val r = MorphoUpdate.checkNow(RuntimeEnvironment.getApplication())
        assertEquals(MorphoUpdate.Status.POLICY_VIOLATION, r.status)
        assertEquals(0, downloads)
    }
}
