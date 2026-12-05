package com.morpho.runtime

import android.content.Context
import android.view.View
import android.widget.TextView
import com.morpho.core.view.ViewFactoryRegistry
import com.morpho.view.adapter.ViewAdapter
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import java.io.File
import java.security.MessageDigest

class AdapterV1 : ViewAdapter<TextView> { override fun createView(context: Context) = TextView(context) }
class AdapterV2 : ViewAdapter<TextView> { override fun createView(context: Context) = TextView(context) }

class ModuleV1 : MorphoModule {
    override fun install(scope: ModuleScope) { scope.registerAdapter("RtWidget", AdapterV1()) }
}
class ModuleV2 : MorphoModule {
    override fun install(scope: ModuleScope) { scope.registerAdapter("RtWidget", AdapterV2()) }
}
class ModuleBroken : MorphoModule {
    override fun install(scope: ModuleScope) {
        scope.registerAdapter("RtWidget", AdapterV2())
        error("boom")
    }
}
/** Registers one of each thing a module can add, so a failed replacement can be checked against all three. */
private object NoopAction : com.morpho.core.events.ActionHandler {
    override fun handle(
        context: Context,
        view: View,
        binding: com.morpho.core.parser.ActionBinding,
    ) {}
}

class ModuleEverything : MorphoModule {
    override fun install(scope: ModuleScope) {
        scope.registerAdapter("RtWidget", AdapterV1())
        scope.registerAction("rtAction", NoopAction)
        scope.registerService("rtService", "v1")
    }
}

class ModuleBrokenAfterRegistering : MorphoModule {
    override fun install(scope: ModuleScope) {
        scope.registerAdapter("RtWidget", AdapterV2())
        scope.registerAction("rtAction", NoopAction)
        scope.registerService("rtService", "v2")
        error("boom")
    }
}

class NotAModule

@RunWith(RobolectricTestRunner::class)
class MorphoModulesTest {
    private val ctx get() = RuntimeEnvironment.getApplication()
    private val sameLoader = ModuleClassLoaderFactory { _, _, parent -> parent }

    private fun file(content: String): Pair<File, String> {
        val f = File.createTempFile("mod", ".jar").apply { writeText(content); deleteOnExit() }
        val sha = MessageDigest.getInstance("SHA-256").digest(content.toByteArray()).joinToString("") { "%02x".format(it) }
        return f to sha
    }

    @After fun cleanup() { MorphoModules.unload("m"); ViewFactoryRegistry.unregister("RtWidget") }

    @Test fun tamperedStoredCopyIsReplacedNotTrusted() {
        val (f, sha) = file("v1-tamper")
        MorphoModules.load(ctx, "m", f, ModuleV1::class.java.name, sha, sameLoader)
        val stored = File(ctx.codeCacheDir, "morpho-modules").listFiles()!!.single { it.name.startsWith("m-$sha") }
        stored.setWritable(true); stored.writeText("tampered")
        MorphoModules.load(ctx, "m", f, ModuleV1::class.java.name, sha, sameLoader)
        assertEquals("v1-tamper", stored.readText())
    }

    @Test fun cleanupRemovesOldVersionsAndTempFilesButKeepsTheLoadedOne() {
        val (f1, sha1) = file("cleanup-v1")
        val (f2, sha2) = file("cleanup-v2")
        MorphoModules.load(ctx, "m", f1, ModuleV1::class.java.name, sha1, sameLoader)
        MorphoModules.load(ctx, "m", f2, ModuleV2::class.java.name, sha2, sameLoader)
        val dir = File(ctx.codeCacheDir, "morpho-modules")
        File(dir, "m-$sha2.jar.tmp").writeText("partial")
        File(dir, "gone-abc.jar").writeText("old unloaded module")
        val removed = MorphoModules.cleanup(ctx)
        assertEquals(3, removed)   // v1 copy, the tmp file, the unloaded module's copy
        assertTrue(dir.listFiles()!!.any { it.name.startsWith("m-$sha2.") && !it.name.endsWith(".tmp") })
        assertFalse(dir.listFiles()!!.any { it.name.startsWith("m-$sha1.") })
        assertEquals(0, MorphoModules.cleanup(ctx))
    }

    @Test fun loadRegistersAndUnloadRemoves() {
        val (f, sha) = file("v1")
        MorphoModules.load(ctx, "m", f, ModuleV1::class.java.name, sha, sameLoader)
        assertTrue(ViewFactoryRegistry.getAdapter("RtWidget") is AdapterV1)
        assertTrue(MorphoModules.unload("m"))
        assertNull(ViewFactoryRegistry.getAdapter("RtWidget"))
        assertFalse(MorphoModules.unload("m"))
    }

