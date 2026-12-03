package com.morpho.runtime

import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import java.security.KeyPairGenerator
import java.security.MessageDigest
import java.security.Signature

/** Manifest layoutPatches: parsing, hashing, signing, applying to ViewPatches, persistence and restore. */
@RunWith(RobolectricTestRunner::class)
class MorphoUpdateLayoutPatchTest {
    private val ctx get() = RuntimeEnvironment.getApplication()
    private val same = ModuleClassLoaderFactory { _, _, parent -> parent }

    @After fun cleanup() {
        for (n in MorphoModules.loadedNames()) MorphoModules.unload(n)
        com.morpho.core.inflate.ViewPatches.clear()
        ctx.filesDir.resolve("morpho-update").deleteRecursively()
    }

    private fun sha(text: String): String =
        MessageDigest.getInstance("SHA-256").digest(text.toByteArray()).joinToString("") { "%02x".format(it) }

    private val pair = KeyPairGenerator.getInstance("RSA").apply { initialize(2048) }.generateKeyPair()

    private fun sign(text: ByteArray): String {
        val s = Signature.getInstance("SHA256withRSA")
        s.initSign(pair.private)
        s.update(text)
        return android.util.Base64.encodeToString(s.sign(), android.util.Base64.NO_WRAP)
    }

    /** Builds a manifest carrying one layoutPatches entry; opsJson must be the ops array verbatim. */
    private fun patchManifest(
        version: Long,
        layout: String,
        opsJson: String,
        signed: Boolean,
        tamperHash: Boolean = false,
    ): String {
        val canonical = canonicalOf(opsJson)
        val hash = if (tamperHash) "0".repeat(64) else sha(canonical)
        val sigLine =
            if (signed) {
                """, "signature": "${sign(SignatureModuleVerifier.signedLayoutPatchText(layout, hash))}""""
            } else {
                ""
            }
        return """{"version": $version, "channel": "stable", "modules": [], "layoutPatches": [{"layout": "$layout", "ops": $opsJson, "sha256": "$hash"$sigLine}]}"""
    }

    private fun canonicalOf(opsJson: String): String = MorphoUpdate.canonicalJson(org.json.JSONArray(opsJson))

    private fun updater(
        json: String,
        key: java.security.PublicKey? = null,
    ) {
        MorphoUpdate.configure(
            MorphoUpdate.Config(
                endpoint = "endpoint",
                publicKey = key,
                allowUnsigned = key == null,
                manager = ModuleManager(same),
                fetch = { url, _, _ -> if (url == "endpoint") json.toByteArray() else throw java.io.IOException("no $url") },
            ),
        )
    }

    private val setOps = """[{"op":"set","target":"id:title","attrs":{"text":"Patched","size":2,"on":true},"layoutParams":{"layout_width":"48dp"}}]"""

    @Test fun appliesALayoutPatchFromTheManifest() {
        updater(patchManifest(1, "home", setOps, signed = false))
        val r = MorphoUpdate.checkNow(ctx)
        assertEquals(MorphoUpdate.Status.APPLIED, r.status)
        assertEquals(1, r.layoutPatches.single().applied)
        val ops = com.morpho.core.inflate.ViewPatches.patch("home")
        assertNotNull(ops)
        val set = ops!!.single() as com.morpho.core.patch.ViewOp.Set
        assertEquals("id:title", set.target)
        assertEquals("Patched", set.attrs["text"])
        assertEquals(2, set.attrs["size"])
        assertEquals(true, set.attrs["on"])
        assertEquals(mapOf("layout_width" to "48dp"), set.layoutParams)
    }

    @Test fun removeAndReplaceOpsParse() {
        val ops =
            """[{"op":"remove","target":"id:legacy"},{"op":"replace","target":"0/1","view":{"type":"Button","id":"cta","attributes":{"text":"Go"}}}]"""
        updater(patchManifest(1, "home", ops, signed = false))
        assertEquals(MorphoUpdate.Status.APPLIED, MorphoUpdate.checkNow(ctx).status)
        val parsed = com.morpho.core.inflate.ViewPatches.patch("home")!!
        assertTrue(parsed[0] is com.morpho.core.patch.ViewOp.Remove)
        val rep = parsed[1] as com.morpho.core.patch.ViewOp.Replace
        assertEquals("Button", rep.view.type)
        assertEquals("cta", rep.view.id)
        assertEquals("Go", rep.view.attributes!!["text"])
    }

