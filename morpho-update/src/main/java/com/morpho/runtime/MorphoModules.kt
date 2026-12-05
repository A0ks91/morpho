package com.morpho.runtime

import android.content.Context
import android.view.View
import com.morpho.core.events.ActionHandler
import com.morpho.core.events.ActionRegistry
import com.morpho.core.view.ViewFactoryRegistry
import com.morpho.view.adapter.ViewAdapter
import java.io.File
import java.security.MessageDigest

/** Creates the class loader for a module file. Replace it to change how code is loaded (tests, other runtimes). */
public fun interface ModuleClassLoaderFactory {
    public fun create(
        file: File,
        optimizedDir: File,
        parent: ClassLoader,
    ): ClassLoader
}

/** A module that is currently installed. */
public class LoadedModule internal constructor(
    public val name: String,
    public val entryClass: String,
    public val sha256: String,
    public val classLoader: ClassLoader,
    @property:com.morpho.annot.MorphoInternalApi public val module: MorphoModule,
    @property:com.morpho.annot.MorphoInternalApi public val scope: Scope,
) {
    /** Loads another class from the module, for example a view model or a custom view. */
    public fun loadClass(className: String): Class<*> = Class.forName(className, true, classLoader)

    /** Creates an instance of [className] using its public no-argument constructor. */
    public fun newInstance(className: String): Any = loadClass(className).getDeclaredConstructor().newInstance()
}

public class Scope(
    override val context: Context,
    override val classLoader: ClassLoader,
) : ModuleScope {
    /** One thing this scope put in place: what it installed, what that displaced, and how to undo it. */
    private class Entry(
        val installed: Any,
        var previous: Any?,
        val undo: (Entry) -> Unit,
    )

    private val entries = ArrayList<Entry>()

    override fun registerAdapter(
        type: String,
        adapter: ViewAdapter<out View>,
    ) {
        val previous = ViewFactoryRegistry.getAdapter(type)
        ViewFactoryRegistry.register(type, adapter)
        entries +=
            Entry(adapter, previous) { e ->
                if (ViewFactoryRegistry.getAdapter(type) === adapter) {
                    val back = e.previous
                    if (back != null) ViewFactoryRegistry.register(type, back as ViewAdapter<out View>) else ViewFactoryRegistry.unregister(type)
                }
            }
    }

    override fun registerAction(
        name: String,
        handler: ActionHandler,
    ) {
        val previous = ActionRegistry.getHandler(name)
        ActionRegistry.register(name, handler)
        entries +=
            Entry(handler, previous) { e ->
                if (ActionRegistry.getHandler(name) === handler) {
                    val back = e.previous
                    if (back != null) ActionRegistry.register(name, back as ActionHandler) else ActionRegistry.unregister(name)
                }
            }
    }

    override fun registerService(
        key: String,
        service: Any,
    ) {
        val previous = MorphoModules.services.put(key, service)
        entries +=
            Entry(service, previous) { e ->
                if (MorphoModules.services[key] === service) {
                    val back = e.previous
                    if (back != null) MorphoModules.services[key] = back else MorphoModules.services.remove(key)
                }
            }
    }

    override fun onDispose(block: () -> Unit) {
        entries += Entry(Unit, null) { block() }
    }

    /**
     * Forgets a displaced value that [older] had put in place. A module that replaces another one records what it
     * displaced, and when that displaced value belonged to the module being replaced it must not come back: undoing
     * the new module would otherwise restore a module that is already gone.
     */
    public fun dropPreviousOf(older: Scope) {
        for (e in entries) {
            val previous = e.previous ?: continue
            if (older.installed(previous)) e.previous = null
        }
    }

    private fun installed(value: Any): Boolean = entries.any { it.installed === value }

    public fun dispose() {
        for (e in entries.asReversed()) {
            runCatching { e.undo(e) }.onFailure {
                android.util.Log.w("MorphoModules", "A module disposer failed; continuing with the rest", it)
            }
        }
        entries.clear()
    }
}

