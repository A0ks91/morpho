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

    private fun shaBytes(bytes: ByteArray): String =
        MessageDigest.getInstance("SHA-256").digest(bytes).joinToString("") { "%02x".format(it) }

    /** A manifest carrying one binary (MVP) layoutPatches entry, delivered by url. */
    private fun binaryPatchManifest(
        version: Long,
        layout: String,
        payload: ByteArray,
        url: String,
        signed: Boolean,
        extraEntries: String = "",
    ): String {
        val hash = shaBytes(payload)
        val sigLine =
            if (signed) {
                """, "signature": "${sign(SignatureModuleVerifier.signedLayoutPatchText(layout, hash))}""""
            } else {
                ""
            }
        return """{"version": $version, "channel": "stable", "modules": [], "layoutPatches": [{"layout": "$layout", "url": "$url", "sha256": "$hash"$sigLine}$extraEntries]}"""
    }

    private fun updaterServing(
        json: String,
        payloads: Map<String, ByteArray>,
        key: java.security.PublicKey? = null,
    ) {
        MorphoUpdate.configure(
            MorphoUpdate.Config(
                endpoint = "endpoint",
                publicKey = key,
                allowUnsigned = key == null,
                manager = ModuleManager(same),
                fetch = { url, _, _ -> if (url == "endpoint") json.toByteArray() else payloads[url] ?: throw java.io.IOException("no $url") },
            ),
        )
    }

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
        assertTrue(ctx.filesDir.resolve("morpho-update/layout-patches/home.mvp").isFile)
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
        assertTrue(!ctx.filesDir.resolve("morpho-update/layout-patches/home.mvp").exists())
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
        assertTrue(!ctx.filesDir.resolve("morpho-update/layout-patches/home.mvp").exists())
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


    @Test fun unsafeLayoutNamesAreRefusedAtParse() {
        for (bad in listOf("../evil", "a/b", "a\\\\b", "..", "")) {
            val manifest = """{"version": 1, "channel": "stable", "modules": [], "layoutPatches": [{"layout": "$bad", "clear": true}]}"""
            updater(manifest)
            val r = MorphoUpdate.checkNow(ctx)
            assertEquals("name '$bad' must refuse the whole manifest", MorphoUpdate.Status.CHECK_FAILED, r.status)
        }
        // And nothing was written anywhere.
        assertTrue(!java.io.File(ctx.filesDir, "evil.json").exists())
    }

    @Test fun clearLayoutPatchRefusesAnUnsafeName() {
        val sentinel = ctx.filesDir.resolve("sentinel.json")
        sentinel.writeText("keep me")
        try {
            MorphoUpdate.clearLayoutPatch(ctx, "../sentinel")
            org.junit.Assert.fail("an unsafe layout name must be refused")
        } catch (e: IllegalArgumentException) {
            // expected: nothing outside the patch directory may be deleted
        }
        assertEquals("keep me", sentinel.readText())
    }

    @Test fun persistedPatchIsABinaryEnvelopeWithTheIntegrityData() {
        updater(patchManifest(1, "home", setOps, signed = false))
        MorphoUpdate.checkNow(ctx)
        val f = ctx.filesDir.resolve("morpho-update/layout-patches/home.mvp")
        assertTrue(f.exists())
        val bytes = f.readBytes()
        // "MVP" 0x02 store envelope; the layout name, the sha256 and the seal all inside. The
        // JSON-sourced ops ride as the source bytes, so "Patched" is still in there.
        assertEquals('M'.code.toByte(), bytes[0])
        assertEquals('V'.code.toByte(), bytes[1])
        assertEquals('P'.code.toByte(), bytes[2])
        assertEquals(2.toByte(), bytes[3])
        val text = String(bytes, Charsets.UTF_8)
        assertTrue(text.contains("home"))
        assertTrue(text.contains(sha(canonicalOf(setOps))))
        assertTrue(text.contains("Patched"))
        // One file per layout: no legacy JSON sibling.
        assertTrue(!ctx.filesDir.resolve("morpho-update/layout-patches/home.json").exists())
    }

    @Test fun tamperedPersistedPatchIsDroppedAtRestore() {
        updater(patchManifest(1, "home", setOps, signed = false))
        MorphoUpdate.checkNow(ctx)
        val f = ctx.filesDir.resolve("morpho-update/layout-patches/home.mvp")
        val b = f.readBytes()
        val i = String(b, Charsets.UTF_8).indexOf("Patched")
        check(i >= 0) { "the source ops must be inside the envelope" }
        "Hacked!".toByteArray().copyInto(b, i)
        f.writeBytes(b)
        com.morpho.core.inflate.ViewPatches.clear()
        assertEquals(0, MorphoUpdate.restoreLayoutPatches(ctx))
        assertNull(com.morpho.core.inflate.ViewPatches.patch("home"))
        assertTrue(!f.exists())
    }

    @Test fun preIntegrityPatchFilesAreDroppedAtRestore() {
        // The old format was a bare ops array with no hash and no signature: nothing verifies it.
        val dir = ctx.filesDir.resolve("morpho-update/layout-patches")
        dir.mkdirs()
        dir.resolve("legacy.json").writeText(setOps)
        assertEquals(0, MorphoUpdate.restoreLayoutPatches(ctx))
        assertNull(com.morpho.core.inflate.ViewPatches.patch("legacy"))
        assertTrue(!dir.resolve("legacy.json").exists())
    }

    @Test fun signedPatchRestoresUnderItsKeyAndDropsWhenTampered() {
        updater(patchManifest(1, "home", setOps, signed = true), key = pair.public)
        MorphoUpdate.checkNow(ctx)
        com.morpho.core.inflate.ViewPatches.clear()
        assertEquals(1, MorphoUpdate.restoreLayoutPatches(ctx))
        assertNotNull(com.morpho.core.inflate.ViewPatches.patch("home"))
        // Tamper: flipping the last byte (inside the stored source) fails its sha256, so the
        // patch is dropped even though the layout name, seal and signature are all in place.
        val f = ctx.filesDir.resolve("morpho-update/layout-patches/home.mvp")
        val b = f.readBytes()
        b[b.size - 1] = (b[b.size - 1].toInt() xor 0xFF).toByte()
        f.writeBytes(b)
        com.morpho.core.inflate.ViewPatches.clear()
        assertEquals(0, MorphoUpdate.restoreLayoutPatches(ctx))
        assertNull(com.morpho.core.inflate.ViewPatches.patch("home"))
        assertTrue(!f.exists())
    }

    @Test fun aStoredFileWhoseNameDoesNotMatchItsLayoutIsDropped() {
        val dir = ctx.filesDir.resolve("morpho-update/layout-patches")
        dir.mkdirs()
        val canonical = canonicalOf(setOps)
        dir.resolve("other.json").writeText("""{"layout":"home","sha256":"${sha(canonical)}","ops":$canonical}""")
        assertEquals(0, MorphoUpdate.restoreLayoutPatches(ctx))
        assertNull(com.morpho.core.inflate.ViewPatches.patch("home"))
        assertTrue(!dir.resolve("other.json").exists())
    }


    @Test fun aForgedFileWithARecomputedHashIsDropped() {
        // The unsigned-mode attack the seal closes: edit the file, recompute its sha256, and the
        // hash check alone would pass. Without a valid device seal it is still dropped.
        val dir = ctx.filesDir.resolve("morpho-update/layout-patches")
        dir.mkdirs()
        val forged = """[{"op":"set","target":"id:title","attrs":{"text":"Forged"}}]"""
        dir.resolve("home.json").writeText("""{"layout":"home","sha256":"${sha(canonicalOf(forged))}","ops":$forged}""")
        assertEquals(0, MorphoUpdate.restoreLayoutPatches(ctx))
        assertNull(com.morpho.core.inflate.ViewPatches.patch("home"))
        assertTrue(!dir.resolve("home.json").exists())
    }

    @Test fun aTamperedSealIsDroppedAtRestore() {
        updater(patchManifest(1, "home", setOps, signed = false))
        MorphoUpdate.checkNow(ctx)
        val f = ctx.filesDir.resolve("morpho-update/layout-patches/home.mvp")
        val b = f.readBytes()
        // The seal is the last 64-char hex run in the envelope (layout, sha256, [sig], seal, ...):
        // flip its first digit; the layout, source and sha256 stay valid.
        val text = String(b, Charsets.UTF_8)
        val runs = Regex("[0-9a-f]{64}").findAll(text).toList()
        assertTrue("sha256 and seal must both be in the envelope", runs.size >= 2)
        val sealRun = runs.last()
        b[sealRun.range.first] = (if (sealRun.value[0] == '0') '1' else '0').code.toByte()
        f.writeBytes(b)
        com.morpho.core.inflate.ViewPatches.clear()
        assertEquals(0, MorphoUpdate.restoreLayoutPatches(ctx))
        assertNull(com.morpho.core.inflate.ViewPatches.patch("home"))
        assertTrue(!f.exists())
    }

    @Test fun aPatchSealedByAnotherInstallIsDropped() {
        updater(patchManifest(1, "home", setOps, signed = false))
        MorphoUpdate.checkNow(ctx)
        com.morpho.core.inflate.ViewPatches.clear()
        assertEquals(1, MorphoUpdate.restoreLayoutPatches(ctx))
        // Simulate a fresh install seeing the old install's files (backup transport): the seal key
        // is gone, so nothing it sealed can verify.
        ctx.filesDir.resolve("morpho-update/patch-seal.key").delete()
        com.morpho.core.inflate.ViewPatches.clear()
        assertEquals(0, MorphoUpdate.restoreLayoutPatches(ctx))
        assertNull(com.morpho.core.inflate.ViewPatches.patch("home"))
        assertTrue(!ctx.filesDir.resolve("morpho-update/layout-patches/home.mvp").exists())
    }

    @Test fun aPreviousIntegrityEnvelopeWithoutASealIsDropped() {
        // The format before seals: layout + sha256 + ops, all valid. It cannot prove it was not
        // edited, so it is dropped and the next check re-applies it in the sealed form.
        val dir = ctx.filesDir.resolve("morpho-update/layout-patches")
        dir.mkdirs()
        val canonical = canonicalOf(setOps)
        dir.resolve("home.json").writeText("""{"layout":"home","sha256":"${sha(canonical)}","ops":$canonical}""")
        assertEquals(0, MorphoUpdate.restoreLayoutPatches(ctx))
        assertNull(com.morpho.core.inflate.ViewPatches.patch("home"))
        assertTrue(!dir.resolve("home.json").exists())
    }


    private val mvpOps = listOf(
        com.morpho.core.patch.ViewOp.Set("id:title", attrs = mapOf("text" to "BinaryPatched", "size" to 3)),
        com.morpho.core.patch.ViewOp.Remove("id:legacy"),
    )

    @Test fun aBinaryPatchFromAUrlAppliesAndPersists() {
        val payload = com.morpho.core.patch.ViewPatchBinary.encode("home", mvpOps)
        updaterServing(binaryPatchManifest(1, "home", payload, "https://updates.example/home.mvp", signed = false), mapOf("https://updates.example/home.mvp" to payload))
        val r = MorphoUpdate.checkNow(ctx)
        assertEquals(MorphoUpdate.Status.APPLIED, r.status)
        assertEquals(2, r.layoutPatches.single().applied)
        val ops = com.morpho.core.inflate.ViewPatches.patch("home")!!
        assertEquals("BinaryPatched", (ops[0] as com.morpho.core.patch.ViewOp.Set).attrs["text"])
        // Persisted in the binary form: no JSON parse needed at the next start.
        val f = ctx.filesDir.resolve("morpho-update/layout-patches/home.mvp")
        assertTrue(f.exists())
        com.morpho.core.inflate.ViewPatches.clear()
        assertEquals(1, MorphoUpdate.restoreLayoutPatches(ctx))
        val restored = com.morpho.core.inflate.ViewPatches.patch("home")!!
        assertEquals("BinaryPatched", (restored[0] as com.morpho.core.patch.ViewOp.Set).attrs["text"])
    }

    @Test fun aBinaryPayloadWithTheWrongHashFailsTheWholeCheck() {
        val payload = com.morpho.core.patch.ViewPatchBinary.encode("home", mvpOps)
        // Manifest declares the hash of different bytes: the download must be refused and the
        // check must fail (not silently skip), so the next check retries.
        val manifest = """{"version": 1, "channel": "stable", "modules": [], "layoutPatches": [{"layout": "home", "url": "https://updates.example/home.mvp", "sha256": "${"0".repeat(64)}"}]}"""
        updaterServing(manifest, mapOf("https://updates.example/home.mvp" to payload))
        val r = MorphoUpdate.checkNow(ctx)
        assertEquals(MorphoUpdate.Status.MODULE_FAILED, r.status)
        assertNull(com.morpho.core.inflate.ViewPatches.patch("home"))
        assertTrue(!ctx.filesDir.resolve("morpho-update/layout-patches/home.mvp").exists())
    }

    @Test fun aNonBinaryPayloadIsRefused() {
        val notMvp = "[{\"op\":\"remove\",\"target\":\"id:title\"}]".toByteArray()
        val manifest = """{"version": 1, "channel": "stable", "modules": [], "layoutPatches": [{"layout": "home", "url": "https://updates.example/home.mvp", "sha256": "${shaBytes(notMvp)}"}]}"""
        updaterServing(manifest, mapOf("https://updates.example/home.mvp" to notMvp))
        assertEquals(MorphoUpdate.Status.MODULE_FAILED, MorphoUpdate.checkNow(ctx).status)
        assertNull(com.morpho.core.inflate.ViewPatches.patch("home"))
    }

    @Test fun aPayloadNamingADifferentLayoutIsRefused() {
        val payload = com.morpho.core.patch.ViewPatchBinary.encode("someone-else", mvpOps)
        updaterServing(binaryPatchManifest(1, "home", payload, "https://updates.example/home.mvp", signed = false), mapOf("https://updates.example/home.mvp" to payload))
        assertEquals(MorphoUpdate.Status.MODULE_FAILED, MorphoUpdate.checkNow(ctx).status)
        assertNull(com.morpho.core.inflate.ViewPatches.patch("home"))
        assertNull(com.morpho.core.inflate.ViewPatches.patch("someone-else"))
    }

    @Test fun aSignedBinaryPatchAppliesUnderItsKey() {
        val payload = com.morpho.core.patch.ViewPatchBinary.encode("home", mvpOps)
        updaterServing(binaryPatchManifest(1, "home", payload, "https://updates.example/home.mvp", signed = true), mapOf("https://updates.example/home.mvp" to payload), key = pair.public)
        assertEquals(MorphoUpdate.Status.APPLIED, MorphoUpdate.checkNow(ctx).status)
        assertNotNull(com.morpho.core.inflate.ViewPatches.patch("home"))
        com.morpho.core.inflate.ViewPatches.clear()
        assertEquals(1, MorphoUpdate.restoreLayoutPatches(ctx))
        assertNotNull(com.morpho.core.inflate.ViewPatches.patch("home"))
    }

    @Test fun inlineJsonOpsAndABinaryPatchApplySideBySide() {
        val payload = com.morpho.core.patch.ViewPatchBinary.encode("screen2", mvpOps)
        val canonical = canonicalOf(setOps)
        val manifest = """{"version": 1, "channel": "stable", "modules": [], "layoutPatches": [{"layout": "home", "ops": $setOps, "sha256": "${sha(canonical)}"}, {"layout": "screen2", "url": "https://updates.example/s2.mvp", "sha256": "${shaBytes(payload)}"}]}"""
        updaterServing(manifest, mapOf("https://updates.example/s2.mvp" to payload))
        val r = MorphoUpdate.checkNow(ctx)
        assertEquals(MorphoUpdate.Status.APPLIED, r.status)
        assertEquals(2, r.layoutPatches.size)
        assertNotNull(com.morpho.core.inflate.ViewPatches.patch("home"))
        assertNotNull(com.morpho.core.inflate.ViewPatches.patch("screen2"))
        com.morpho.core.inflate.ViewPatches.clear()
        assertEquals(2, MorphoUpdate.restoreLayoutPatches(ctx))
    }

    @Test fun aPatchEntryWithBothOpsAndAUrlIsRefusedAtParse() {
        val canonical = canonicalOf(setOps)
        val manifest = """{"version": 1, "channel": "stable", "modules": [], "layoutPatches": [{"layout": "home", "ops": $setOps, "url": "https://updates.example/x.mvp", "sha256": "${sha(canonical)}"}]}"""
        updater(manifest)
        assertEquals(MorphoUpdate.Status.CHECK_FAILED, MorphoUpdate.checkNow(ctx).status)
    }
}
