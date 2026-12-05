package com.morpho.runtime

import android.content.Context
import java.io.File

/** One module in an update: what to load, which version it is, its pinned hash and which modules it needs first. */
public class ModuleSpec
    @JvmOverloads
    public constructor(
        public val name: String,
        public val version: Int,
        public val file: File,
        public val entryClass: String,
        public val sha256: String,
        public val dependsOn: List<String> = emptyList(),
    )

/** How one module ended up in an [ModuleManager.apply] call. */
public enum class ModuleOutcome {
    LOADED,
    UNCHANGED,
    SKIPPED_OLDER_VERSION,
    SKIPPED_MISSING_DEPENDENCY,

    /**
     * The module was built for another base build than this one, so it was never downloaded. Only
     * MorphoUpdate's manifest path produces this: [ModuleManager.apply] itself never sees the module.
     */
    BASE_MISMATCH,
    FAILED,
}

/** Result for one module, with the time the load took (0 when nothing was loaded). */
public class ModuleResult(
    public val name: String,
    public val outcome: ModuleOutcome,
    public val millis: Long,
    public val error: Throwable? = null,
)

/**
 * Applies a set of modules in one go: dependencies load first, an older version never replaces a newer one,
 * an unchanged module is not loaded again, and a module whose dependency failed is skipped. A failed module
 * keeps its previous version running (see [MorphoModules.load]). Other modules are not affected by one failure.
 */