/**
 * Loads, replaces and unloads code while the app is running: new classes, changed classes, new
 * view adapters and actions.
 *
 * A module file is a dex-containing `.jar`/`.apk`/`.dex` built with d8 against the app's classes.
 * Loading code is a trust decision, so every load needs the file's expected SHA-256; a file that
 * does not match is never opened. Files are copied into the app's private code cache and made
 * read-only (required by Android 14+). Replacing a module is atomic: the new version is created
 * first, and if its [MorphoModule.install] fails the previous version is put back.
 *
 * Views that were already inflated keep using the old classes until they are inflated again.
 */

/** What happened to a module, reported to [ModuleListener]s. */
public enum class ModuleEvent {
    /** A module loaded where none was loaded before. */
    LOADED,

    /** A module replaced an older version. */
    REPLACED,

    /** A replacement failed to install and the previous version was put back. */
    ROLLED_BACK,

    /** A module was unloaded and its registrations removed. */
    UNLOADED,
}

/** Observes module loads, replacements, rollbacks and unloads. */
public fun interface ModuleListener {
    public fun onEvent(
        event: ModuleEvent,
        name: String,
    )
}

public object MorphoModules {
    private val modules = java.util.concurrent.ConcurrentHashMap<String, LoadedModule>()

    /** Live services by key: host defaults plus whatever loaded modules registered. */
    @PublishedApi
    internal val services: java.util.concurrent.ConcurrentHashMap<String, Any> = java.util.concurrent.ConcurrentHashMap()

    private val listeners = java.util.concurrent.CopyOnWriteArrayList<ModuleListener>()

    /** Default factory: Android's DexClassLoader. */
    public val dexClassLoaderFactory: ModuleClassLoaderFactory =
        ModuleClassLoaderFactory { file, dir, parent ->
            dalvik.system.DexClassLoader(file.absolutePath, dir.absolutePath, null, parent)
        }

    @Synchronized
    @JvmOverloads
    public fun load(
        context: Context,
        name: String,
        file: File,
        entryClass: String,
        expectedSha256: String,
        factory: ModuleClassLoaderFactory = dexClassLoaderFactory,
    ): LoadedModule {
        if (!name.matches(MODULE_NAME)) throw com.morpho.core.error.MorphoModuleException(com.morpho.core.error.MorphoException.Code.MODULE_NAME, "Module name is not allowed", null, com.morpho.core.error.ErrorContext(module = name, expected = "[A-Za-z0-9_.-]+", actual = name))
        val app = context.applicationContext
        val expected = expectedSha256.trim().lowercase()
        // The hash becomes part of a file name, so anything but 64 hex digits is refused up front.
        if (!(expected.length == 64 && expected.all { it in '0'..'9' || it in 'a'..'f' })) throw com.morpho.core.error.MorphoModuleException(com.morpho.core.error.MorphoException.Code.MODULE_HASH_MISMATCH, "Pinned SHA-256 is not valid", null, com.morpho.core.error.ErrorContext(module = name, expected = "64 hex digits", actual = "${expected.length} characters"))

        val dir = File(app.codeCacheDir, "morpho-modules").apply { mkdirs() }
        val copy = File(dir, "$name-$expected.${file.extension.ifEmpty { "jar" }}")
        // A copy from an earlier load is trusted only if it still hashes to the expected value.
        if (copy.exists() && !hashMatches(sha256(copy), expected)) {
            copy.setWritable(true)
            if (!copy.delete()) throw com.morpho.core.error.MorphoModuleException(com.morpho.core.error.MorphoException.Code.MODULE_LOAD, "Could not replace a stored module file that no longer matches its hash", null, com.morpho.core.error.ErrorContext(module = name, source = copy.path, hint = "Check the app can delete files in its code cache."))
        }
        if (!copy.exists()) {
            // One pass: the bytes that are hashed are the bytes that are stored and later loaded.
            val tmp = File(dir, "${copy.name}.tmp")
            val copied = copyAndHash(file, tmp)
            if (!hashMatches(copied, expected)) {
                tmp.delete()
                throw com.morpho.core.error.MorphoModuleException(com.morpho.core.error.MorphoException.Code.MODULE_HASH_MISMATCH, "Module file hash does not match the expected SHA-256", null, com.morpho.core.error.ErrorContext(module = name, source = file.path, expected = expected, actual = copied.toString()))
            }
            tmp.setReadOnly()
            if (!tmp.renameTo(copy)) throw com.morpho.core.error.MorphoModuleException(com.morpho.core.error.MorphoException.Code.MODULE_LOAD, "Could not store module file", null, com.morpho.core.error.ErrorContext(module = name, source = copy.path, hint = "Check the app can write to its code cache and has free space."))
        }
        val actual = expected
        val optimized = File(dir, "odex").apply { mkdirs() }
        val loader = factory.create(copy, optimized, MorphoModules::class.java.classLoader ?: ClassLoader.getSystemClassLoader())
        val instance = Class.forName(entryClass, true, loader).getDeclaredConstructor().newInstance()
        val module = instance as? MorphoModule ?: throw com.morpho.core.error.MorphoModuleException(com.morpho.core.error.MorphoException.Code.MODULE_BAD_ENTRY, "Entry class does not implement MorphoModule", null, com.morpho.core.error.ErrorContext(module = name, className = entryClass, expected = "a MorphoModule", actual = instance.javaClass.name))

        val old = modules[name]
        val scope = Scope(app, loader)
        try {
            module.install(scope)
        } catch (t: Throwable) {
            // The running module was never uninstalled, so its adapters, actions and services are still in place.
            scope.dispose()
            if (old != null) fire(ModuleEvent.ROLLED_BACK, name)
            throw t
        }
        // Only a module that installed cleanly takes over. What the new module displaced from the old one is forgotten
        // first, so unloading the new module cannot bring the old one's registrations back.
        if (old != null) {
            scope.dropPreviousOf(old.scope)
            old.scope.dispose()
        }
        fire(if (old != null) ModuleEvent.REPLACED else ModuleEvent.LOADED, name)
        return LoadedModule(name, entryClass, actual, loader, module, scope).also { modules[name] = it }
    }

