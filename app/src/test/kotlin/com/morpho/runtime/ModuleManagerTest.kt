package com.morpho.runtime

import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import java.io.File
import java.security.MessageDigest

@RunWith(RobolectricTestRunner::class)
class ModuleManagerTest {
    private val ctx get() = RuntimeEnvironment.getApplication()
    private val same = ModuleClassLoaderFactory { _, _, parent -> parent }
    private val mgr = ModuleManager(same)

    @After fun cleanup() {
        for (n in listOf("a", "b", "c")) mgr.unload(n)
        MorphoModules.unregisterService("greeter")
    }

    private fun spec(name: String, version: Int, text: String, entry: String, deps: List<String> = emptyList(), badHash: Boolean = false): ModuleSpec {
        val f = File.createTempFile("mmod", ".jar").apply { writeText(text); deleteOnExit() }
        val sha = MessageDigest.getInstance("SHA-256").digest(text.toByteArray()).joinToString("") { "%02x".format(it) }
        return ModuleSpec(name, version, f, entry, if (badHash) "0".repeat(64) else sha, deps)
    }

    private val en = GreeterModuleEn::class.java.name
    private val ar = GreeterModuleAr::class.java.name
    private val empty = EmptyModule::class.java.name

    @Test fun dependenciesLoadFirst() {
        val r = mgr.apply(ctx, listOf(spec("b", 1, "b1", empty, listOf("a")), spec("a", 1, "a1", empty)))
        assertEquals(listOf("a", "b"), r.map { it.name })
        assertTrue(r.all { it.outcome == ModuleOutcome.LOADED })
    }

    @Test fun failedDependencySkipsDependents() {
        val r = mgr.apply(ctx, listOf(spec("a", 1, "a2", empty, badHash = true), spec("b", 1, "b2", empty, listOf("a")), spec("c", 1, "c2", empty)))
        assertEquals(ModuleOutcome.FAILED, r.first { it.name == "a" }.outcome)
        assertEquals(ModuleOutcome.SKIPPED_MISSING_DEPENDENCY, r.first { it.name == "b" }.outcome)
        assertEquals(ModuleOutcome.LOADED, r.first { it.name == "c" }.outcome)
        assertNull(MorphoModules.get("b"))
    }

    @Test fun circleIsRejected() {
        try {
            mgr.apply(ctx, listOf(spec("a", 1, "a3", empty, listOf("b")), spec("b", 1, "b3", empty, listOf("a"))))
            fail()
        } catch (e: com.morpho.core.error.MorphoModuleException) {
            assertEquals(com.morpho.core.error.MorphoException.Code.MODULE_DEPENDENCY, e.code)
        }
    }

    @Test fun unchangedOlderAndUpgrade() {
        mgr.apply(ctx, listOf(spec("a", 2, "a4", en)))
        assertEquals("hello", MorphoModules.serviceAs<Greeter>("greeter")?.greet())
        assertEquals(ModuleOutcome.UNCHANGED, mgr.apply(ctx, listOf(spec("a", 2, "a4", en))).single().outcome)
        assertEquals(ModuleOutcome.SKIPPED_OLDER_VERSION, mgr.apply(ctx, listOf(spec("a", 1, "a5", ar))).single().outcome)
        assertEquals("hello", MorphoModules.serviceAs<Greeter>("greeter")?.greet())
        assertEquals(ModuleOutcome.LOADED, mgr.apply(ctx, listOf(spec("a", 3, "a6", ar))).single().outcome)
        assertEquals(3, mgr.version("a"))
        assertEquals(ModuleOutcome.LOADED, mgr.apply(ctx, listOf(spec("a", 1, "a5", en)), allowDowngrade = true).single().outcome)
        assertEquals(1, mgr.version("a"))
    }

    @Test fun brokenUpgradeKeepsOldVersionRunning() {
        mgr.apply(ctx, listOf(spec("a", 1, "a7", en)))
        val r = mgr.apply(ctx, listOf(spec("a", 2, "a8", GreeterModuleBroken::class.java.name))).single()
        assertEquals(ModuleOutcome.FAILED, r.outcome)
        assertEquals(1, mgr.version("a"))
        assertEquals("hello", MorphoModules.serviceAs<Greeter>("greeter")?.greet())
    }

    @Test fun lazyModuleLoadsOnFirstEnsureWithItsDependencies() {
        mgr.registerLazy(listOf(spec("b", 1, "lz-b", empty, listOf("a")), spec("a", 1, "lz-a", en)))
        assertNull(MorphoModules.get("a"))
        assertTrue(mgr.isWaiting("b"))
        val r = mgr.ensure(ctx, "b")
        assertEquals(listOf("a", "b"), r.map { it.name })
        assertEquals("hello", MorphoModules.serviceAs<Greeter>("greeter")?.greet())
        assertTrue(!mgr.isWaiting("a") && !mgr.isWaiting("b"))
        assertTrue(mgr.ensure(ctx, "b").isEmpty())
    }

    @Test fun lazyModuleThatFailsStaysWaiting() {
        mgr.registerLazy(listOf(spec("c", 1, "lz-c", empty, badHash = true)))
        assertEquals(ModuleOutcome.FAILED, mgr.ensure(ctx, "c").single().outcome)
        assertTrue(mgr.isWaiting("c"))
        assertTrue(mgr.ensure(ctx, "unknown").isEmpty())
    }
}