    @Test fun signedPatchVerifies() {
        updater(patchManifest(1, "home", setOps, signed = true), key = pair.public)
        assertEquals(MorphoUpdate.Status.APPLIED, MorphoUpdate.checkNow(ctx).status)
        assertNotNull(com.morpho.core.inflate.ViewPatches.patch("home"))
    }

    @Test fun unsignedPatchIsRefusedWhenAKeyIsSet() {
        updater(patchManifest(1, "home", setOps, signed = false), key = pair.public)
        val r = MorphoUpdate.checkNow(ctx)
        assertEquals(MorphoUpdate.Status.SIGNATURE_INVALID, r.status)
        assertNull(com.morpho.core.inflate.ViewPatches.patch("home"))
    }

    @Test fun tamperedOpsAreRefusedEvenUnsigned() {
        updater(patchManifest(1, "home", setOps, signed = false, tamperHash = true))
        val r = MorphoUpdate.checkNow(ctx)
        assertEquals(MorphoUpdate.Status.SIGNATURE_INVALID, r.status)
        assertNull(com.morpho.core.inflate.ViewPatches.patch("home"))
    }

    @Test fun keyOrderInTheManifestDoesNotMatter() {
        // Same ops, different key order inside the op object: the canonical hash must still match.
        val reordered = """[{"layoutParams":{"layout_width":"48dp"},"attrs":{"text":"Patched","size":2,"on":true},"target":"id:title","op":"set"}]"""
        updater(patchManifest(1, "home", reordered, signed = false))
        assertEquals(MorphoUpdate.Status.APPLIED, MorphoUpdate.checkNow(ctx).status)
    }

    @Test fun patchPersistsAndRestoresAcrossProcesses() {
        updater(patchManifest(1, "home", setOps, signed = false))
        MorphoUpdate.checkNow(ctx)
        assertTrue(ctx.filesDir.resolve("morpho-update/layout-patches/home.json").isFile)
        // Simulate a cold start: the registry is in-memory only.
        com.morpho.core.inflate.ViewPatches.clear()
        assertNull(com.morpho.core.inflate.ViewPatches.patch("home"))
        assertEquals(1, MorphoUpdate.restoreLayoutPatches(ctx))
        assertNotNull(com.morpho.core.inflate.ViewPatches.patch("home"))
    }

    @Test fun newerManifestReplacesThePatchForTheSameLayout() {
        updater(patchManifest(1, "home", setOps, signed = false))
        MorphoUpdate.checkNow(ctx)
        val second = """[{"op":"remove","target":"id:legacy"}]"""
        updater(patchManifest(2, "home", second, signed = false))
        assertEquals(MorphoUpdate.Status.APPLIED, MorphoUpdate.checkNow(ctx).status)
        assertTrue(com.morpho.core.inflate.ViewPatches.patch("home")!!.single() is com.morpho.core.patch.ViewOp.Remove)
    }

    @Test fun clearLayoutPatchDropsRegistryAndFile() {
        updater(patchManifest(1, "home", setOps, signed = false))
        MorphoUpdate.checkNow(ctx)
        MorphoUpdate.clearLayoutPatch(ctx, "home")
        assertNull(com.morpho.core.inflate.ViewPatches.patch("home"))
        assertTrue(!ctx.filesDir.resolve("morpho-update/layout-patches/home.json").exists())
    }

    @Test fun patchedLayoutRendersChangedThroughTheXmlPath() {
        updater(patchManifest(1, "render-me", setOps, signed = false))
        MorphoUpdate.checkNow(ctx)
        val context = ctx
        com.morpho.api.Morpho.initialize(context)
        val container = android.widget.FrameLayout(context)
        val json =
            """{"version":1,"root":{"type":"LinearLayout","children":[""" +
                """{"type":"TextView","id":"title","attributes":{"text":"Hello"}},""" +
                """{"type":"TextView","id":"other","attributes":{"text":"Keep"}}]}}"""
        val root = com.morpho.api.MorphoEngine().inflateSync(container, json.byteInputStream(), "render-me").getOrThrow() as android.widget.LinearLayout
        assertEquals("Patched", (root.getChildAt(0) as android.widget.TextView).text)
        assertEquals("Keep", (root.getChildAt(1) as android.widget.TextView).text)
        com.morpho.api.MorphoEngine().clearCache()
    }

    /** Builds a manifest carrying one layoutPatches clear entry. */
    private fun clearManifest(
        version: Long,
        layout: String,
        signed: Boolean,
    ): String {
        val sigLine =
            if (signed) {
                """, "signature": "${sign(SignatureModuleVerifier.signedLayoutPatchClearText(layout))}""""
            } else {
                ""
            }
        return """{"version": $version, "channel": "stable", "modules": [], "layoutPatches": [{"layout": "$layout", "clear": true$sigLine}]}"""
    }