    /**
     * Loads a module whose trust comes from a signature instead of a hash known in advance. Morpho hashes the
     * file itself, asks [verifier] to check the signature over that hash, and only then loads the very same
     * bytes (the hash is checked again while copying). Throws [SecurityException] when the signature is bad.
     */
    @JvmOverloads
    public fun loadSigned(
        context: Context,
        name: String,
        file: File,
        entryClass: String,
        signature: ByteArray,
        verifier: ModuleVerifier,
        factory: ModuleClassLoaderFactory = dexClassLoaderFactory,
    ): LoadedModule {
        if (!name.matches(MODULE_NAME)) throw com.morpho.core.error.MorphoModuleException(com.morpho.core.error.MorphoException.Code.MODULE_NAME, "Module name is not allowed", null, com.morpho.core.error.ErrorContext(module = name, expected = "[A-Za-z0-9_.-]+", actual = name))
        val sha = sha256(file)
        if (!verifier.verify(name, sha, signature)) throw com.morpho.core.error.MorphoSignatureException("Module signature is not valid", null, com.morpho.core.error.ErrorContext(module = name, source = file.path, expected = "signature matching SHA-256 $sha"))
        return load(context, name, file, entryClass, sha, factory)
    }

    /** The stored file of the loaded module [name] (the base a patch is applied to), or null when it is not loaded or the copy is gone. */
    public fun storedFile(
        context: Context,
        name: String,
    ): File? {
        val m = modules[name] ?: return null
        val dir = File(context.applicationContext.codeCacheDir, "morpho-modules")
        return dir.listFiles()?.firstOrNull { it.isFile && it.name.startsWith("$name-${m.sha256}.") && !it.name.endsWith(".tmp") }
    }

    /** Removes the module and everything it registered. Returns false if it was not loaded. */
    @Synchronized
    public fun unload(name: String): Boolean {
        val m = modules.remove(name) ?: return false
        m.scope.dispose()
        fire(ModuleEvent.UNLOADED, name)
        return true
    }

    /**
     * Deletes stored module files that no loaded module uses: older versions, unloaded modules and leftover
     * temporary copies. Returns how many files were removed. Call it at app start or after an update.
     */
    @Synchronized
    public fun cleanup(context: Context): Int {
        val dir = File(context.applicationContext.codeCacheDir, "morpho-modules")
        val keep = modules.values.map { "${it.name}-${it.sha256}" }
        var removed = 0
        for (f in dir.listFiles().orEmpty()) {
            if (!f.isFile || keep.any { isStoredFileOf(f.name, it) }) continue
            f.setWritable(true)
            if (f.delete()) removed++
        }
        return removed
    }

