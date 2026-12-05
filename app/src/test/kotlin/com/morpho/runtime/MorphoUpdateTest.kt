package com.morpho.runtime

import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import java.io.File
import java.security.KeyPairGenerator
import java.security.MessageDigest
import java.security.Signature

@RunWith(RobolectricTestRunner::class)
class MorphoUpdateTest {
    private val ctx get() = RuntimeEnvironment.getApplication()
    private val same = ModuleClassLoaderFactory { _, _, parent -> parent }
    private val en = GreeterModuleEn::class.java.name
    private val ar = GreeterModuleAr::class.java.name

    @After fun cleanup() {
        MorphoUpdate.resetActivationForTests()
        for (n in MorphoModules.loadedNames()) MorphoModules.unload(n)
        MorphoModules.unregisterService("greeter")
        ctx.filesDir.resolve("morpho-update").deleteRecursively()
    }

    private fun sha(text: String): String =
        MessageDigest.getInstance("SHA-256").digest(text.toByteArray()).joinToString("") { "%02x".format(it) }

    private fun manifest(
        version: Long,
        module: String,
        moduleVersion: Int,
        body: String,
        entry: String,
        channel: String = "stable",
        extra: String = "",
        signature: String? = null,
    ): Pair<String, Map<String, ByteArray>> {
        val fileBytes = body.toByteArray()
        val file = File.createTempFile("upd", ".jar").apply { writeBytes(fileBytes); deleteOnExit() }
        val sigLine = signature?.let { """, "signature": "$it"""" } ?: ""
        val json = """{"version": $version, "channel": "$channel"$extra, "modules": [{"name": "$module", "version": $moduleVersion, "entryClass": "$entry", "sha256": "${sha(body)}", "url": "test://$module-$moduleVersion"$sigLine}]}"""
        return json to mapOf("test://$module-$moduleVersion" to fileBytes, "endpoint" to json.toByteArray())
    }

    private fun updater(
        bytes: Map<String, ByteArray>,
        channel: String = "stable",
        key: java.security.PublicKey? = null,
    ) {
        MorphoUpdate.configure(
            MorphoUpdate.Config(
                endpoint = "endpoint",
                channel = channel,
                publicKey = key,
                allowUnsigned = key == null,
                allowedEntryPackages = listOf("com.morpho"),
                manager = ModuleManager(same),
                fetch = { url, _, _ -> bytes[url] ?: throw java.io.IOException("no $url") },
            ),
        )
    }

    @Test fun appliesANewModule() {
        val (json, bytes) = manifest(1, "a", 1, "a1", en)
        updater(bytes + ("endpoint" to json.toByteArray()))
        val r = MorphoUpdate.checkNow(ctx)
        assertEquals(MorphoUpdate.Status.APPLIED, r.status)
        assertEquals("hello", MorphoModules.serviceAs<Greeter>("greeter")?.greet())
        assertEquals(fileBytes(bytes), r.totalBytes)
        assertEquals(1, MorphoUpdate.installed(ctx).single().version)
    }

    private fun manifestWithBase(baseId: String?): Pair<String, ByteArray> {
        val body = "payload"
        val base = baseId?.let { ", \"baseId\": \"$it\"" } ?: ""
        val json = """{"version": 4, "channel": "stable", "modules": [{"name": "a", "version": 1, "entryClass": "$en", "sha256": "${sha(body)}", "url": "test://base"$base}]}"""
        return json to body.toByteArray()
    }

    @Test fun aCrashWhileAnUpdateIsActiveIsRecordedWithItsCause() {
        val (json, bytes) = manifest(1, "a", 1, "a1", en)
        updater(bytes + ("endpoint" to json.toByteArray()))
        assertEquals(MorphoUpdate.Status.APPLIED, MorphoUpdate.checkNow(ctx).status)
        val previous = Thread.getDefaultUncaughtExceptionHandler()
        val chained = java.util.concurrent.atomic.AtomicReference<Throwable>()
        Thread.setDefaultUncaughtExceptionHandler { _, e -> chained.set(e) }
        try {
            MorphoUpdate.recordCrashes(ctx)
            val boom = IllegalStateException("module exploded")
            Thread.getDefaultUncaughtExceptionHandler().uncaughtException(Thread.currentThread(), boom)
            val record = MorphoUpdate.crashRecord(ctx)
            assertNotNull(record)
            assertEquals("java.lang.IllegalStateException", record!!.cause)
            assertTrue(record.detail.orEmpty(), record.detail.orEmpty().contains("module exploded"))
            assertTrue(record.modules.toString(), record.modules.contains("a:1"))
            assertSame("the crash still reaches the handler that was already installed", boom, chained.get())
            MorphoUpdate.confirmHealthy(ctx)
            assertNull("a healthy launch clears it", MorphoUpdate.crashRecord(ctx))
        } finally {
            Thread.setDefaultUncaughtExceptionHandler(previous)
        }
    }

    private fun configureForStaging() {
        MorphoUpdate.configure(
            MorphoUpdate.Config(
                endpoint = "endpoint",
                allowUnsigned = true,
                allowedEntryPackages = listOf("com.morpho"),
                manager = ModuleManager(same),
                loaderFactory = ModuleClassLoaderFactory { _, _, parent -> parent },
                fetch = { url, _, _ -> throw java.io.IOException("no $url") },
            ),
        )
    }

    @Test fun aStagedUpdateIsActivatedBeforeTheFirstInflate() {
        configureForStaging()
        MorphoUpdate.stage(ctx, "a", "a1".toByteArray(), 1, en, sha("a1"))
        val outcome = MorphoUpdate.startup(ctx)
        assertTrue(outcome.fromUpdate)
        assertEquals(listOf("a"), outcome.modules)
        assertFalse(outcome.timedOut)
        assertEquals("hello", MorphoModules.serviceAs<Greeter>("greeter")?.greet())
        assertSame("the decision is pinned for the process", outcome, MorphoUpdate.startup(ctx))
        assertSame(outcome, MorphoUpdate.activation())
    }

    @Test fun aSpentBudgetOpensOnTheKnownGoodGenerationAndKeepsIt() {
        MorphoUpdate.configure(
            MorphoUpdate.Config(
                endpoint = "endpoint",
                allowUnsigned = true,
                allowedEntryPackages = listOf("com.morpho"),
                manager = ModuleManager(same),
                loaderFactory = ModuleClassLoaderFactory { _, _, parent -> parent },
                activationBudgetMillis = 0,
                fetch = { url, _, _ -> throw java.io.IOException("no $url") },
            ),
        )
        MorphoUpdate.stage(ctx, "a", "a1".toByteArray(), 1, en, sha("a1"))
        val outcome = MorphoUpdate.startup(ctx)
        assertTrue(outcome.timedOut)
        assertFalse(outcome.fromUpdate)
        assertTrue("nothing is activated once the budget is spent", outcome.modules.isEmpty())
        assertTrue("the staged module stays staged for the next process", MorphoUpdate.staged(ctx).size == 1)
        assertTrue("nothing is registered", MorphoModules.loadedNames().isEmpty())
    }

    @Test fun aStagedModuleDoesNotLoadUntilActivation() {
        configureForStaging()
        val record = MorphoUpdate.stage(ctx, "a", "a1".toByteArray(), 1, en, sha("a1"))
        assertTrue(record.prepared)
        assertEquals(1, MorphoUpdate.staged(ctx).size)
        assertTrue("nothing is registered at stage time", MorphoModules.loadedNames().isEmpty())
        assertTrue(MorphoUpdate.installed(ctx).isEmpty())
        val reports = MorphoUpdate.activateStaged(ctx)
        assertEquals(ModuleOutcome.LOADED, reports.single().outcome)
        assertEquals("hello", MorphoModules.serviceAs<Greeter>("greeter")?.greet())
        assertTrue("activation clears the staged list", MorphoUpdate.staged(ctx).isEmpty())
        assertEquals(1, MorphoUpdate.installed(ctx).single().version)
    }

    @Test fun aStagedModuleWhoseBytesDoNotMatchItsHashIsRefused() {
        configureForStaging()
        try {
            MorphoUpdate.stage(ctx, "a", "a1".toByteArray(), 1, en, sha("something else"))
            org.junit.Assert.fail("a module whose bytes do not match its hash must not stage")
        } catch (e: com.morpho.core.error.MorphoUpdateException) {
            assertTrue(e.message.orEmpty(), e.message.orEmpty().contains("hash"))
        }
        assertTrue(MorphoUpdate.staged(ctx).isEmpty())
    }

    @Test fun activatingWithNothingStagedDoesNothing() {
        configureForStaging()
        assertTrue(MorphoUpdate.activateStaged(ctx).isEmpty())
    }

    @Test fun aModuleBuiltForAnotherBaseIsSkippedBeforeAnythingIsDownloaded() {
        val (json, body) = manifestWithBase("other.app:7:1.0")
        val requested = mutableListOf<String>()
        MorphoUpdate.configure(
            MorphoUpdate.Config(
                endpoint = "endpoint",
                allowUnsigned = true,
                allowedEntryPackages = listOf("com.morpho"),
                manager = ModuleManager(same),
                fetch = { url, _, _ ->
                    requested += url
                    if (url == "endpoint") json.toByteArray() else body
                },
            ),
        )
        val r = MorphoUpdate.checkNow(ctx)
        assertEquals(MorphoUpdate.Status.BASE_MISMATCH, r.status)
        assertEquals("only the manifest was fetched", listOf("endpoint"), requested)
        assertTrue(r.modules.isEmpty())
        assertTrue(MorphoUpdate.installed(ctx).isEmpty())
    }

    @Test fun aModuleBuiltForThisBaseApplies() {
        val (json, body) = manifestWithBase(MorphoUpdate.baseId(ctx))
        MorphoUpdate.configure(
            MorphoUpdate.Config(
                endpoint = "endpoint",
                allowUnsigned = true,
                allowedEntryPackages = listOf("com.morpho"),
                manager = ModuleManager(same),
                fetch = { url, _, _ -> if (url == "endpoint") json.toByteArray() else body },
            ),
        )
        assertEquals(MorphoUpdate.Status.APPLIED, MorphoUpdate.checkNow(ctx).status)
        assertEquals(1, MorphoUpdate.installed(ctx).single().version)
    }

    @Test fun aModuleNameCannotShapeThePathItIsWrittenTo() {
        val body = "payload"
        val json = """{"version": 3, "channel": "stable", "modules": [{"name": "../../escape", "version": 1, "entryClass": "$en", "sha256": "${sha(body)}", "url": "test://escape"}]}"""
        updater(mapOf("test://escape" to body.toByteArray(), "endpoint" to json.toByteArray()))
        val r = MorphoUpdate.checkNow(ctx)
        assertEquals(MorphoUpdate.Status.CHECK_FAILED, r.status)
        assertFalse("a module name never becomes part of a path", File(ctx.cacheDir.parentFile, "escape.jar").exists())
    }

    @Test fun notModifiedReusesTheCachedManifest() {
        val (json, bytes) = manifest(1, "a", 1, "a1", en)
        val seenEtags = mutableListOf<String?>()
        var calls = 0
        MorphoUpdate.configure(
            MorphoUpdate.Config(
                endpoint = "endpoint",
                allowUnsigned = true,
                allowedEntryPackages = listOf("com.morpho"),
                manager = ModuleManager(same),
                fetch = { url, _, _ -> bytes[url] ?: throw java.io.IOException("no $url") },
                manifestFetch = { _, etag, _, _ ->
                    seenEtags += etag
                    calls++
                    if (calls == 1) MorphoUpdate.ManifestResponse(json.toByteArray(), "e1") else MorphoUpdate.ManifestResponse(null, "e1")
                },
            ),
        )
        assertEquals(MorphoUpdate.Status.APPLIED, MorphoUpdate.checkNow(ctx).status)
        assertEquals(MorphoUpdate.Status.UP_TO_DATE, MorphoUpdate.checkNow(ctx).status)
        assertEquals(listOf(null, "e1"), seenEtags)
    }

    @Test fun aFailedCheckRetriesFromTheCachedManifest() {
        val (json, _) = manifest(1, "a", 1, "a1", en)
        var manifestCalls = 0
        var moduleCalls = 0
        MorphoUpdate.configure(
            MorphoUpdate.Config(
                endpoint = "endpoint",
                allowUnsigned = true,
                allowedEntryPackages = listOf("com.morpho"),
                manager = ModuleManager(same),
                fetch = { _, _, _ ->
                    moduleCalls++
                    if (moduleCalls == 1) throw java.io.IOException("flaky network")
                    "a1".toByteArray()
                },
                manifestFetch = { _, _, _, _ ->
                    manifestCalls++
                    if (manifestCalls == 1) MorphoUpdate.ManifestResponse(json.toByteArray(), "e1") else MorphoUpdate.ManifestResponse(null, "e1")
                },
            ),
        )
        assertEquals(MorphoUpdate.Status.MODULE_FAILED, MorphoUpdate.checkNow(ctx).status)
        val r = MorphoUpdate.checkNow(ctx)
        assertEquals(MorphoUpdate.Status.APPLIED, r.status)
        assertEquals(2, manifestCalls)
    }

    @Test fun serverCanRetractABadRelease() {
        val (j1, b1) = manifest(1, "a", 1, "a1", en)
        updater(b1 + ("endpoint" to j1.toByteArray()))
        MorphoUpdate.checkNow(ctx)
        val (j2, b2) = manifest(2, "a", 2, "a2", ar)
        updater(b2 + ("endpoint" to j2.toByteArray()))
        MorphoUpdate.checkNow(ctx)
        assertEquals("اهلا", MorphoModules.serviceAs<Greeter>("greeter")?.greet())

        // The kill switch: a new manifest that only orders a retraction.
        val retractJson = """{"version": 3, "channel": "stable", "retract": true, "modules": []}"""
        updater(mapOf("endpoint" to retractJson.toByteArray()))
        val r = MorphoUpdate.checkNow(ctx)
        assertEquals(MorphoUpdate.Status.RETRACTED, r.status)
        assertEquals("hello", MorphoModules.serviceAs<Greeter>("greeter")?.greet())
        assertEquals(1, MorphoUpdate.installed(ctx).single().version)
        assertEquals(MorphoUpdate.Status.UP_TO_DATE, MorphoUpdate.checkNow(ctx).status)
    }

    @Test fun retractNamesModulesAndReportsOnesWithoutHistory() {
        val (j1, b1) = manifest(1, "a", 1, "a1", en)
        updater(b1 + ("endpoint" to j1.toByteArray()))
        MorphoUpdate.checkNow(ctx)

        val retractJson = """{"version": 2, "channel": "stable", "retract": ["a", "ghost"], "modules": []}"""
        updater(mapOf("endpoint" to retractJson.toByteArray()))
        val r = MorphoUpdate.checkNow(ctx)
        assertEquals(MorphoUpdate.Status.RETRACTED, r.status)
        val byName = r.modules.associateBy { it.name }
        // a@1 was never updated, so it has no previous version; ghost was never installed.
        assertEquals("nothing to roll back to", byName["a"]?.error)
        assertEquals("nothing to roll back to", byName["ghost"]?.error)
        assertEquals("hello", MorphoModules.serviceAs<Greeter>("greeter")?.greet())
        assertEquals(1, MorphoUpdate.installed(ctx).single().version)
    }

    @Test fun aCrashLoopRollsAnUnconfirmedUpdateBack() {
        val (j1, b1) = manifest(1, "a", 1, "a1", en)
        updater(b1 + ("endpoint" to j1.toByteArray()))
        MorphoUpdate.checkNow(ctx)
        MorphoUpdate.confirmHealthy(ctx)

        val (j2, b2) = manifest(2, "a", 2, "a2", ar)
        updater(b2 + ("endpoint" to j2.toByteArray()))
        MorphoUpdate.checkNow(ctx)
        assertEquals("اهلا", MorphoModules.serviceAs<Greeter>("greeter")?.greet())

        // First restart without a confirmation: the update survives (budget is 2 launches).
        assertEquals(emptyList<String>(), MorphoUpdate.enforceHealth(ctx))
        assertEquals("اهلا", MorphoModules.serviceAs<Greeter>("greeter")?.greet())
        // Second restart: the app keeps dying unconfirmed, so the update is rolled back.
        assertEquals(listOf("a"), MorphoUpdate.enforceHealth(ctx))
        assertEquals("hello", MorphoModules.serviceAs<Greeter>("greeter")?.greet())
        assertEquals(1, MorphoUpdate.installed(ctx).single().version)
        // And later launches are clean.
        assertEquals(emptyList<String>(), MorphoUpdate.enforceHealth(ctx))
    }

    @Test fun aConfirmedUpdateIsNeverRolledBack() {
        val (j1, b1) = manifest(1, "a", 1, "a1", en)
        updater(b1 + ("endpoint" to j1.toByteArray()))
        MorphoUpdate.checkNow(ctx)
        val (j2, b2) = manifest(2, "a", 2, "a2", ar)
        updater(b2 + ("endpoint" to j2.toByteArray()))
        MorphoUpdate.checkNow(ctx)
        MorphoUpdate.confirmHealthy(ctx)
        assertEquals(emptyList<String>(), MorphoUpdate.enforceHealth(ctx))
        assertEquals(emptyList<String>(), MorphoUpdate.enforceHealth(ctx))
        assertEquals("اهلا", MorphoModules.serviceAs<Greeter>("greeter")?.greet())
        assertEquals(2, MorphoUpdate.installed(ctx).single().version)
    }

    @Test fun progressReportsDownloadBytes() {
        val body = ByteArray(40 * 1024) { 'x'.code.toByte() }
        val server = com.sun.net.httpserver.HttpServer.create(java.net.InetSocketAddress("127.0.0.1", 0), 0)
        server.createContext("/m.jar") { ex ->
            ex.sendResponseHeaders(200, body.size.toLong())
            ex.responseBody.use { it.write(body) }
        }
        server.start()
        try {
            val url = "http://127.0.0.1:${server.address.port}/m.jar"
            val hex = MessageDigest.getInstance("SHA-256").digest(body).joinToString("") { "%02x".format(it) }
            val json = """{"version": 1, "channel": "stable", "modules": [{"name": "a", "version": 1, "entryClass": "$en", "sha256": "$hex", "url": "$url"}]}"""
            val events = java.util.Collections.synchronizedList(mutableListOf<Triple<String?, Long, Long>>())
            MorphoUpdate.configure(
                MorphoUpdate.Config(
                    endpoint = "endpoint",
                    allowUnsigned = true,
                    allowInsecureHttp = true,
                    allowedHosts = setOf("127.0.0.1"),
                    allowedEntryPackages = listOf("com.morpho"),
                    manager = ModuleManager(same),
                    manifestFetch = { _, _, _, _ -> MorphoUpdate.ManifestResponse(json.toByteArray(), null) },
                    onProgress = { m, read, total -> events += Triple(m, read, total) },
                ),
            )
            val r = MorphoUpdate.checkNow(ctx)
            assertEquals(MorphoUpdate.Status.APPLIED, r.status)
            assertTrue(events.isNotEmpty())
            // Reads grow monotonically up to the body size, all tagged with the module name.
            assertEquals(events.map { it.second }, events.map { it.second }.sorted())
            assertEquals(body.size.toLong(), events.last().second)
            assertEquals(body.size.toLong(), events.last().third)
            assertTrue(events.all { it.first == "a" })
        } finally {
            server.stop(0)
        }
    }

    @Test fun aMeteredNetworkDefersTheCheckBeforeAnyBytesMove() {
        val (json, bytes) = manifest(1, "a", 1, "a1", en)
        var fetchCalls = 0
        MorphoUpdate.configure(
            MorphoUpdate.Config(
                endpoint = "endpoint",
                allowUnsigned = true,
                allowedEntryPackages = listOf("com.morpho"),
                manager = ModuleManager(same),
                fetch = { url, _, _ -> fetchCalls++; bytes[url] ?: throw java.io.IOException("no $url") },
                requireUnmetered = true,
                meteredCheck = { true },
            ),
        )
        val r = MorphoUpdate.checkNow(ctx)
        assertEquals(MorphoUpdate.Status.METERED_DEFERRED, r.status)
        assertEquals(0, fetchCalls)
        assertTrue(MorphoUpdate.installed(ctx).isEmpty())
    }

    @Test fun anUnmeteredNetworkChecksNormally() {
        val (json, bytes) = manifest(1, "a", 1, "a1", en)
        MorphoUpdate.configure(
            MorphoUpdate.Config(
                endpoint = "endpoint",
                allowUnsigned = true,
                allowedEntryPackages = listOf("com.morpho"),
                manager = ModuleManager(same),
                fetch = { url, _, _ -> bytes[url] ?: throw java.io.IOException("no $url") },
                requireUnmetered = true,
                meteredCheck = { false },
            ),
        )
        assertEquals(MorphoUpdate.Status.APPLIED, MorphoUpdate.checkNow(ctx).status)
    }

    @Test fun metricsAccumulateAcrossUpdates() {
        val (j1, b1) = manifest(1, "a", 1, "a1", en)
        updater(b1 + ("endpoint" to j1.toByteArray()))
        MorphoUpdate.checkNow(ctx)
        val (j2, b2) = manifest(2, "a", 2, "a2-longer-body", ar)
        updater(b2 + ("endpoint" to j2.toByteArray()))
        MorphoUpdate.checkNow(ctx)

        val m = MorphoUpdate.metrics(ctx)
        assertEquals(2, m.totalApplies)
        assertEquals(2L + "a2-longer-body".toByteArray().size, m.totalBytes)
        val a = m.modules.single()
        assertEquals("a", a.name)
        assertEquals(2, a.applyCount)
        assertEquals("a2-longer-body".toByteArray().size.toLong(), a.lastApplyBytes)
        assertEquals(2L + "a2-longer-body".toByteArray().size, a.totalApplyBytes)
    }

    @Test fun aPatchChainPicksTheHopForTheInstalledVersion() {
        val (j1, b1) = manifest(1, "a", 1, "a1", en)
        updater(b1 + ("endpoint" to j1.toByteArray()))
        MorphoUpdate.checkNow(ctx)

        val patchFrom1 = com.morpho.core.patch.ByteDelta.diff("a1".toByteArray(), "a3".toByteArray())
        val patchFrom2 = com.morpho.core.patch.ByteDelta.diff("a2".toByteArray(), "a3".toByteArray())
        val json = """{"version": 2, "channel": "stable", "modules": [{"name": "a", "version": 3, "entryClass": "$ar", "sha256": "${sha("a3")}", "patches": [{"from": 1, "patchUrl": "test://p13"}, {"from": 2, "patchUrl": "test://p23"}]}]}"""
        updater(mapOf("endpoint" to json.toByteArray(), "test://p13" to patchFrom1, "test://p23" to patchFrom2))
        val r = MorphoUpdate.checkNow(ctx)
        assertEquals(MorphoUpdate.Status.APPLIED, r.status)
        // The hop for the installed version (1) was the one downloaded, not the other hop.
        assertEquals(patchFrom1.size.toLong(), r.totalBytes)
        assertEquals(3, MorphoUpdate.installed(ctx).single().version)
    }

    @Test fun aPatchChainFallsBackToTheFullFileWhenNoHopMatches() {
        val (j1, b1) = manifest(1, "a", 1, "a1", en)
        updater(b1 + ("endpoint" to j1.toByteArray()))
        MorphoUpdate.checkNow(ctx)

        val patchFrom2 = com.morpho.core.patch.ByteDelta.diff("a2".toByteArray(), "a3".toByteArray())
        val json = """{"version": 2, "channel": "stable", "modules": [{"name": "a", "version": 3, "entryClass": "$ar", "sha256": "${sha("a3")}", "url": "test://a-3", "patches": [{"from": 2, "patchUrl": "test://p23"}]}]}"""
        updater(mapOf("endpoint" to json.toByteArray(), "test://p23" to patchFrom2, "test://a-3" to "a3".toByteArray()))
        val r = MorphoUpdate.checkNow(ctx)
        assertEquals(MorphoUpdate.Status.APPLIED, r.status)
        assertEquals("a3".toByteArray().size.toLong(), r.totalBytes)
        assertEquals(3, MorphoUpdate.installed(ctx).single().version)
    }

    @Test fun aPatchChainWithNoMatchingHopAndNoFullFileFailsClearly() {
        val (j1, b1) = manifest(1, "a", 1, "a1", en)
        updater(b1 + ("endpoint" to j1.toByteArray()))
        MorphoUpdate.checkNow(ctx)

        val patchFrom2 = com.morpho.core.patch.ByteDelta.diff("a2".toByteArray(), "a3".toByteArray())
        val json = """{"version": 2, "channel": "stable", "modules": [{"name": "a", "version": 3, "entryClass": "$ar", "sha256": "${sha("a3")}", "patches": [{"from": 2, "patchUrl": "test://p23"}]}]}"""
        updater(mapOf("endpoint" to json.toByteArray(), "test://p23" to patchFrom2))
        val r = MorphoUpdate.checkNow(ctx)
        assertEquals(MorphoUpdate.Status.MODULE_FAILED, r.status)
        assertTrue(r.modules.single().error!!.contains("no patch from the installed version"))
        assertEquals(1, MorphoUpdate.installed(ctx).single().version)
    }

    private fun fileBytes(bytes: Map<String, ByteArray>): Long = bytes.entries.first { it.key.startsWith("test://") }.value.size.toLong()

    @Test fun moduleDownloadsRunInParallel() {
        val names = listOf("a", "b", "c")
        val mods = names.joinToString(",") { n ->
            """{"name": "$n", "version": 1, "entryClass": "$en", "sha256": "${sha(n)}", "url": "test://$n-1"}"""
        }
        val json = """{"version": 1, "channel": "stable", "modules": [$mods]}"""
        val bodies = names.associate { "test://$it-1" to it.toByteArray() } + ("endpoint" to json.toByteArray())
        val latch = java.util.concurrent.CountDownLatch(3)
        val inFlight = java.util.concurrent.atomic.AtomicInteger()
        val maxInFlight = java.util.concurrent.atomic.AtomicInteger()
        MorphoUpdate.configure(
            MorphoUpdate.Config(
                endpoint = "endpoint",
                allowUnsigned = true,
                allowedEntryPackages = listOf("com.morpho"),
                manager = ModuleManager(same),
                fetch = { url, _, _ ->
                    if (url.startsWith("test://")) {
                        val now = inFlight.incrementAndGet()
                        maxInFlight.accumulateAndGet(now) { a, b -> maxOf(a, b) }
                        latch.countDown()
                        // Wait until every download has started. Sequential downloads hit the timeout and
                        // this test then fails on maxInFlight staying at 1.
                        latch.await(5, java.util.concurrent.TimeUnit.SECONDS)
                        inFlight.decrementAndGet()
                    }
                    bodies[url] ?: throw java.io.IOException("no $url")
                },
            ),
        )
        val r = MorphoUpdate.checkNow(ctx)
        assertEquals(MorphoUpdate.Status.APPLIED, r.status)
        assertEquals(3, r.modules.size)
        assertEquals(3, maxInFlight.get())
        assertEquals(names.sorted(), MorphoUpdate.installed(ctx).map { it.name }.sorted())
    }

    @Test fun sameManifestVersionIsUpToDate() {
        val (json, bytes) = manifest(1, "a", 1, "a1", en)
        updater(bytes + ("endpoint" to json.toByteArray()))
        MorphoUpdate.checkNow(ctx)
        assertEquals(MorphoUpdate.Status.UP_TO_DATE, MorphoUpdate.checkNow(ctx).status)
    }

    @Test fun newerManifestReplacesAndRollbackRestores() {
        val (j1, b1) = manifest(1, "a", 1, "a1", en)
        updater(b1 + ("endpoint" to j1.toByteArray()))
        MorphoUpdate.checkNow(ctx)
        assertEquals("hello", MorphoModules.serviceAs<Greeter>("greeter")?.greet())

        val (j2, b2) = manifest(2, "a", 2, "a2", ar)
        updater(b2 + ("endpoint" to j2.toByteArray()))
        val r2 = MorphoUpdate.checkNow(ctx)
        assertEquals(MorphoUpdate.Status.APPLIED, r2.status)
        assertEquals("اهلا", MorphoModules.serviceAs<Greeter>("greeter")?.greet())
        assertEquals(2, MorphoUpdate.installed(ctx).single().version)
        assertEquals(1, MorphoUpdate.installed(ctx).single().previousVersion)

        assertTrue(MorphoUpdate.rollback(ctx, "a"))
        assertEquals("hello", MorphoModules.serviceAs<Greeter>("greeter")?.greet())
        assertEquals(1, MorphoUpdate.installed(ctx).single().version)
    }

    @Test fun channelMustMatch() {
        val (json, bytes) = manifest(1, "a", 1, "a1", en, channel = "beta")
        updater(bytes + ("endpoint" to json.toByteArray()), channel = "stable")
        assertEquals(MorphoUpdate.Status.WRONG_CHANNEL, MorphoUpdate.checkNow(ctx).status)
        assertNull(MorphoModules.serviceAs<Greeter>("greeter"))
    }

    @Test fun versionTargetingSkipsOtherApps() {
        val (json, bytes) = manifest(1, "a", 1, "a1", en, extra = """, "minAppVersion": 999999""")
        updater(bytes + ("endpoint" to json.toByteArray()))
        assertEquals(MorphoUpdate.Status.APP_VERSION_NOT_TARGETED, MorphoUpdate.checkNow(ctx).status)
    }

    @Test fun zeroRolloutReachesNobody() {
        val (json, bytes) = manifest(1, "a", 1, "a1", en, extra = """, "rollout": 0""")
        updater(bytes + ("endpoint" to json.toByteArray()))
        assertEquals(MorphoUpdate.Status.NOT_IN_ROLLOUT, MorphoUpdate.checkNow(ctx).status)
    }

    @Test fun signatureIsRequiredAndChecked() {
        val kpg = KeyPairGenerator.getInstance("RSA").apply { initialize(2048) }
        val pair = kpg.generateKeyPair()
        val body = "a1"
        val sig = Signature.getInstance("SHA256withRSA").run {
            initSign(pair.private)
            update(SignatureModuleVerifier.signedEntryText("a", 1, en, sha(body)))
            android.util.Base64.encodeToString(sign(), android.util.Base64.DEFAULT)
        }
        val (json, bytes) = manifest(1, "a", 1, body, en, signature = sig)
        updater(bytes + ("endpoint" to json.toByteArray()), key = pair.public)
        assertEquals(MorphoUpdate.Status.APPLIED, MorphoUpdate.checkNow(ctx).status)
    }

    private fun signEntry(
        pair: java.security.KeyPair,
        name: String,
        version: Int,
        entry: String,
        body: String,
    ): String =
        Signature.getInstance("SHA256withRSA").run {
            initSign(pair.private)
            update(SignatureModuleVerifier.signedEntryText(name, version, entry, sha(body)))
            android.util.Base64.encodeToString(sign(), android.util.Base64.NO_WRAP)
        }

    @Test fun signatureBindsVersionAndEntryClass() {
        val pair = KeyPairGenerator.getInstance("RSA").apply { initialize(2048) }.generateKeyPair()
        // Signed for version 1 and class `en`; the manifest claims version 2 and class `ar`.
        val sigForOther = signEntry(pair, "a", 1, en, "a1")
        val (jv, bv) = manifest(1, "a", 2, "a1", en, signature = sigForOther)
        updater(bv + ("endpoint" to jv.toByteArray()), key = pair.public)
        assertEquals(MorphoUpdate.Status.SIGNATURE_INVALID, MorphoUpdate.checkNow(ctx).status)
        val (jc, bc) = manifest(1, "a", 1, "a1", ar, signature = sigForOther)
        updater(bc + ("endpoint" to jc.toByteArray()), key = pair.public)
        assertEquals(MorphoUpdate.Status.SIGNATURE_INVALID, MorphoUpdate.checkNow(ctx).status)
        // The old name+hash-only signature no longer works for manifests.
        val oldStyle = Signature.getInstance("SHA256withRSA").run {
            initSign(pair.private)
            update(SignatureModuleVerifier.signedText("a", sha("a1")))
            android.util.Base64.encodeToString(sign(), android.util.Base64.NO_WRAP)
        }
        val (jo, bo) = manifest(1, "a", 1, "a1", en, signature = oldStyle)
        updater(bo + ("endpoint" to jo.toByteArray()), key = pair.public)
        assertEquals(MorphoUpdate.Status.SIGNATURE_INVALID, MorphoUpdate.checkNow(ctx).status)
    }

    @Test fun editedStateCannotAimARollbackAtAnotherClass() {
        val pair = KeyPairGenerator.getInstance("RSA").apply { initialize(2048) }.generateKeyPair()
        val (j1, b1) = manifest(1, "a", 1, "a1", en, signature = signEntry(pair, "a", 1, en, "a1"))
        updater(b1 + ("endpoint" to j1.toByteArray()), key = pair.public)
        assertEquals(MorphoUpdate.Status.APPLIED, MorphoUpdate.checkNow(ctx).status)
        val (j2, b2) = manifest(2, "a", 2, "a2", ar, signature = signEntry(pair, "a", 2, ar, "a2"))
        updater(b2 + ("endpoint" to j2.toByteArray()), key = pair.public)
        assertEquals(MorphoUpdate.Status.APPLIED, MorphoUpdate.checkNow(ctx).status)
        val f = ctx.filesDir.resolve("morpho-update/state.json")
        f.writeText(f.readText().replace("\"previousEntryClass\":\"$en\"", "\"previousEntryClass\":\"$ar\""))
        assertTrue(f.readText().contains("\"previousEntryClass\":\"$ar\""))
        updater(b2 + ("endpoint" to j2.toByteArray()), key = pair.public) // configure() drops the in-memory state
        try {
            MorphoUpdate.rollback(ctx, "a")
            org.junit.Assert.fail("must refuse")
        } catch (e: com.morpho.core.error.MorphoUpdateException) {
            assertEquals(com.morpho.core.error.MorphoException.Code.UPDATE_STATE, e.code)
        }
    }

    @Test fun badSignatureAppliesNothing() {
        val kpg = KeyPairGenerator.getInstance("RSA").apply { initialize(2048) }
        val pair = kpg.generateKeyPair()
        val (json, bytes) = manifest(1, "a", 1, "a1", en, signature = android.util.Base64.encodeToString("junk".toByteArray(), android.util.Base64.DEFAULT))
        updater(bytes + ("endpoint" to json.toByteArray()), key = pair.public)
        assertEquals(MorphoUpdate.Status.SIGNATURE_INVALID, MorphoUpdate.checkNow(ctx).status)
        assertNull(MorphoModules.serviceAs<Greeter>("greeter"))
        assertTrue(MorphoUpdate.installed(ctx).isEmpty())
    }

    @Test fun endpointFailureKeepsEverything() {
        updater(emptyMap())
        val r = MorphoUpdate.checkNow(ctx)
        assertEquals(MorphoUpdate.Status.CHECK_FAILED, r.status)
        assertEquals(r, MorphoUpdate.lastReport())
    }

    @Test fun failedModuleKeepsPreviousVersion() {
        val (j1, b1) = manifest(1, "a", 1, "a1", en)
        updater(b1 + ("endpoint" to j1.toByteArray()))
        MorphoUpdate.checkNow(ctx)
        assertEquals("hello", MorphoModules.serviceAs<Greeter>("greeter")?.greet())
        // Manifest 2 names a hash nothing matches: the load must fail and v1 must stay.
        val badJson = """{"version": 2, "channel": "stable", "modules": [{"name": "a", "version": 2, "entryClass": "$ar", "sha256": "${"0".repeat(64)}", "url": "test://a-2"}]}"""
        updater(mapOf("endpoint" to badJson.toByteArray(), "test://a-2" to "a2".toByteArray()))
        val r = MorphoUpdate.checkNow(ctx)
        assertEquals(MorphoUpdate.Status.MODULE_FAILED, r.status)
        assertEquals("hello", MorphoModules.serviceAs<Greeter>("greeter")?.greet())
        assertEquals(1, MorphoUpdate.installed(ctx).single().version)
    }

    @Test fun patchPathAppliesToTheStoredCopy() {
        val (j1, b1) = manifest(1, "a", 1, "a1", en)
        updater(b1 + ("endpoint" to j1.toByteArray()))
        MorphoUpdate.checkNow(ctx)
        val patch = com.morpho.core.patch.ByteDelta.diff("a1".toByteArray(), "a2".toByteArray())
        val patchJson = """{"version": 2, "channel": "stable", "modules": [{"name": "a", "version": 2, "entryClass": "$ar", "sha256": "${sha("a2")}", "patchUrl": "test://patch"}]}"""
        updater(mapOf("endpoint" to patchJson.toByteArray(), "test://patch" to patch))
        val r = MorphoUpdate.checkNow(ctx)
        assertEquals(r.modules.map { listOf(it.name, it.outcome, it.error) }.toString(), MorphoUpdate.Status.APPLIED, r.status)
        assertEquals("اهلا", MorphoModules.serviceAs<Greeter>("greeter")?.greet())
        assertEquals(patch.size.toLong(), r.totalBytes)
    }

    @Test fun aSavedLayoutPatchComesBackAtStartAndTamperingDropsIt() {
        val ops = org.json.JSONArray("""[{"op":"set","target":"root","attrs":{"text":"hi"}}]""")
        val json = """{"version": 1, "channel": "stable", "modules": [], "layoutPatches": [{"layout": "activity_main", "ops": $ops, "sha256": "${sha(MorphoUpdate.canonicalJson(ops))}"}]}"""
        updater(mapOf("endpoint" to json.toByteArray()))
        assertEquals(MorphoUpdate.Status.APPLIED, MorphoUpdate.checkNow(ctx).status)
        val stored = ctx.filesDir.resolve("morpho-update/layout-patches/activity_main.mvp")
        assertTrue(stored.isFile)
        // A restart: the registry starts empty and the stored envelope must verify and register.
        com.morpho.core.inflate.ViewPatches.unregister("activity_main")
        assertEquals(1, MorphoUpdate.restoreLayoutPatches(ctx))
        // One flipped byte must never register; the file is dropped so the next check re-applies it.
        val bytes = stored.readBytes()
        bytes[bytes.size - 1] = (bytes[bytes.size - 1] + 1).toByte()
        stored.writeBytes(bytes)
        com.morpho.core.inflate.ViewPatches.unregister("activity_main")
        assertEquals(0, MorphoUpdate.restoreLayoutPatches(ctx))
        assertFalse(stored.exists())
    }

    @Test fun stateSurvivesARestart() {
        val (json, bytes) = manifest(1, "a", 1, "a1", en)
        updater(bytes + ("endpoint" to json.toByteArray()))
        MorphoUpdate.checkNow(ctx)
        assertTrue(ctx.filesDir.resolve("morpho-update/state.json").isFile)
        assertNotNull(ctx.filesDir.resolve("morpho-update/state.json").readText().let { org.json.JSONObject(it).optString("installId") }.ifEmpty { null })
    }
}
