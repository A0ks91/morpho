package com.morpho.runtime

import org.junit.After
import org.junit.Assert.assertEquals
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

/** A contract the host app defines and modules implement. */
interface Greeter { fun greet(): String }
class GreeterEn : Greeter { override fun greet() = "hello" }
class GreeterAr : Greeter { override fun greet() = "اهلا" }

class GreeterModuleEn : MorphoModule {
    override fun install(scope: ModuleScope) { scope.registerService("greeter", GreeterEn()) }
}
class GreeterModuleAr : MorphoModule {
    override fun install(scope: ModuleScope) { scope.registerService("greeter", GreeterAr()) }
}
class GreeterModuleBroken : MorphoModule {
    override fun install(scope: ModuleScope) {
        scope.registerService("greeter", GreeterAr())
        error("boom")
    }
}
class EmptyModule : MorphoModule {
    override fun install(scope: ModuleScope) {}
}

@RunWith(RobolectricTestRunner::class)
class MorphoModuleServicesTest {
    private val ctx get() = RuntimeEnvironment.getApplication()
    private val sameLoader = ModuleClassLoaderFactory { _, _, parent -> parent }

    private fun file(content: String): Pair<File, String> {
        val f = File.createTempFile("mod", ".jar").apply { writeText(content); deleteOnExit() }
        val sha = MessageDigest.getInstance("SHA-256").digest(content.toByteArray()).joinToString("") { "%02x".format(it) }
        return f to sha
    }

    @After fun cleanup() {
        MorphoModules.unload("m")
        MorphoModules.unload("m2")
        MorphoModules.unregisterService("greeter")
    }

    @Test fun moduleServiceIsVisibleToHost() {
        val (f, sha) = file("svc1")
        MorphoModules.load(ctx, "m", f, GreeterModuleEn::class.java.name, sha, sameLoader)
        assertEquals("hello", MorphoModules.serviceAs<Greeter>("greeter")?.greet())
        assertSame(MorphoModules.service("greeter"), MorphoModules.service("greeter"))
    }

    @Test fun hostDefaultIsRestoredAfterUnload() {
        MorphoModules.registerService("greeter", GreeterEn())
        val (f, sha) = file("svc2")
        MorphoModules.load(ctx, "m", f, GreeterModuleAr::class.java.name, sha, sameLoader)
        assertEquals("اهلا", MorphoModules.serviceAs<Greeter>("greeter")?.greet())
        MorphoModules.unload("m")
        assertEquals("hello", MorphoModules.serviceAs<Greeter>("greeter")?.greet())
    }

    @Test fun replacingModuleSwapsService() {
        val (f1, s1) = file("svc3a"); val (f2, s2) = file("svc3b")
        MorphoModules.load(ctx, "m", f1, GreeterModuleEn::class.java.name, s1, sameLoader)
        MorphoModules.load(ctx, "m", f2, GreeterModuleAr::class.java.name, s2, sameLoader)
        assertEquals("اهلا", MorphoModules.serviceAs<Greeter>("greeter")?.greet())
    }

    @Test fun failedReplaceRestoresOldService() {
        val (f1, s1) = file("svc4a"); val (f2, s2) = file("svc4b")
        MorphoModules.load(ctx, "m", f1, GreeterModuleEn::class.java.name, s1, sameLoader)
        try {
            MorphoModules.load(ctx, "m", f2, GreeterModuleBroken::class.java.name, s2, sameLoader)
            fail()
        } catch (e: IllegalStateException) {}
        assertEquals("hello", MorphoModules.serviceAs<Greeter>("greeter")?.greet())
    }

    @Test fun unloadWithoutHostDefaultRemovesService() {
        val (f, sha) = file("svc5")
        MorphoModules.load(ctx, "m", f, GreeterModuleEn::class.java.name, sha, sameLoader)
        MorphoModules.unload("m")
        assertNull(MorphoModules.service("greeter"))
    }

    @Test fun unloadingNonCurrentModuleKeepsCurrentService() {
        val (f1, s1) = file("svc6a"); val (f2, s2) = file("svc6b")
        MorphoModules.load(ctx, "m", f1, GreeterModuleEn::class.java.name, s1, sameLoader)
        MorphoModules.load(ctx, "m2", f2, GreeterModuleAr::class.java.name, s2, sameLoader)
        // m's registration is no longer current; unloading it must not clobber m2's.
        MorphoModules.unload("m")
        assertEquals("اهلا", MorphoModules.serviceAs<Greeter>("greeter")?.greet())
    }

    @Test fun listenerSeesLoadReplaceRollbackUnload() {
        val events = ArrayList<Pair<ModuleEvent, String>>()
        val listener = ModuleListener { e, name -> events += e to name }
        MorphoModules.addListener(listener)
        try {
            val (f1, s1) = file("svc7a")
            MorphoModules.load(ctx, "m", f1, GreeterModuleEn::class.java.name, s1, sameLoader)
            val (f2, s2) = file("svc7b")
            MorphoModules.load(ctx, "m", f2, GreeterModuleAr::class.java.name, s2, sameLoader)
            val (f3, s3) = file("svc7c")
            try {
                MorphoModules.load(ctx, "m", f3, GreeterModuleBroken::class.java.name, s3, sameLoader)
                fail()
            } catch (e: IllegalStateException) {}
            MorphoModules.unload("m")
        } finally {
            MorphoModules.removeListener(listener)
        }
        assertEquals(
            listOf(
                ModuleEvent.LOADED to "m",
                ModuleEvent.REPLACED to "m",
                ModuleEvent.ROLLED_BACK to "m",
                ModuleEvent.UNLOADED to "m"
            ),
            events
        )
    }

    @Test fun hostCanLoadArbitraryClassFromModule() {
        val (f, sha) = file("svc8")
        MorphoModules.load(ctx, "m", f, EmptyModule::class.java.name, sha, sameLoader)
        val cls = MorphoModules.loadClass("m", GreeterAr::class.java.name)
        assertEquals(GreeterAr::class.java.name, cls?.name)
        assertEquals("اهلا", (MorphoModules.newInstance("m", GreeterAr::class.java.name) as Greeter).greet())
        assertNull(MorphoModules.loadClass("missing", GreeterAr::class.java.name))
    }
}