public class ModuleManager(
    private val factory: ModuleClassLoaderFactory = MorphoModules.dexClassLoaderFactory,
    private val nowNanos: () -> Long = System::nanoTime,
) {
    private val versions = java.util.concurrent.ConcurrentHashMap<String, Int>()

    private val lazySpecs = java.util.concurrent.ConcurrentHashMap<String, ModuleSpec>()

    /**
     * Remembers modules to load later, on the first [ensure] call, so app start does not pay for code that may never be
     * used. Nothing is opened or hashed until then. A new spec for the same name replaces the older waiting one.
     */
    public fun registerLazy(specs: List<ModuleSpec>) {
        for (s in specs) lazySpecs[s.name] = s
    }

    /** True while [name] is waiting to be loaded by [ensure]. */
    public fun isWaiting(name: String): Boolean = lazySpecs.containsKey(name)

    /**
     * Loads a waiting module (and the waiting modules it depends on) if it is not loaded yet; later calls cost one map
     * lookup. Returns the results of what was applied, empty when there was nothing to do. A module that failed to load
     * stays waiting, so a later call can try again.
     */
    @Synchronized
    public fun ensure(
        context: Context,
        name: String,
    ): List<ModuleResult> {
        if (!lazySpecs.containsKey(name)) return emptyList()
        val needed = LinkedHashMap<String, ModuleSpec>()

        fun collect(n: String) {
            val s = lazySpecs[n] ?: return
            if (needed.put(n, s) != null) return
            for (d in s.dependsOn) collect(d)
        }
        collect(name)
        val results = apply(context, needed.values.toList())
        for (r in results) if (r.outcome == ModuleOutcome.LOADED || r.outcome == ModuleOutcome.UNCHANGED) lazySpecs.remove(r.name)
        return results
    }

    /** The version of a loaded module, or null. */
    public fun version(name: String): Int? = versions[name]

    @Synchronized
    public fun apply(
        context: Context,
        specs: List<ModuleSpec>,
        allowDowngrade: Boolean = false,
    ): List<ModuleResult> {
        val byName = LinkedHashMap<String, ModuleSpec>()
        for (s in specs) if (byName.put(s.name, s) != null) throw com.morpho.core.error.MorphoModuleException(message = "Module listed twice", context = com.morpho.core.error.ErrorContext(module = s.name))
        val order = order(byName)
        val results = LinkedHashMap<String, ModuleResult>()
        for (s in order) {
            val blocked =
                s.dependsOn.firstOrNull { d ->
                    val r = results[d]
                    if (r != null) r.outcome == ModuleOutcome.FAILED || r.outcome == ModuleOutcome.SKIPPED_MISSING_DEPENDENCY
                    else MorphoModules.get(d) == null
                }
            val current = versions[s.name]
            val loaded = MorphoModules.get(s.name)
            results[s.name] =
                when {
                    blocked != null -> ModuleResult(s.name, ModuleOutcome.SKIPPED_MISSING_DEPENDENCY, 0)
                    loaded != null && loaded.sha256 == s.sha256.trim().lowercase() -> {
                        versions[s.name] = s.version
                        ModuleResult(s.name, ModuleOutcome.UNCHANGED, 0)
                    }
                    loaded != null && current != null && s.version < current && !allowDowngrade ->
                        ModuleResult(s.name, ModuleOutcome.SKIPPED_OLDER_VERSION, 0)
                    else -> {
                        val t0 = nowNanos()
                        try {
                            MorphoModules.load(context, s.name, s.file, s.entryClass, s.sha256, factory)
                            versions[s.name] = s.version
                            ModuleResult(s.name, ModuleOutcome.LOADED, (nowNanos() - t0) / 1_000_000)
                        } catch (t: Throwable) {
                            ModuleResult(s.name, ModuleOutcome.FAILED, (nowNanos() - t0) / 1_000_000, t)
                        }
                    }
                }
        }
        return order.map { results.getValue(it.name) }
    }

    /**
     * Updates a loaded module from a [com.morpho.core.patch.ByteDelta] patch instead of a whole new file: the patch is applied
     * to the stored copy of the running version, the result is written to a temporary file and loaded like any other update,
     * so the pinned [sha256] (and a failed load keeping the old version running) still decide whether it is accepted.
     * A patch for a different base, a damaged patch or a result with the wrong hash gives a FAILED result and changes nothing.
     */
    @Synchronized
    public fun applyPatch(
        context: Context,
        name: String,
        patch: ByteArray,
        version: Int,
        entryClass: String,
        sha256: String,
        dependsOn: List<String> = emptyList(),
    ): ModuleResult {
        val base = MorphoModules.storedFile(context, name)
        if (base == null) return ModuleResult(name, ModuleOutcome.FAILED, 0, com.morpho.core.error.MorphoModuleException(message = "Module is not loaded, so there is nothing to patch", context = com.morpho.core.error.ErrorContext(module = name, hint = "Load the module before patching it.")))
        val dir = base.parentFile
        val tmp = java.io.File(dir, "$name-patch.${base.extension.ifEmpty { "jar" }}")
        return try {
            tmp.writeBytes(com.morpho.core.patch.ByteDelta.apply(base.readBytes(), patch))
            apply(context, listOf(ModuleSpec(name, version, tmp, entryClass, sha256, dependsOn))).single()
        } catch (e: com.morpho.core.patch.PatchException) {
            ModuleResult(name, ModuleOutcome.FAILED, 0, e)
        } catch (e: java.io.IOException) {
            ModuleResult(name, ModuleOutcome.FAILED, 0, e)
        } finally {
            tmp.delete()
        }
    }

    /** Unloads a module and forgets its version. Modules that depend on it are not touched. */
    @Synchronized
    public fun unload(name: String): Boolean {
        versions.remove(name)
        return MorphoModules.unload(name)
    }

    private fun order(byName: Map<String, ModuleSpec>): List<ModuleSpec> {
        val out = ArrayList<ModuleSpec>()
        val state = HashMap<String, Int>() // 1 = visiting, 2 = done
        fun visit(s: ModuleSpec) {
            when (state[s.name]) {
                2 -> return
                1 -> throw com.morpho.core.error.MorphoModuleException(com.morpho.core.error.MorphoException.Code.MODULE_DEPENDENCY, "Modules depend on each other in a circle", null, com.morpho.core.error.ErrorContext(module = s.name, actual = (state.filterValues { it == 1 }.keys + s.name).joinToString(" -> ")))
            }
            state[s.name] = 1
            for (d in s.dependsOn) byName[d]?.let { visit(it) }
            state[s.name] = 2
            out += s
        }
        for (s in byName.values) visit(s)
        return out
    }
}