    @Test fun clearEntryRetractsAStoredPatch() {
        updater(patchManifest(1, "home", setOps, signed = false))
        MorphoUpdate.checkNow(ctx)
        assertNotNull(com.morpho.core.inflate.ViewPatches.patch("home"))
        updater(clearManifest(2, "home", signed = false))
        val r = MorphoUpdate.checkNow(ctx)
        assertEquals(MorphoUpdate.Status.APPLIED, r.status)
        val lp = r.layoutPatches.single()
        assertTrue(lp.cleared)
        assertNull(com.morpho.core.inflate.ViewPatches.patch("home"))
        assertTrue(!ctx.filesDir.resolve("morpho-update/layout-patches/home.json").exists())
    }

    @Test fun clearEntryWithoutAStoredPatchIsHarmless() {
        updater(clearManifest(1, "ghost", signed = false))
        val r = MorphoUpdate.checkNow(ctx)
        assertEquals(MorphoUpdate.Status.APPLIED, r.status)
        assertTrue(r.layoutPatches.single().cleared)
        assertNull(com.morpho.core.inflate.ViewPatches.patch("ghost"))
    }

    @Test fun signedClearVerifies() {
        updater(patchManifest(1, "home", setOps, signed = true), key = pair.public)
        MorphoUpdate.checkNow(ctx)
        updater(clearManifest(2, "home", signed = true), key = pair.public)
        assertEquals(MorphoUpdate.Status.APPLIED, MorphoUpdate.checkNow(ctx).status)
        assertNull(com.morpho.core.inflate.ViewPatches.patch("home"))
    }

    @Test fun unsignedClearIsRefusedWhenAKeyIsSet() {
        updater(patchManifest(1, "home", setOps, signed = true), key = pair.public)
        MorphoUpdate.checkNow(ctx)
        updater(clearManifest(2, "home", signed = false), key = pair.public)
        val r = MorphoUpdate.checkNow(ctx)
        assertEquals(MorphoUpdate.Status.SIGNATURE_INVALID, r.status)
        assertNotNull(com.morpho.core.inflate.ViewPatches.patch("home")) // the patch survives the refused clear
    }

    @Test fun aPatchSignatureCannotBeReplayedAsAClear() {
        // A signature valid for a patch entry signs different bytes than a clear, so it must not pass as one.
        val canonical = canonicalOf(setOps)
        val replayed = sign(SignatureModuleVerifier.signedLayoutPatchText("home", sha(canonical)))
        val manifest = """{"version": 1, "channel": "stable", "modules": [], "layoutPatches": [{"layout": "home", "clear": true, "signature": "$replayed"}]}"""
        updater(manifest, key = pair.public)
        assertEquals(MorphoUpdate.Status.SIGNATURE_INVALID, MorphoUpdate.checkNow(ctx).status)
    }

    @Test fun clearThenPatchInOneManifestEndsPatched() {
        updater(patchManifest(1, "home", """[{"op":"remove","target":"id:legacy"}]""", signed = false))
        MorphoUpdate.checkNow(ctx)
        val hash = sha(canonicalOf(setOps))
        val manifest = """{"version": 2, "channel": "stable", "modules": [], "layoutPatches": [{"layout": "home", "clear": true}, {"layout": "home", "ops": $setOps, "sha256": "$hash"}]}"""
        updater(manifest)
        assertEquals(MorphoUpdate.Status.APPLIED, MorphoUpdate.checkNow(ctx).status)
        val ops = com.morpho.core.inflate.ViewPatches.patch("home")!!
        assertTrue(ops.single() is com.morpho.core.patch.ViewOp.Set)
        // And the stored file is the new patch, so a cold start restores it, not the old one.
        com.morpho.core.inflate.ViewPatches.clear()
        assertEquals(1, MorphoUpdate.restoreLayoutPatches(ctx))
        assertTrue(com.morpho.core.inflate.ViewPatches.patch("home")!!.single() is com.morpho.core.patch.ViewOp.Set)
    }

    @Test fun anEntryThatIsBothClearAndPatchIsRejected() {
        val manifest = """{"version": 1, "channel": "stable", "modules": [], "layoutPatches": [{"layout": "home", "clear": true, "ops": []}]}"""
        updater(manifest)
        assertEquals(MorphoUpdate.Status.CHECK_FAILED, MorphoUpdate.checkNow(ctx).status)
    }
}
