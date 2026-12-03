package com.morpho.sdui

import com.morpho.core.error.MorphoException
import com.morpho.core.error.MorphoNetworkException
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test
import java.security.KeyPairGenerator
import java.security.Signature
import java.util.Base64

class LayoutSecurityTest {
    @Test fun defaultClientRefusesPlainHttp() {
        try {
            UrlConnectionLayoutClient().get("http://example.com/layouts/home", emptyMap())
            fail("must refuse")
        } catch (e: MorphoNetworkException) {
            assertEquals(MorphoException.Code.NETWORK_POLICY, e.code)
            assertEquals("https", e.context.expected)
        }
    }

    @Test fun hostOutsideTheAllowlistIsRefusedBeforeAnyRequest() {
        try {
            UrlConnectionLayoutClient(allowedHosts = setOf("cdn.example.com")).get("https://evil.example.net/x", emptyMap())
            fail("must refuse")
        } catch (e: MorphoNetworkException) {
            assertEquals(MorphoException.Code.NETWORK_POLICY, e.code)
            assertEquals("evil.example.net", e.context.actual)
        }
    }

    @Test fun signatureVerifierAcceptsOnlyTheRightBodyAndKey() {
        val g = KeyPairGenerator.getInstance("RSA").apply { initialize(1024) }
        val kp = g.generateKeyPair()
        val other = g.generateKeyPair()
        val body = """{"root":{"type":"Text"}}""".toByteArray()
        val sig = Base64.getEncoder().encodeToString(Signature.getInstance("SHA256withRSA").run { initSign(kp.private); update(body); sign() })
        val v = SignatureLayoutVerifier(kp.public)
        assertTrue(v.verify("u", body, sig))
        assertFalse(v.verify("u", body + 1, sig))
        assertFalse(v.verify("u", body, null))
        assertFalse(v.verify("u", body, "not base64 !!"))
        assertFalse(SignatureLayoutVerifier(other.public).verify("u", body, sig))
    }
}