    // =========================================================================
    // Services: how modules change arbitrary app behavior, not just views
    // =========================================================================

    /**
     * Registers a host-side default implementation under [key]. Modules override it with
     * [ModuleScope.registerService]; the default comes back when the module is unloaded.
     */
    public fun registerService(
        key: String,
        service: Any,
    ) {
        services[key] = service
    }

    /** Removes a host-side default. Module-registered services are removed by unloading the module. */
    public fun unregisterService(key: String) {
        services.remove(key)
    }

    /** The service currently registered under [key], or null. Call this at each use site. */
    public fun service(key: String): Any? = services[key]

    /** Typed variant of [service]; null when absent or of another type. */
    public inline fun <reified T> serviceAs(key: String): T? = services[key] as? T

    // =========================================================================
    // Direct class access: add brand-new classes at runtime
    // =========================================================================

    /** Loads [className] from a loaded module, or null when the module is not loaded. */
    public fun loadClass(
        module: String,
        className: String,
    ): Class<*>? = modules[module]?.loadClass(className)

    /** Creates an instance of [className] from a loaded module (public no-arg constructor), or null. */
    public fun newInstance(
        module: String,
        className: String,
    ): Any? = modules[module]?.newInstance(className)

    // =========================================================================
    // Listeners
    // =========================================================================

    public fun addListener(listener: ModuleListener) {
        listeners.add(listener)
    }

    public fun removeListener(listener: ModuleListener) {
        listeners.remove(listener)
    }

    private fun fire(
        event: ModuleEvent,
        name: String,
    ) {
        for (l in listeners) {
            runCatching {
                l.onEvent(event, name)
            }.onFailure { android.util.Log.w("MorphoModules", "A module listener threw for $event $name", it) }
        }
    }

    public fun get(name: String): LoadedModule? = modules[name]

    public fun loadedNames(): Set<String> = modules.keys.toSet()

    /**
     * True when [fileName] is the stored copy of the module whose name and hash make up [prefix]. The character after
     * the prefix has to be the dot before the extension and nothing after it may hold another dot, so a module named
     * `a-<hash>` is never mistaken for the stored copy of a module named `a`.
     */
    private fun isStoredFileOf(
        fileName: String,
        prefix: String,
    ): Boolean =
        fileName.length > prefix.length + 1 &&
            fileName.startsWith(prefix) &&
            fileName[prefix.length] == '.' &&
            fileName.indexOf('.', prefix.length + 1) < 0

    private fun hashMatches(
        actual: String,
        expected: String,
    ): Boolean = MessageDigest.isEqual(actual.toByteArray(), expected.toByteArray())

    private fun sha256(file: File): String {
        val md = MessageDigest.getInstance("SHA-256")
        file.inputStream().use { input ->
            val buf = ByteArray(BUFFER)
            while (true) {
                val n = input.read(buf)
                if (n < 0) break
                md.update(buf, 0, n)
            }
        }
        return hex(md.digest())
    }

    /** Copies [from] to [to] and returns the SHA-256 of the bytes written. */
    private fun copyAndHash(
        from: File,
        to: File,
    ): String {
        val md = MessageDigest.getInstance("SHA-256")
        from.inputStream().use { input ->
            to.outputStream().use { out ->
                val buf = ByteArray(BUFFER)
                while (true) {
                    val n = input.read(buf)
                    if (n < 0) break
                    md.update(buf, 0, n)
                    out.write(buf, 0, n)
                }
            }
        }
        return hex(md.digest())
    }

    private fun hex(bytes: ByteArray): String {
        val out = CharArray(bytes.size * 2)
        for (i in bytes.indices) {
            val v = bytes[i].toInt() and 0xFF
            out[i * 2] = HEX[v ushr 4]
            out[i * 2 + 1] = HEX[v and 15]
        }
        return String(out)
    }

    private const val BUFFER = 64 * 1024
    private val HEX = "0123456789abcdef".toCharArray()
    /** The only names a module may use: the name becomes part of a file name. */
    internal val MODULE_NAME = Regex("[A-Za-z0-9_.-]+")
}