    @Test fun reloadReplacesCode() {
        val (f1, s1) = file("v1"); val (f2, s2) = file("v2")
        MorphoModules.load(ctx, "m", f1, ModuleV1::class.java.name, s1, sameLoader)
        MorphoModules.load(ctx, "m", f2, ModuleV2::class.java.name, s2, sameLoader)
        assertTrue(ViewFactoryRegistry.getAdapter("RtWidget") is AdapterV2)
        assertEquals(setOf("m"), MorphoModules.loadedNames())
        MorphoModules.unload("m")
        assertNull(ViewFactoryRegistry.getAdapter("RtWidget"))
    }

    @Test fun failedReloadKeepsPreviousVersion() {
        val (f1, s1) = file("v1"); val (f2, s2) = file("bad")
        MorphoModules.load(ctx, "m", f1, ModuleV1::class.java.name, s1, sameLoader)
        try { MorphoModules.load(ctx, "m", f2, ModuleBroken::class.java.name, s2, sameLoader); fail() } catch (e: IllegalStateException) {}
        assertTrue(ViewFactoryRegistry.getAdapter("RtWidget") is AdapterV1)
        assertNotNull(MorphoModules.get("m"))
    }

    @Test fun wrongHashIsRejected() {
        val (f, _) = file("v1")
        try { MorphoModules.load(ctx, "m", f, ModuleV1::class.java.name, "00".repeat(32), sameLoader); fail() } catch (e: com.morpho.core.error.MorphoModuleException) {}
        assertNull(MorphoModules.get("m"))
        assertNull(ViewFactoryRegistry.getAdapter("RtWidget"))
    }

    @Test fun entryMustBeAModuleAndNamesAreChecked() {
        val (f, sha) = file("v1")
        try { MorphoModules.load(ctx, "m", f, NotAModule::class.java.name, sha, sameLoader); fail() } catch (e: com.morpho.core.error.MorphoModuleException) {}
        try { MorphoModules.load(ctx, "../x", f, ModuleV1::class.java.name, sha, sameLoader); fail() } catch (e: com.morpho.core.error.MorphoModuleException) {}
    }

    @Test fun newInstanceCreatesModuleClasses() {
        val (f, sha) = file("v1")
        val m = MorphoModules.load(ctx, "m", f, ModuleV1::class.java.name, sha, sameLoader)
        assertTrue(m.newInstance(AdapterV2::class.java.name) is AdapterV2)
        assertSame(m, MorphoModules.get("m"))
    }

    @Test fun nonHexPinnedHashIsRejectedBeforeAnyFileIsTouched() {
        val (f, _) = file("v1-badpin")
        val ex = runCatching { MorphoModules.load(ctx, "m", f, ModuleV1::class.java.name, "../../evil", sameLoader) }.exceptionOrNull()
        assertTrue("expected MorphoModuleException, got $ex", ex is com.morpho.core.error.MorphoModuleException)
    }

    @Test fun aFailedReplacementLeavesTheRunningModuleInPlace() {
        val (f1, s1) = file("keep-v1")
        val (f2, s2) = file("broken-v2")
        MorphoModules.load(ctx, "m", f1, ModuleEverything::class.java.name, s1, sameLoader)
        val events = mutableListOf<ModuleEvent>()
        val listener = ModuleListener { event, _ -> events += event }
        MorphoModules.addListener(listener)
        try {
            try {
                MorphoModules.load(ctx, "m", f2, ModuleBrokenAfterRegistering::class.java.name, s2, sameLoader)
                fail("the broken install should throw")
            } catch (expected: IllegalStateException) {
                // the module failed on purpose
            }
        } finally {
            MorphoModules.removeListener(listener)
        }
        assertTrue("adapter", ViewFactoryRegistry.getAdapter("RtWidget") is AdapterV1)
        assertSame("action", NoopAction, com.morpho.core.events.ActionRegistry.getHandler("rtAction"))
        assertEquals("service", "v1", MorphoModules.service("rtService"))
        assertEquals(listOf(ModuleEvent.ROLLED_BACK), events)
        assertTrue(MorphoModules.unload("m"))
        assertNull(ViewFactoryRegistry.getAdapter("RtWidget"))
        assertNull(MorphoModules.service("rtService"))
    }

    @Test fun cleanupKeepsOnlyTheLoadedModulesOwnFile() {
        val (f, sha) = file("separator")
        MorphoModules.load(ctx, "a", f, ModuleV1::class.java.name, sha, sameLoader)
        val dir = File(ctx.codeCacheDir, "morpho-modules")
        // A module named "a-<hash>" stores a file whose name begins with the prefix of module "a".
        val impostor = File(dir, "a-$sha-${"0".repeat(64)}.jar").apply { writeText("another module") }
        MorphoModules.cleanup(ctx)
        assertTrue("the loaded module keeps its own copy", File(dir, "a-$sha.jar").exists())
        assertFalse("another module's copy is not kept", impostor.exists())
        assertTrue(MorphoModules.unload("a"))
    }
}
