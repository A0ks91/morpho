package com.morpho.runtime

import android.content.Context
import android.os.Handler
import android.os.Looper
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest
import java.security.PublicKey

/**
 * The developer-facing hot-update API: one call checks a server endpoint and applies what it finds,
 * without shipping an app update. What an update can do (all without a store release):
 *
 * 1. Change specific code inside a class or file: the manifest entry names a `patchUrl` (a
 *    [com.morpho.core.patch.ByteDelta] patch, MPD1/MPD2); Morpho applies it to the stored copy of the
 *    running module and loads the result. Only the changed bytes travel.
 * 2. Replace or rewrite a whole class: the manifest entry names a `url` with a new dex build of the
 *    module; the entry class registers the new implementation (see [ModuleScope.registerService]).
 * 3. Add a brand-new class: it ships inside the module dex; the host reaches it with
 *    [MorphoModules.loadClass]/[MorphoModules.newInstance], or the module registers it as an adapter,
 *    action or service.
 * 4. Rewrite the entire coding of a class: same as 2 with a full replacement module.
 *
 * Safety, always on: every module file is pinned by its SHA-256 from the manifest (a mismatch is never
 * opened), a failed install keeps the previous version running, and unloading restores the host's
 * bundled defaults, so bundled code is the permanent fallback. With [Config.publicKey] set, every module
 * additionally needs a valid signature (see [SignatureModuleVerifier]) or nothing loads.
 *
 * Manifest JSON served at [Config.endpoint]:
 * {
 *   "version": 12,                     // monotonic; a lower number than the last applied one is ignored
 *   "channel": "beta",                 // must equal Config.channel
 *   "minAppVersion": 40,               // optional versionCode bounds this update targets
 *   "maxAppVersion": 49,
 *   "rollout": 25,                     // optional percent of installs that get it (stable per device)
 *   "modules": [{
 *     "name": "pricing", "version": 3, "entryClass": "com.acme.PricingModule",
 *     "sha256": "<64 hex of the file, or of the patched result>",
 *     "url": "https://.../pricing-3.dex",        // full module; xor
 *     "patchUrl": "https://.../pricing-2to3.mpd", // ByteDelta patch against the running version
 *     "signature": "<base64>"          // required when Config.publicKey is set
 *   }]
 * }
 */
public object MorphoUpdate {
    /**
     * Where this may run. Loading executable code (dex) at runtime is for apps distributed OUTSIDE
     * Google Play (enterprise, direct distribution, stores that allow it). Google Play policy bars
     * Play-distributed apps and their SDKs from downloading executable code from non-Play sources, and
     * a signature is an integrity control, not an exception:
     * https://support.google.com/googleplay/android-developer/answer/16559646 and
     * https://developer.android.com/privacy-and-security/risks/dynamic-code-loading .
     * Play-distributed apps still get every data-only update path (layouts, configs, resources through
     * LayoutSources and the layout patch formats); those change no executable code. Nothing here runs on
     * its own: updates only happen when the host app calls [configure] and [checkNow]/[checkAsync], so
     * turning executable updates on is an explicit, visible decision in the host's code.
     */

    /** How a check ended. Per-module detail is in [UpdateReport.modules]. */
    public enum class Status {
        /** At least one module was loaded or patched; nothing failed. */
        APPLIED,

        /** The endpoint's manifest version is not newer than the last applied one. */
        UP_TO_DATE,

        /** The manifest names another channel than [Config.channel]. */
        WRONG_CHANNEL,

        /** This app's versionCode is outside the manifest's min/max bounds. */
        APP_VERSION_NOT_TARGETED,

        /** The device is outside the manifest's rollout percentage. */
        NOT_IN_ROLLOUT,

        /** The endpoint could not be read or the manifest was not valid. */
        CHECK_FAILED,

        /** A module was missing its signature or the signature did not verify. Nothing was applied. */
        SIGNATURE_INVALID,

        /** Every module in a new manifest was already loaded at its pinned hash. */
        NOTHING_NEW,

        /**
         * [Config.requireUnmetered] is on and the current network is metered, so the check deferred
         * itself before touching the network. Nothing was downloaded or applied.
         */
        METERED_DEFERRED,

        /** A security rule refused the update (class outside the allowed packages). Nothing was applied. */
        POLICY_VIOLATION,

        /** At least one module failed; the rest applied. The failed ones keep their previous version. */
        MODULE_FAILED,

        /**
         * Every module in the manifest declares a [ModuleEntry.baseId] that is not this build's
         * ([baseId]), so nothing was downloaded. A module built against another base cannot be
         * trusted to match the classes and resources around it.
         */
        BASE_MISMATCH,

        /**
         * The server ordered a retraction: the named modules (or every installed one) went back to
         * their previous versions. This is the kill switch for a bad release.
         */
        RETRACTED,
    }

    public class Config
        @JvmOverloads
        public constructor(
            /** https URL that serves the manifest JSON. */
            public val endpoint: String,
            /** The channel this install follows; manifests for other channels are ignored. */
            public val channel: String = "stable",
            /**
             * Required: every module must carry a valid signature made with the matching private key.
             * Pin this key inside the app. Leave it null only together with [allowUnsigned] = true.
             */
            public val publicKey: PublicKey? = null,
            public val signatureAlgorithm: String = "SHA256withRSA",
            public val connectTimeoutMs: Int = 8000,
            public val readTimeoutMs: Int = 15000,
            /** The manager modules are applied through; tests inject one with a same-classloader factory. */
            public val manager: ModuleManager = ModuleManager(),
            /** How bytes are fetched; injectable for tests. Must throw on failure. */
            public val fetch: ((url: String, connectTimeoutMs: Int, readTimeoutMs: Int) -> ByteArray)? = null,
            /**
             * Opt out of signature checking. Anyone who can alter the server or the network can then
             * change your app's code. Off by default; [configure] refuses a config with no key unless this is true.
             */
            public val allowUnsigned: Boolean = false,
            /** Opt in to plain http. Off by default: every URL must be https. Applies to the built-in downloader. */
            public val allowInsecureHttp: Boolean = false,
            /** Hosts the endpoint and downloads may come from. Empty means only the endpoint's own host. */
            public val allowedHosts: Set<String> = emptySet(),
            /** SHA-256 pins (base64 or hex) of server public keys. When set, the TLS chain must contain a match. */
            public val pinnedKeySha256: Set<String> = emptySet(),
            /** Entry classes must start with one of these prefixes. Empty means only the app's own package. */
            public val allowedEntryPackages: List<String> = emptyList(),
            /** Largest single download accepted by the built-in downloader. */
            public val maxDownloadBytes: Long = 64L * 1024 * 1024,
            /**
             * How many module files download at once. Applying them still runs one at a time, in
             * manifest order, so class loading stays deterministic; only the network phase overlaps.
             * 1 restores the old fully sequential behavior.
             */
            public val maxConcurrentDownloads: Int = 4,
            /**
             * Optional ETag-aware manifest fetch. It receives the ETag of the last manifest this
             * install cached (null on the first check) and returns the body, or a null body when the
             * server answered "not modified" — the cached copy is then reused, so frequent checks cost
             * headers only. When null, the built-in downloader does the same conditional GET itself;
             * the plain [fetch] hook predates this and never sends ETags.
             */
            public val manifestFetch: ((url: String, etag: String?, connectTimeoutMs: Int, readTimeoutMs: Int) -> ManifestResponse)? = null,
            /**
             * Crash-loop protection: how many app launches may happen with freshly installed modules
             * that were never confirmed healthy (see [confirmHealthy]) before [enforceHealth] rolls
             * them back. 1 rolls back on the first restart after an unconfirmed update.
             */
            public val maxUnconfirmedLaunches: Int = 2,
            /**
             * Download progress from the built-in downloader: (module, bytes read so far, total bytes
             * or -1 when the server does not say). The module name is set for module files and null
             * for the manifest. Called on the download thread, once per buffer read. A custom
             * [fetch]/[manifestFetch] never fires it; that transport reports progress its own way.
             */
            public val onProgress: ((module: String?, bytesRead: Long, totalBytes: Long) -> Unit)? = null,
            /**
             * Wi-Fi-only policy: when true and the current network is metered, a check defers itself
             * ([Status.METERED_DEFERRED]) before any bytes move. Off by default.
             */
            public val requireUnmetered: Boolean = false,
            /**
             * How "is the network metered" is decided. Null (the default) asks ConnectivityManager.
             * Set it for a custom policy, for example treating roaming as metered.
             */
            public val meteredCheck: ((context: Context) -> Boolean)? = null,
            /**
             * Creates the class loader [stage] uses to prepare a staged module. Defaults to the
             * DexClassLoader factory the module manager uses, so preparation opens the module the
             * same way activation will.
             */
            public val loaderFactory: ModuleClassLoaderFactory = MorphoModules.dexClassLoaderFactory,
            /**
             * How long cold-start activation may take, measured from process start to the decision
             * (see [startup]). When the budget is already spent, the process opens on the last
             * known-good generation and keeps it; the next process start picks the update up. The
             * default is deliberately small: activation is a read plus a register, and a longer
             * budget buys nothing but a later first frame.
             */
            public val activationBudgetMillis: Long = 120,
        )

    /** What a [Config.manifestFetch] answers: the body, or null for "not modified", plus the ETag seen. */
    public class ManifestResponse
        @JvmOverloads
        public constructor(
            public val body: ByteArray?,
            public val etag: String? = null,
        )

    /** One patch hop of a manifest entry: a ByteDelta patch that turns version [fromVersion] into this entry's version. */
    public class PatchHop(
        public val fromVersion: Int,
        public val patchUrl: String,
    )

    /** One module entry of a manifest. At least one of [url]/[patchUrl]/[patches] is set. */
    public class ModuleEntry(
        public val name: String,
        public val version: Int,
        public val entryClass: String,
        public val sha256: String,
        public val url: String?,
        public val patchUrl: String?,
        public val signature: ByteArray?,
        /**
         * Base-versioned patches: the hop whose [PatchHop.fromVersion] matches the installed version
         * is downloaded and applied; [url] is the fallback when no hop matches (or the patch fails).
         */
        public val patches: List<PatchHop> = emptyList(),
        /**
         * The base build this module was made for, as the server recorded [baseId] at build time.
         * When it is set and does not match this build, the module is skipped before anything is
         * downloaded: a module compiled against another base build may call classes or resources
         * this one does not have.
         */
        public val baseId: String? = null,
    )

    /**
     * One `layoutPatches` entry of a manifest: view-level changes (set attributes, replace, remove)
     * to the layout called [layout] (its cache key / LayoutSources name / document `"name"`). The ops
     * arrive one of two ways: inline as a JSON array ([opsJson] is its canonical form, which [sha256]
     * and [signature] cover, and [ops] its parsed form), or as an MVP (Morpho view-patch binary)
     * payload downloaded from [url], which [sha256] and [signature] cover byte for byte; a [url]
     * entry's [ops] and [opsJson] stay empty until the payload is fetched and decoded. A [clear]
     * entry is the server-side rollback: it carries no ops and retracts the layout's stored patch,
     * so the layout renders as shipped again.
     * Data-only: no code loads, so this path is also safe for Play-distributed apps.
     */
    public class LayoutPatchEntry(
        public val layout: String,
        public val ops: List<com.morpho.core.patch.ViewOp>,
        public val opsJson: String,
        public val sha256: String,
        public val signature: ByteArray?,
        /** True for a retraction entry (`"clear": true`): [ops] is empty and [sha256] unused. */
        public val clear: Boolean = false,
        /** Where the MVP payload lives when the patch ships as binary instead of inline JSON ops. */
        public val url: String? = null,
    )

    public class Manifest(
        public val version: Long,
        public val channel: String,
        public val minAppVersion: Long?,
        public val maxAppVersion: Long?,
        public val rolloutPercent: Int,
        public val modules: List<ModuleEntry>,
        /**
         * Server-ordered rollback: null = none, empty set = every installed module, otherwise those
         * module names. Set from a `"retract": true` or `"retract": ["name", ...]` manifest field.
         */
        public val retract: Set<String>? = null,
        /** View patches this manifest installs; they apply to future renders of the named layouts. */
        public val layoutPatches: List<LayoutPatchEntry> = emptyList(),
    )

    /** What happened to one module, with how many bytes its update took off the network. */
    public class ModuleReport(
        public val name: String,
        public val outcome: ModuleOutcome,
        public val bytes: Long,
        public val millis: Long,
        public val error: String?,
    )

    /** What happened to one layout patch: how many of its ops landed, or that it was retracted. */
    public class LayoutPatchReport(
        public val layout: String,
        public val applied: Int,
        public val total: Int,
        public val error: String?,
        /** True when the entry was a clear: the layout's stored patch was retracted. */
        public val cleared: Boolean = false,
    )

    public class UpdateReport(
        public val status: Status,
        public val manifestVersion: Long?,
        public val modules: List<ModuleReport>,
        /** Sum of bytes this check downloaded (manifest excluded). The patch-size answer. */
        public val totalBytes: Long,
        public val message: String,
        /** Per-layout patch results; empty when the manifest carried no `layoutPatches`. */
        public val layoutPatches: List<LayoutPatchReport> = emptyList(),
    )

    /** A loaded module and the version [rollback] would put back, when one is recorded. */
    public class InstalledModule(
        public val name: String,
        public val version: Int,
        public val sha256: String,
        public val previousVersion: Int?,
    )

    /** One module's accumulated install cost across every update that loaded it. */
    public class ModuleMetrics(
        public val name: String,
        public val applyCount: Int,
        /** Milliseconds the last load of this module took. */
        public val lastApplyMillis: Long,
        /** Bytes the last update of this module downloaded (the patch size for a patch update). */
        public val lastApplyBytes: Long,
        public val totalApplyBytes: Long,
    )

    /** What updates have cost this install, accumulated over time. */
    public class UpdateMetrics(
        public val totalApplies: Int,
        public val totalBytes: Long,
        public val modules: List<ModuleMetrics>,
    )

    @Volatile private var config: Config? = null

    @Volatile private var lastReport: UpdateReport? = null

    private val stateLock = Any()

    /** Sets the endpoint and trust options. Call once, typically in Application.onCreate. */
    public fun configure(config: Config) {
        if (config.publicKey == null && !config.allowUnsigned) {
            throw com.morpho.core.error.MorphoUpdateException(
                com.morpho.core.error.MorphoException.Code.CONFIG,
                "MorphoUpdate needs a publicKey to verify module signatures",
                null,
                com.morpho.core.error.ErrorContext(attribute = "Config.publicKey", expected = "a PublicKey", actual = "null", hint = "Pass the public key that matches your signing key. Only set allowUnsigned = true for a closed test setup."),
            )
        }
        this.config = config
        cachedState = null
    }

    /** The report of the most recent [checkNow], or null. */
    public fun lastReport(): UpdateReport? = lastReport

    /**
     * Checks the endpoint and applies what it finds. Blocking: call it off the main thread
     * (or use [checkAsync]). Safe to call often: a manifest whose version is not newer costs one GET.
     */
    public fun checkNow(context: Context): UpdateReport {
        val cfg = config ?: throw com.morpho.core.error.MorphoUpdateException(com.morpho.core.error.MorphoException.Code.CONFIG, "MorphoUpdate.configure() was not called")
        val app = context.applicationContext
        val report = runCheck(app, cfg)
        lastReport = report
        return report
    }

    /** [checkNow] on a background thread; the callback runs on the main thread. */
    public fun checkAsync(
        context: Context,
        callback: (UpdateReport) -> Unit,
    ) {
        val app = context.applicationContext
        Thread({
            val r = checkNow(app)
            Handler(Looper.getMainLooper()).post { callback(r) }
        }, "morpho-update").apply { isDaemon = true }.start()
    }

    /**
     * Puts a module back to the version it had before the last update, when that version is still on
     * disk and recorded. Returns false when there is nothing to roll back to. This is the explicit
     * downgrade path; checks never downgrade on their own.
     */
    public fun rollback(
        context: Context,
        name: String,
    ): Boolean {
        val cfg = config ?: throw com.morpho.core.error.MorphoUpdateException(com.morpho.core.error.MorphoException.Code.CONFIG, "MorphoUpdate.configure() was not called")
        val app = context.applicationContext
        synchronized(stateLock) {
            return rollbackModuleLocked(app, cfg, state(app), name)
        }
    }

    /** Applies a server-ordered retraction: rolls the named modules (or every installed one) back, then records the manifest so it is not processed again. */
    private fun retract(
        app: Context,
        cfg: Config,
        manifest: Manifest,
    ): UpdateReport {
        val reports: List<ModuleReport>
        synchronized(stateLock) {
            val st = state(app)
            val wanted = manifest.retract!!
            val names = if (wanted.isEmpty()) st.modules.keys.toList() else wanted.toList()
            val rs = ArrayList<ModuleReport>(names.size)
            for (n in names) {
                val ok =
                    try {
                        rollbackModuleLocked(app, cfg, st, n, persist = false)
                    } catch (e: Exception) {
                        rs += ModuleReport(n, ModuleOutcome.FAILED, 0, 0, e.message ?: e.javaClass.simpleName)
                        continue
                    }
                rs += ModuleReport(n, if (ok) ModuleOutcome.LOADED else ModuleOutcome.FAILED, 0, 0, if (ok) null else "nothing to roll back to")
            }
            st.lastManifestVersion = manifest.version
            save(app, st)
            reports = rs
        }
        val okCount = reports.count { it.error == null }
        return UpdateReport(Status.RETRACTED, manifest.version, reports, 0, "retracted $okCount of ${reports.size} modules")
    }

    /**
     * The state-bound rollback core; the caller must hold [stateLock]. The saved state is only a
     * pointer: before it can make the app load a class again, the old version must still carry a valid
     * signature for exactly these fields, so editing the state file cannot aim a rollback at a
     * different class or file. Throws UPDATE_STATE on a signature mismatch.
     */
    private fun rollbackModuleLocked(
        app: Context,
        cfg: Config,
        st: State,
        name: String,
        persist: Boolean = true,
    ): Boolean {
        val rec = st.modules[name] ?: return false
        val prevSha = rec.previousSha256 ?: return false
        val prevEntry = rec.previousEntryClass ?: return false
        val prevVersion = rec.previousVersion ?: return false
        if (cfg.publicKey != null) {
            val sig = rec.previousSignature?.let { runCatching { java.util.Base64.getDecoder().decode(it) }.getOrNull() }
            val ok = sig != null && SignatureModuleVerifier(cfg.publicKey, cfg.signatureAlgorithm).verifyEntry(name, prevVersion, prevEntry, prevSha, sig)
            if (!ok || !entryClassAllowed(app, cfg, prevEntry)) {
                throw com.morpho.core.error.MorphoUpdateException(
                    com.morpho.core.error.MorphoException.Code.UPDATE_STATE,
                    "Stored update state does not match its signature",
                    null,
                    com.morpho.core.error.ErrorContext(module = name, source = "update state", expected = "a valid signature for version $prevVersion", actual = if (sig == null) "none" else "mismatch"),
                )
            }
        }
        val dir = File(app.codeCacheDir, "morpho-modules")
        val file =
            dir.listFiles()?.firstOrNull {
                it.isFile && it.name.startsWith("$name-$prevSha.") && !it.name.endsWith(".tmp")
            } ?: return false
        val result =
            cfg.manager.apply(
                app,
                listOf(ModuleSpec(name, prevVersion, file, prevEntry, prevSha)),
                allowDowngrade = true,
            ).single()
        if (result.outcome != ModuleOutcome.LOADED && result.outcome != ModuleOutcome.UNCHANGED) return false
        st.modules[name] =
            ModuleRecord(
                prevVersion, prevSha, prevEntry,
                rec.version.takeIf { rec.sha256.isNotEmpty() }?.let { rec.version },
                rec.sha256, rec.entryClass,
                rec.previousSignature,
                rec.signature,
            )
        if (persist) save(app, st)
        return true
    }

    /** The modules recorded as installed, newest state first. */
    public fun installed(context: Context): List<InstalledModule> =
        synchronized(stateLock) {
            state(context.applicationContext).modules.map { (n, r) -> InstalledModule(n, r.version, r.sha256, r.previousVersion) }
        }

    /** Accumulated install cost per module: how many updates loaded, what the last one took and downloaded, and the all-time bytes. */
    public fun metrics(context: Context): UpdateMetrics =
        synchronized(stateLock) {
            val mods = state(context.applicationContext).metrics.values.toList()
            UpdateMetrics(mods.sumOf { it.applyCount }, mods.sumOf { it.totalApplyBytes }, mods.sortedBy { it.name })
        }

    /**
     * The last crash seen while an update was active, with its cause. Written by the handler
     * [recordCrashes] installs, so the next launch can say what went wrong instead of only which
     * modules were loaded, and cleared by [confirmHealthy].
     */
    public class CrashRecord(
        /** The throwable's class name. */
        public val cause: String,
        /** Its message, the thread name and the first stack frames, when the record has them. */
        public val detail: String?,
        /** The modules that were active when it happened, as `name:version`. */
        public val modules: List<String>,
        public val manifestVersion: Long,
        public val atMillis: Long,
    )

    private val crashHandlerInstalled = java.util.concurrent.atomic.AtomicBoolean(false)

    /**
     * Records the cause of a crash that happens while an update is active, so the next launch can
     * report it through [crashRecord] instead of guessing from launch counts. Call once per process,
     * next to [configure], typically in Application.onCreate.
     *
     * The handler chains to the one already installed, so the crash still reaches the app's own
     * handler (or the platform's) unchanged. Writing the record never replaces the crash: any failure
     * inside it is swallowed and the crash continues.
     */
    public fun recordCrashes(context: Context) {
        if (!crashHandlerInstalled.compareAndSet(false, true)) return
        val app = context.applicationContext
        val previous = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { thread, error ->
            try {
                writeCrash(app, thread, error)
            } catch (ignored: Throwable) {
                android.util.Log.w("MorphoUpdate", "could not record the crash", ignored)
            }
            if (previous != null) previous.uncaughtException(thread, error) else throw error
        }
    }

    /** The crash [recordCrashes] last recorded, or null when none happened since the last [confirmHealthy]. */
    public fun crashRecord(context: Context): CrashRecord? = synchronized(stateLock) { state(context.applicationContext).crash }

    private fun writeCrash(
        app: Context,
        thread: Thread,
        error: Throwable,
    ) {
        synchronized(stateLock) {
            val st = state(app)
            val detail =
                buildString {
                    error.message?.let { append(it).append('\n') }
                    append("thread ").append(thread.name).append('\n')
                    error.stackTrace.take(6).forEach { append("  at ").append(it).append('\n') }
                }.trimEnd()
            st.crash =
                CrashRecord(
                    cause = error.javaClass.name,
                    detail = detail.ifEmpty { null },
                    modules = st.modules.map { (n, r) -> "$n:${r.version}" },
                    manifestVersion = st.lastManifestVersion,
                    atMillis = System.currentTimeMillis(),
                )
            save(app, st)
        }
    }

    /**
     * What the cold-start activation decided, and how long it took to decide. This is the record the
     * first-frame guarantee is checked against: [fromUpdate] says which generation drew, [timedOut]
     * says the budget was spent before the decision, and [decisionMillis] is the whole distance from
     * process start to the decision, not just the part after the Activity started.
     */
    public class ActivationOutcome(
        /** True when a staged update became current in this process. */
        public val fromUpdate: Boolean,
        /** True when the activation budget was already spent, so this process opened on the last known-good generation. */
        public val timedOut: Boolean,
        /** Modules that were activated, empty when nothing was staged or the budget was spent. */
        public val modules: List<String>,
        /** Process start to the decision, in milliseconds. */
        public val decisionMillis: Long,
        /** The budget the decision was measured against. */
        public val budgetMillis: Long,
    )

    private val activationOutcome = java.util.concurrent.atomic.AtomicReference<ActivationOutcome?>(null)
    private var bootstrapFactory: ((Context) -> Config)? = null

    /**
     * Registers how to build the [Config] when [startup] runs before the app has called [configure],
     * which is the normal case: [MorphoActivationProvider] is created before `Application.onCreate`.
     * Call it from `Application.attachBaseContext`, which the platform runs before any provider.
     */
    public fun bootstrap(factory: (Context) -> Config) {
        bootstrapFactory = factory
    }

    /**
     * Cold-start activation, called once per process before any Activity inflates:
     * [MorphoActivationProvider] does it at provider creation, and calling it again is harmless.
     *
     * It is a read plus a register, because everything expensive already happened in [stage]. The
     * decision is made against [Config.activationBudgetMillis] measured from process start, so a slow
     * start cannot push activation into the first frame: when the budget is already spent, this
     * process opens on the last known-good generation, logs it, and does not swap it later. The next
     * process start picks the update up.
     *
     * The decision is pinned for the life of the process: a second call returns the first outcome and
     * never activates anything, so one screen can never show two generations.
     */
    public fun startup(context: Context): ActivationOutcome =
        activationOutcome.get() ?: synchronized(activationLock) { activationOutcome.get() ?: decide(context) }

    private val activationLock = Any()

    private fun decide(context: Context): ActivationOutcome {
        val app = context.applicationContext
        val cfg = config ?: bootstrapFactory?.invoke(app)?.also { config = it }
        if (cfg == null) {
            val outcome = ActivationOutcome(false, false, emptyList(), 0, 0)
            activationOutcome.compareAndSet(null, outcome)
            return outcome
        }
        val budget = cfg.activationBudgetMillis
        val elapsed = processElapsedMillis()
        if (elapsed > budget) {
            val outcome = ActivationOutcome(false, true, emptyList(), elapsed, budget)
            activationOutcome.compareAndSet(null, outcome)
            android.util.Log.w(
                "MorphoUpdate",
                "activation budget spent before the decision: ${elapsed}ms of ${budget}ms since process start; opening on the last known-good generation and keeping it for this process",
            )
            return activationOutcome.get() ?: outcome
        }
        val started = System.currentTimeMillis()
        val reports = try {
            activateStaged(app)
        } catch (e: Exception) {
            android.util.Log.w("MorphoUpdate", "activation failed; keeping the previous generation", e)
            emptyList()
        }
        val modules = reports.filter { it.outcome == ModuleOutcome.LOADED || it.outcome == ModuleOutcome.UNCHANGED }.map { it.name }
        val outcome = ActivationOutcome(modules.isNotEmpty(), false, modules, processElapsedMillis(), budget)
        activationOutcome.compareAndSet(null, outcome)
        android.util.Log.i("MorphoUpdate", "activation decided in ${outcome.decisionMillis}ms (budget ${budget}ms, ${System.currentTimeMillis() - started}ms in activation): generation ${if (outcome.fromUpdate) "update" else "base"}, modules $modules")
        return activationOutcome.get() ?: outcome
    }

    /** The decision [startup] made in this process, or null when it has not run. */
    public fun activation(): ActivationOutcome? = activationOutcome.get()

    /**
     * Clears the pinned activation decision. Internal: the pin is per process on purpose, so only a
     * test that needs a second process-worth of behaviour may drop it.
     */
    @com.morpho.annot.MorphoInternalApi
    public fun resetActivationForTests() {
        activationOutcome.set(null)
    }

    /** Milliseconds since this process started, the whole span the activation budget covers. */
    private fun processElapsedMillis(): Long =
        try {
            android.os.SystemClock.elapsedRealtime() - android.os.Process.getStartElapsedRealtime()
        } catch (e: Throwable) {
            android.os.SystemClock.elapsedRealtime()
        }

    /**
     * A module that is downloaded and prepared but not active. See [stage] and [activateStaged].
     */
    public class StagedRecord(
        public val name: String,
        public val version: Int,
        public val entryClass: String,
        public val sha256: String,
        /** True when the entry class (and every hot class) already loaded from this file at stage time. */
        public val prepared: Boolean,
        public val stagedAtMillis: Long,
    )

    /**
     * Stages a module: verifies it, writes it to the staging folder, opens it and loads its entry
     * class (plus [hotClasses]) so verification and linking happen here rather than at activation,
     * and writes the staged record last. Nothing is registered and no code runs: the module becomes
     * active only in [activateStaged].
     *
     * This is the call to make on a background thread when a download completes. The work that must
     * not happen on the main thread at startup (opening the file, creating the loader, resolving and
     * linking the entry class) happens here instead.
     */
    public fun stage(
        context: Context,
        name: String,
        bytes: ByteArray,
        version: Int,
        entryClass: String,
        sha256: String,
        hotClasses: List<String> = emptyList(),
    ): StagedRecord {
        val cfg = config ?: throw com.morpho.core.error.MorphoUpdateException(com.morpho.core.error.MorphoException.Code.CONFIG, "MorphoUpdate.configure() was not called")
        val app = context.applicationContext
        if (!name.matches(MorphoModules.MODULE_NAME)) {
            throw com.morpho.core.error.MorphoUpdateException(com.morpho.core.error.MorphoException.Code.UPDATE_MANIFEST, "module has an unsafe name", null, com.morpho.core.error.ErrorContext(source = "stage", module = name, attribute = "name", expected = "[A-Za-z0-9_.-]+", actual = name))
        }
        if (!entryClassAllowed(app, cfg, entryClass)) {
            throw com.morpho.core.error.MorphoUpdateException(com.morpho.core.error.MorphoException.Code.UPDATE_POLICY, "module $name: entry class $entryClass is outside the allowed packages")
        }
        val sha = sha256.trim().lowercase()
        val actual = com.morpho.core.util.Hashes.sha256Hex(bytes)
        if (actual != sha) {
            throw com.morpho.core.error.MorphoUpdateException(com.morpho.core.error.MorphoException.Code.MODULE_HASH_MISMATCH, "module $name: the bytes hash to $actual, not $sha")
        }
        val dir = stagingDir(app)
        dir.mkdirs()
        // The file is named by its hash, never by the module name, so a name cannot shape a path.
        val file = File(dir, "$sha.jar")
        val tmp = File(dir, "$sha.tmp")
        tmp.writeBytes(bytes)
        if (!tmp.renameTo(file)) {
            tmp.delete()
            throw com.morpho.core.error.MorphoUpdateException(com.morpho.core.error.MorphoException.Code.UPDATE_STATE, "could not write the staged module $name")
        }
        // Prepare: open the file, resolve and link the entry class and the hot classes. A module that
        // cannot do this is refused here, while nothing is active, instead of at activation.
        try {
            val loader = cfg.loaderFactory.create(file, File(app.codeCacheDir, "morpho-modules"), app.classLoader)
            Class.forName(entryClass, true, loader)
            for (h in hotClasses) Class.forName(h, false, loader)
        } catch (e: Throwable) {
            file.delete()
            throw com.morpho.core.error.MorphoUpdateException(com.morpho.core.error.MorphoException.Code.UPDATE_STATE, "staged module $name failed to prepare: ${e.message ?: e.javaClass.simpleName}", e)
        }
        // The staged record is the last thing written: a record never exists without its file.
        return synchronized(stateLock) {
            val st = state(app)
            val record = StagedRecord(name, version, entryClass, sha, true, System.currentTimeMillis())
            st.staged[name] = record
            save(app, st)
            record
        }
    }

    /** Every module that is staged and not active yet, in the order it was staged. */
    public fun staged(context: Context): List<StagedRecord> = synchronized(stateLock) { state(context.applicationContext).staged.values.toList() }

    /**
     * Activates every staged module: reads each staged file, checks its hash again, loads it through
     * the same path a downloaded module takes, and records the result in one state write made last.
     * Nothing here compiles code or touches the network, so it is cheap enough for
     * Application.onCreate: a read, a load and a register.
     *
     * Call it once per process, before the first inflate, so no screen is ever built from the old
     * generation and swapped afterwards. A module that fails keeps its previous version; a staged
     * file that no longer matches its hash is deleted instead of loaded.
     */
    public fun activateStaged(context: Context): List<ModuleReport> {
        val cfg = config ?: throw com.morpho.core.error.MorphoUpdateException(com.morpho.core.error.MorphoException.Code.CONFIG, "MorphoUpdate.configure() was not called")
        val app = context.applicationContext
        val records = staged(app)
        if (records.isEmpty()) return emptyList()
        val reports = ArrayList<ModuleReport>(records.size)
        return withGuard(app) {
            val promoted = LinkedHashMap<String, StagedRecord>()
            val dropped = LinkedHashSet<String>()
            for (r in records) {
                val file = File(stagingDir(app), "${r.sha256}.jar")
                if (!file.isFile) {
                    reports += ModuleReport(r.name, ModuleOutcome.FAILED, 0, 0, "staged file is gone")
                    continue
                }
                val bytes = file.readBytes()
                if (com.morpho.core.util.Hashes.sha256Hex(bytes) != r.sha256) {
                    file.delete()
                    reports += ModuleReport(r.name, ModuleOutcome.FAILED, 0, 0, "staged file no longer matches its sha256, dropped")
                    continue
                }
                val entry = ModuleEntry(r.name, r.version, r.entryClass, r.sha256, null, null, null)
                val result = applyFull(app, cfg, entry, bytes)
                reports += ModuleReport(r.name, result.outcome, bytes.size.toLong(), result.millis, result.error?.message ?: result.error?.javaClass?.simpleName)
                if (result.outcome == ModuleOutcome.LOADED || result.outcome == ModuleOutcome.UNCHANGED) {
                    promoted[r.name] = r
                } else {
                    // A staged module that cannot load is dropped instead of retried on every start:
                    // the same bytes would fail the same way, and a start that retries them pays for it
                    // every time.
                    dropped += r.name
                    file.delete()
                }
            }
            // One write, last: what loaded becomes current, and the staged list loses exactly those.
            synchronized(stateLock) {
                val st = state(app)
                for ((n, r) in promoted) {
                    val prev = st.modules[n]
                    st.modules[n] =
                        ModuleRecord(r.version, r.sha256, r.entryClass, prev?.version, prev?.sha256, prev?.entryClass, null, null)
                    st.unconfirmedModules += n
                    File(stagingDir(app), "${r.sha256}.jar").delete()
                }
                st.staged.keys.removeAll(promoted.keys + dropped)
                save(app, st)
            }
            reports
        }
    }

    /**
     * Holds the update lock for the duration of [block], so activation and cleanup cannot delete a
     * version another process or thread is using. The lock is a file lock, so it holds across
     * processes; a second caller waits for the first to finish rather than racing it.
     */
    private fun <T> withGuard(
        app: Context,
        block: () -> T,
    ): T {
        val dir = stateFile(app).parentFile ?: app.filesDir
        dir.mkdirs()
        java.io.RandomAccessFile(File(dir, "guard.lock"), "rw").use { raf ->
            val lock = raf.channel.lock()
            try {
                return block()
            } finally {
                lock.release()
            }
        }
    }

    private fun stagingDir(app: Context): File = File(app.filesDir, "morpho-update/staged")

    /**
     * Crash-loop protection, launch side. Call once per process start (after [configure], typically in
     * Application.onCreate). When the last update was never confirmed healthy and the app has now
     * started [Config.maxUnconfirmedLaunches] times without a confirmation, every unconfirmed module
     * is rolled back through the same state-bound, signature-verified path as [rollback]. Returns the
     * names of the modules it rolled back, empty when nothing was unconfirmed or the launch budget was
     * not reached yet.
     */
    public fun enforceHealth(context: Context): List<String> {
        val cfg = config ?: throw com.morpho.core.error.MorphoUpdateException(com.morpho.core.error.MorphoException.Code.CONFIG, "MorphoUpdate.configure() was not called")
        val app = context.applicationContext
        synchronized(stateLock) {
            val st = state(app)
            if (st.unconfirmedModules.isEmpty()) return emptyList()
            st.unconfirmedLaunches++
            if (st.unconfirmedLaunches < cfg.maxUnconfirmedLaunches) {
                save(app, st)
                return emptyList()
            }
            st.crash?.let { c ->
                android.util.Log.w("MorphoUpdate", "rolling back after a crash in ${c.cause} (manifest ${c.manifestVersion}): ${c.detail}")
            }
            val names = st.unconfirmedModules.toList()
            val rolledBack = ArrayList<String>(names.size)
            for (n in names) {
                val ok =
                    try {
                        rollbackModuleLocked(app, cfg, st, n, persist = false)
                    } catch (e: Exception) {
                        android.util.Log.w("MorphoUpdate", "health rollback of $n failed", e)
                        false
                    }
                if (ok) rolledBack += n
            }
            st.unconfirmedModules.clear()
            st.unconfirmedLaunches = 0
            save(app, st)
            return rolledBack
        }
    }

    /**
     * Crash-loop protection, healthy side. Call once the app has proven stable after an update (for
     * example after the first frame, or after your own smoke check). Marks every freshly installed
     * module healthy so [enforceHealth] leaves them alone.
     */
    public fun confirmHealthy(context: Context) {
        val app = context.applicationContext
        synchronized(stateLock) {
            val st = state(app)
            if (st.unconfirmedModules.isEmpty() && st.unconfirmedLaunches == 0 && st.crash == null) return
            st.unconfirmedModules.clear()
            st.unconfirmedLaunches = 0
            st.crash = null
            save(app, st)
        }
    }

    // =========================================================================

    private fun runCheck(
        app: Context,
        cfg: Config,
    ): UpdateReport {
        if (cfg.requireUnmetered && (cfg.meteredCheck?.invoke(app) ?: isMetered(app))) {
            return UpdateReport(Status.METERED_DEFERRED, null, emptyList(), 0, "network is metered and requireUnmetered is on")
        }
        val manifestBytes =
            try {
                fetchManifest(app, cfg)
            } catch (e: Exception) {
                return UpdateReport(Status.CHECK_FAILED, null, emptyList(), 0, "endpoint failed: ${e.message ?: e.javaClass.simpleName}")
            }
        val manifest =
            try {
                parseManifest(manifestBytes)
            } catch (e: Exception) {
                return UpdateReport(Status.CHECK_FAILED, null, emptyList(), 0, "bad manifest: ${e.message ?: e.javaClass.simpleName}")
            }
        if (manifest.channel != cfg.channel) {
            return UpdateReport(Status.WRONG_CHANNEL, manifest.version, emptyList(), 0, "manifest is for channel ${manifest.channel}")
        }
        val appVersion = appVersionCode(app)
        if (manifest.minAppVersion != null && appVersion < manifest.minAppVersion ||
            manifest.maxAppVersion != null && appVersion > manifest.maxAppVersion
        ) {
            return UpdateReport(Status.APP_VERSION_NOT_TARGETED, manifest.version, emptyList(), 0, "targets app versions ${manifest.minAppVersion}..${manifest.maxAppVersion}, this is $appVersion")
        }
        val st: State
        val installedVersions: Map<String, Int>
        synchronized(stateLock) {
            st = state(app)
            // Snapshot under the lock: rollback/enforceHealth can mutate the map concurrently.
            val v = HashMap<String, Int>(st.modules.size)
            for ((k, r) in st.modules) v[k] = r.version
            installedVersions = v
        }
        if (manifest.rolloutPercent < 100 && !inRollout(st.installId, manifest.version, manifest.rolloutPercent)) {
            return UpdateReport(Status.NOT_IN_ROLLOUT, manifest.version, emptyList(), 0, "rollout is ${manifest.rolloutPercent}%")
        }
        if (manifest.version <= st.lastManifestVersion) {
            return UpdateReport(Status.UP_TO_DATE, manifest.version, emptyList(), 0, "last applied manifest is ${st.lastManifestVersion}")
        }
        if (manifest.retract != null) {
            return retract(app, cfg, manifest)
        }
        val offLimits = manifest.modules.firstOrNull { !entryClassAllowed(app, cfg, it.entryClass) }
        if (offLimits != null) {
            return UpdateReport(Status.POLICY_VIOLATION, manifest.version, emptyList(), 0, "module ${offLimits.name}: entry class ${offLimits.entryClass} is outside the allowed packages")
        }
        if (cfg.publicKey != null) {
            val verifier = SignatureModuleVerifier(cfg.publicKey, cfg.signatureAlgorithm)
            val bad = manifest.modules.firstOrNull { m -> m.signature == null || !verifier.verifyEntry(m.name, m.version, m.entryClass, m.sha256, m.signature) }
            if (bad != null) {
                return UpdateReport(Status.SIGNATURE_INVALID, manifest.version, emptyList(), 0, "module ${bad.name} has no valid signature")
            }
            val badPatch =
                manifest.layoutPatches.firstOrNull { p ->
                    p.signature == null ||
                        if (p.clear) !verifier.verifyLayoutPatchClear(p.layout, p.signature) else !verifier.verifyLayoutPatch(p.layout, p.sha256, p.signature)
                }
            if (badPatch != null) {
                return UpdateReport(Status.SIGNATURE_INVALID, manifest.version, emptyList(), 0, "layout patch ${badPatch.layout} has no valid signature")
            }
        }
        val tamperedPatch = manifest.layoutPatches.firstOrNull { p -> !p.clear && p.url == null && com.morpho.core.util.Hashes.sha256Hex(p.opsJson.toByteArray(Charsets.UTF_8)) != p.sha256.trim().lowercase() }
        if (tamperedPatch != null) {
            return UpdateReport(Status.SIGNATURE_INVALID, manifest.version, emptyList(), 0, "layout patch ${tamperedPatch.layout}: ops do not match their sha256")
        }

        // A module built for another base build is skipped before anything is fetched: it was
        // compiled against classes and resources this build may not have.
        val currentBaseId = baseId(app)
        val eligible = manifest.modules.filter { it.baseId == null || it.baseId == currentBaseId }
        if (eligible.isEmpty() && manifest.modules.isNotEmpty()) {
            return UpdateReport(
                Status.BASE_MISMATCH,
                manifest.version,
                emptyList(),
                0,
                "every module is built for another base build; this build is $currentBaseId",
            )
        }

        // Phase 1: download every module file, at most maxConcurrentDownloads at a time. Phase 2 then
        // applies them one by one in manifest order, so network waits overlap while class loading
        // stays exactly as deterministic as the old sequential loop.
        val downloaded = downloadAll(app, cfg, eligible, installedVersions)
        val byName = HashMap<String, ModuleDownload>(eligible.size)
        for ((i, m) in eligible.withIndex()) byName[m.name] = downloaded[i]
        val reports = ArrayList<ModuleReport>(manifest.modules.size)
        var totalBytes = 0L
        var failed = false
        var loadedAny = false
        for ((i, m) in manifest.modules.withIndex()) {
            val d = byName[m.name]
            if (d == null) {
                reports += ModuleReport(m.name, ModuleOutcome.BASE_MISMATCH, 0, 0, "built for base ${m.baseId}, this build is $currentBaseId")
                continue
            }
            val bytes = d.bytes
            if (bytes == null) {
                failed = true
                reports += ModuleReport(m.name, ModuleOutcome.FAILED, 0, 0, d.error)
                continue
            }
            var moduleBytes = bytes.size.toLong()
            var result =
                if (d.isPatch) {
                    cfg.manager.applyPatch(app, m.name, bytes, m.version, m.entryClass, m.sha256)
                } else {
                    applyFull(app, cfg, m, bytes)
                }
            if (d.isPatch && result.outcome == ModuleOutcome.FAILED && m.url != null) {
                // The stored base may be gone or older than the hop expects; the full file always works.
                val fullBytes =
                    try {
                        download(app, cfg, m.url, m.name)
                    } catch (e: Exception) {
                        null
                    }
                if (fullBytes != null) {
                    moduleBytes += fullBytes.size
                    result = applyFull(app, cfg, m, fullBytes)
                }
            }
            totalBytes += moduleBytes
            if (result.outcome == ModuleOutcome.FAILED) failed = true
            if (result.outcome == ModuleOutcome.LOADED) loadedAny = true
            reports += ModuleReport(m.name, result.outcome, moduleBytes, result.millis, result.error?.message ?: result.error?.javaClass?.simpleName)
        }

        if (!failed) {
            synchronized(stateLock) {
                val cur = state(app)
                for ((i, m) in manifest.modules.withIndex()) {
                    val r = reports[i]
                    if (r.outcome == ModuleOutcome.LOADED) {
                        val prev = cur.modules[m.name]
                        cur.modules[m.name] =
                            ModuleRecord(
                                m.version, m.sha256.trim().lowercase(), m.entryClass,
                                prev?.version, prev?.sha256, prev?.entryClass,
                                m.signature?.let { java.util.Base64.getEncoder().encodeToString(it) },
                                prev?.signature,
                            )
                        cur.unconfirmedModules += m.name
                        val mm = cur.metrics[m.name]
                        cur.metrics[m.name] =
                            ModuleMetrics(
                                m.name,
                                (mm?.applyCount ?: 0) + 1,
                                r.millis,
                                r.bytes,
                                (mm?.totalApplyBytes ?: 0) + r.bytes,
                            )
                    }
                }
                if (loadedAny) cur.unconfirmedLaunches = 0
                cur.lastManifestVersion = manifest.version
                save(app, cur)
            }
        }
        // Layout patches apply only when the module phase is clean, same gate as the state save: a
        // half-applied manifest must not leave new views on screen either. Inline ops ride inside
        // the manifest itself; MVP (binary) payloads are fetched here, their bytes checked against
        // the declared sha256 and decoded, BEFORE the state save above would stick: a patch that
        // cannot be fetched or verified fails the whole check, so the next one retries it.
        val lpReports = ArrayList<LayoutPatchReport>(manifest.layoutPatches.size)
        val fetchedPatches = HashMap<String, Pair<List<com.morpho.core.patch.ViewOp>, ByteArray>>()
        for (p in manifest.layoutPatches) {
            if (p.clear || p.url == null) continue
            try {
                val bytes = download(app, cfg, p.url, "layout patch ${p.layout}")
                totalBytes += bytes.size
                if (!com.morpho.core.patch.ViewPatchBinary.isViewPatchBinary(bytes)) {
                    throw com.morpho.core.error.MorphoUpdateException(com.morpho.core.error.MorphoException.Code.UPDATE_MANIFEST, "layout patch ${p.layout}: the payload is not an MVP binary", null, com.morpho.core.error.ErrorContext(source = "update download", attribute = "layoutPatches.url", expected = "MVP bytes", actual = p.url))
                }
                if (com.morpho.core.util.Hashes.sha256Hex(bytes) != p.sha256.trim().lowercase()) {
                    throw com.morpho.core.error.MorphoUpdateException(com.morpho.core.error.MorphoException.Code.MODULE_HASH_MISMATCH, "layout patch ${p.layout}: the payload does not match its sha256", null, com.morpho.core.error.ErrorContext(source = "update download", attribute = "layoutPatches.sha256", expected = p.sha256, actual = com.morpho.core.util.Hashes.sha256Hex(bytes)))
                }
                val (payloadLayout, decoded) = com.morpho.core.patch.ViewPatchBinary.decode(bytes)
                if (payloadLayout != p.layout) {
                    throw com.morpho.core.error.MorphoUpdateException(com.morpho.core.error.MorphoException.Code.UPDATE_MANIFEST, "layout patch ${p.layout}: the payload names a different layout", null, com.morpho.core.error.ErrorContext(source = "update download", attribute = "layoutPatches.layout", expected = p.layout, actual = payloadLayout))
                }
                fetchedPatches[p.layout] = decoded to bytes
            } catch (e: Exception) {
                failed = true
                lpReports += LayoutPatchReport(p.layout, 0, 0, e.message ?: e.javaClass.simpleName)
            }
        }
        var patchesApplied = false
        if (!failed) {
            // Entries apply in manifest order, so one manifest can clear a layout and re-patch it.
            for (p in manifest.layoutPatches) {
                val ok =
                    try {
                        if (p.clear) {
                            clearLayoutPatch(app, p.layout)
                            lpReports += LayoutPatchReport(p.layout, 0, 0, null, cleared = true)
                        } else {
                            val fetched = if (p.url != null) fetchedPatches[p.layout] else null
                            val ops = fetched?.first ?: p.ops
                            com.morpho.core.inflate.ViewPatches.register(p.layout, ops)
                            saveLayoutPatch(app, p, ops, fetched?.second)
                            lpReports += LayoutPatchReport(p.layout, ops.size, ops.size, null)
                        }
                        true
                    } catch (e: Exception) {
                        lpReports += LayoutPatchReport(p.layout, 0, p.ops.size, e.message ?: e.javaClass.simpleName)
                        false
                    }
                if (ok) patchesApplied = true
            }
            // A failed patch write stays local to its LayoutPatchReport.error: the manifest version is
            // already recorded by the state save above, and file writes to filesDir practically do not fail.
        }
        val status =
            when {
                failed -> Status.MODULE_FAILED
                loadedAny || patchesApplied -> Status.APPLIED
                else -> Status.NOTHING_NEW
            }
        return UpdateReport(status, manifest.version, reports, totalBytes, "checked ${cfg.endpoint}", lpReports)
    }

    private fun layoutPatchDir(app: Context): File = File(app.filesDir, "morpho-update/layout-patches")

    /**
     * A layout name becomes a file name: anything that could escape the patch directory is refused.
     * Checked at manifest parse time and again at the file operations, so a bad name can never turn
     * into a write or delete outside `morpho-update/layout-patches`.
     */
    private fun unsafeLayoutName(layout: String): Boolean =
        layout.isEmpty() || layout.length > 200 ||
            layout.contains('/') || layout.contains('\\') || layout.contains("..") ||
            layout.any { it.code < 32 || it.code == 127 }

    /** The patch file for [layout], proven to stay inside [dir]. */
    private fun layoutPatchFile(
        dir: File,
        layout: String,
        ext: String = "mvp",
    ): File {
        if (unsafeLayoutName(layout)) throw IllegalArgumentException("unsafe layout name: $layout")
        val f = File(dir, "$layout.$ext")
        check(f.canonicalFile.parentFile == dir.canonicalFile) { "layout patch file escapes its directory: $layout" }
        return f
    }

    private fun saveLayoutPatch(
        app: Context,
        entry: LayoutPatchEntry,
        ops: List<com.morpho.core.patch.ViewOp>,
        mvpPayload: ByteArray?,
    ) {
        val dir = layoutPatchDir(app)
        dir.mkdirs()
        // The persisted file is one binary envelope (LayoutPatchStore): the patch's source bytes
        // exactly as they arrived (canonical ops JSON or the MVP payload), the manifest sha256 of
        // those bytes, the optional signature, and the device seal. Restore verifies all of it and
        // never parses JSON for an MVP patch. Written atomically: a crash mid-write must never
        // leave half a patch behind.
        val seal = LayoutPatchSeal.seal(app, entry.layout, entry.sha256)
        if (seal == null) {
            android.util.Log.w("Morpho", "No layout patch seal key available; patch for \"${entry.layout}\" applies until the next start but is not persisted")
            return
        }
        val bytes =
            LayoutPatchStore.encode(
                entry.layout,
                entry.sha256,
                entry.signature,
                seal,
                if (mvpPayload != null) LayoutPatchStore.FORMAT_MVP else LayoutPatchStore.FORMAT_JSON_OPS,
                mvpPayload ?: entry.opsJson.toByteArray(Charsets.UTF_8),
            )
        val target = layoutPatchFile(dir, entry.layout)
        val tmp = File(dir, "${entry.layout}.tmp")
        tmp.writeBytes(bytes)
        if (!tmp.renameTo(target)) {
            tmp.delete()
            target.writeBytes(bytes)
        }
        // A previous version persisted JSON envelopes; keep one file per layout.
        layoutPatchFile(dir, entry.layout, "json").delete()
    }

    /**
     * Re-registers every layout patch stored by earlier checks, so patched layouts render changed from
     * app start, before any new check runs. Call once from `Application.onCreate`, after [configure].
     *
     * A stored patch is verified before it is registered, never trusted: its ops must hash to the
     * stored sha256, it must carry a valid device seal ([LayoutPatchSeal]), and when
     * [Config.publicKey] is set its stored signature must verify against the key, exactly like a
     * manifest entry. A patch that fails any check, or one written by an older Morpho without the
     * full integrity data, is dropped; the next update check re-applies it in the verified form.
     * Returns how many layouts got their patch back.
     */
    public fun restoreLayoutPatches(app: Context): Int {
        val files = layoutPatchDir(app).listFiles { f -> f.extension == "json" || f.extension == "mvp" } ?: return 0
        var restored = 0
        for (f in files.sortedBy { it.name }) {
            try {
                val head = f.readBytes()
                if (LayoutPatchStore.isStoreEnvelope(head)) {
                    if (restoreStoredPatch(app, f, LayoutPatchStore.decode(head), "mvp")) restored++
                    continue
                }
                val text = String(head, Charsets.UTF_8)
                if (!text.trimStart().startsWith("{")) {
                    android.util.Log.w("Morpho", "Stored layout patch ${f.name} predates integrity data, dropping it; the next check re-applies it")
                    f.delete()
                    continue
                }
                // Legacy JSON envelope: kept readable so patches saved by the previous version
                // survive the upgrade; new saves write the binary envelope.
                val o = JSONObject(text)
                val stored =
                    LayoutPatchStore.Stored(
                        o.getString("layout"),
                        o.getString("sha256"),
                        o.optString("signature").ifEmpty { null }?.let { android.util.Base64.decode(it, android.util.Base64.DEFAULT) },
                        o.optString("seal").ifEmpty { null } ?: "",
                        LayoutPatchStore.FORMAT_JSON_OPS,
                        canonicalJson(o.getJSONArray("ops")).toByteArray(Charsets.UTF_8),
                    )
                if (restoreStoredPatch(app, f, stored, "json")) restored++
            } catch (e: Exception) {
                android.util.Log.w("Morpho", "Stored layout patch ${f.name} does not parse, dropping it", e)
                f.delete()
            }
        }
        return restored
    }

    /**
     * Verifies one stored patch and registers it. The checks mirror the manifest checks: stored name
     * must match the file, the source bytes must hash to the stored sha256, the device seal must
     * verify, and the stored signature must verify when [Config.publicKey] is set. The legacy JSON
     * envelope is turned into the same [LayoutPatchStore.Stored] shape and verified here, so the two
     * on-disk formats share one verification path instead of two copies of it.
     * Returns true when the patch registered.
     */
    private fun restoreStoredPatch(
        app: Context,
        f: File,
        stored: LayoutPatchStore.Stored,
        ext: String,
    ): Boolean {
        val layout = stored.layout
        if (unsafeLayoutName(layout) || f.name != "$layout.$ext") {
            android.util.Log.w("Morpho", "Stored layout patch ${f.name} has an unsafe or mismatched layout name, dropping it")
            f.delete()
            return false
        }
        val sha = stored.sha256.trim().lowercase()
        if (com.morpho.core.util.Hashes.sha256Hex(stored.source) != sha) {
            android.util.Log.w("Morpho", "Stored layout patch ${f.name} fails its sha256 check, dropping it")
            f.delete()
            return false
        }
        if (!LayoutPatchSeal.verify(app, layout, sha, stored.seal)) {
            android.util.Log.w("Morpho", "Stored layout patch ${f.name} fails its device seal (edited, or sealed by another install), dropping it; the next check re-applies it")
            f.delete()
            return false
        }
        val key = config?.publicKey
        if (key != null) {
            if (stored.signature == null || !SignatureModuleVerifier(key, config?.signatureAlgorithm ?: "SHA256withRSA").verifyLayoutPatch(layout, sha, stored.signature)) {
                android.util.Log.w("Morpho", "Stored layout patch ${f.name} fails signature verification, dropping it")
                f.delete()
                return false
            }
        }
        val ops =
            when (stored.format) {
                LayoutPatchStore.FORMAT_MVP -> {
                    val (payloadLayout, decoded) = com.morpho.core.patch.ViewPatchBinary.decode(stored.source)
                    if (payloadLayout != layout) {
                        android.util.Log.w("Morpho", "Stored layout patch ${f.name} carries a payload for $payloadLayout, dropping it")
                        f.delete()
                        return false
                    }
                    decoded
                }
                else -> parseViewOps(layout, JSONArray(String(stored.source, Charsets.UTF_8)))
            }
        com.morpho.core.inflate.ViewPatches.register(layout, ops)
        return true
    }

    /** Drops the stored and registered patch for [layout]; the layout renders as shipped again. */
    public fun clearLayoutPatch(
        app: Context,
        layout: String,
    ) {
        com.morpho.core.inflate.ViewPatches.unregister(layout)
        layoutPatchFile(layoutPatchDir(app), layout).delete()
        layoutPatchFile(layoutPatchDir(app), layout, "json").delete()
    }

    private class ModuleDownload(
        val bytes: ByteArray?,
        val error: String?,
        val isPatch: Boolean = false,
    )

    /** Applies a full module file downloaded to a temp file; the file is always cleaned up. */
    private fun applyFull(
        app: Context,
        cfg: Config,
        m: ModuleEntry,
        bytes: ByteArray,
    ): ModuleResult {
        // A fresh file per apply: the module name never shapes the path, and two checks cannot share one.
        val tmp = File.createTempFile("morpho-update-", ".jar", app.cacheDir)
        return try {
            tmp.writeBytes(bytes)
            cfg.manager.apply(app, listOf(ModuleSpec(m.name, m.version, tmp, m.entryClass, m.sha256))).single()
        } catch (e: Exception) {
            ModuleResult(m.name, ModuleOutcome.FAILED, 0, e)
        } finally {
            tmp.delete()
        }
    }

    /** Fetches every module body, bounded-parallel, and returns one result per manifest entry, in order. */
    private fun downloadAll(
        app: Context,
        cfg: Config,
        modules: List<ModuleEntry>,
        installedVersions: Map<String, Int>,
    ): List<ModuleDownload> {
        if (modules.size <= 1 || cfg.maxConcurrentDownloads <= 1) {
            return modules.map { fetchOne(app, cfg, it, installedVersions[it.name]) }
        }
        val pool = java.util.concurrent.Executors.newFixedThreadPool(minOf(cfg.maxConcurrentDownloads, modules.size))
        try {
            val futures = modules.map { m -> pool.submit(java.util.concurrent.Callable { fetchOne(app, cfg, m, installedVersions[m.name]) }) }
            return futures.map { f ->
                try {
                    f.get()
                } catch (e: InterruptedException) {
                    Thread.currentThread().interrupt()
                    ModuleDownload(null, "download failed: interrupted")
                } catch (e: Exception) {
                    ModuleDownload(null, "download failed: ${e.message ?: e.javaClass.simpleName}")
                }
            }
        } finally {
            pool.shutdownNow()
        }
    }

    private fun fetchOne(
        app: Context,
        cfg: Config,
        m: ModuleEntry,
        installedVersion: Int?,
    ): ModuleDownload =
        try {
            val hop = m.patches.firstOrNull { it.fromVersion == installedVersion }
            val sourceUrl: String
            val isPatch: Boolean
            when {
                hop != null -> {
                    sourceUrl = hop.patchUrl
                    isPatch = true
                }
                m.patchUrl != null -> {
                    sourceUrl = m.patchUrl
                    isPatch = true
                }
                m.url != null -> {
                    sourceUrl = m.url
                    isPatch = false
                }
                else -> throw java.io.IOException("no patch from the installed version (${installedVersion ?: "none"}) and no full url")
            }
            ModuleDownload(download(app, cfg, sourceUrl, m.name), null, isPatch)
        } catch (e: Exception) {
            ModuleDownload(null, "download failed: ${e.message ?: e.javaClass.simpleName}")
        }

    /** Stable bucket 0..99 for this install and manifest version, so a rollout picks the same devices every check. */
    internal fun inRollout(
        installId: String,
        manifestVersion: Long,
        percent: Int,
    ): Boolean {
        val digest = MessageDigest.getInstance("SHA-256").digest("$installId:$manifestVersion".toByteArray(Charsets.UTF_8))
        val bucket = ((digest[0].toInt() and 0xFF) * 256 + (digest[1].toInt() and 0xFF)) % 100
        return bucket < percent
    }

    private fun parseManifest(bytes: ByteArray): Manifest {
        val o =
            try {
                JSONObject(String(bytes, Charsets.UTF_8))
            } catch (e: org.json.JSONException) {
                throw com.morpho.core.error.MorphoUpdateException(com.morpho.core.error.MorphoException.Code.UPDATE_MANIFEST, "Manifest is not valid JSON: ${e.message}", e, com.morpho.core.error.ErrorContext(source = "update manifest", expected = "a JSON object with a modules array"))
            }
        val modules = ArrayList<ModuleEntry>()
        val arr: JSONArray = o.optJSONArray("modules") ?: JSONArray()
        for (i in 0 until arr.length()) {
            val m = arr.getJSONObject(i)
            val url = m.optString("url").ifEmpty { null }
            val patchUrl = m.optString("patchUrl").ifEmpty { null }
            val hopsArr = m.optJSONArray("patches")
            val hops = ArrayList<PatchHop>()
            if (hopsArr != null) {
                for (j in 0 until hopsArr.length()) {
                    val p = hopsArr.getJSONObject(j)
                    hops += PatchHop(p.getInt("from"), p.getString("patchUrl"))
                }
            }
            if (patchUrl != null && hops.isNotEmpty()) {
                throw com.morpho.core.error.MorphoUpdateException(com.morpho.core.error.MorphoException.Code.UPDATE_MANIFEST, "module ${m.optString("name")} has both patchUrl and patches", null, com.morpho.core.error.ErrorContext(source = "update manifest", module = m.optString("name"), attribute = "patchUrl / patches", expected = "one patch style", actual = "both"))
            }
            if (url == null && patchUrl == null && hops.isEmpty()) {
                throw com.morpho.core.error.MorphoUpdateException(com.morpho.core.error.MorphoException.Code.UPDATE_MANIFEST, "module ${m.optString("name")} has nothing to download", null, com.morpho.core.error.ErrorContext(source = "update manifest", module = m.optString("name"), attribute = "url / patchUrl / patches", expected = "at least one of them", actual = "none"))
            }
            if (patchUrl != null && url != null) {
                throw com.morpho.core.error.MorphoUpdateException(com.morpho.core.error.MorphoException.Code.UPDATE_MANIFEST, "module ${m.optString("name")} needs exactly one of url/patchUrl", null, com.morpho.core.error.ErrorContext(source = "update manifest", module = m.optString("name"), attribute = "url / patchUrl", expected = "exactly one of the two", actual = "both"))
            }
            val name = m.getString("name")
            // The name becomes part of a file name before anything else looks at it, so it is checked here.
            if (!name.matches(MorphoModules.MODULE_NAME)) {
                throw com.morpho.core.error.MorphoUpdateException(com.morpho.core.error.MorphoException.Code.UPDATE_MANIFEST, "module has an unsafe name", null, com.morpho.core.error.ErrorContext(source = "update manifest", module = name, attribute = "modules.name", expected = "[A-Za-z0-9_.-]+", actual = name))
            }
            modules +=
                ModuleEntry(
                    name = name,
                    version = m.getInt("version"),
                    entryClass = m.getString("entryClass"),
                    sha256 = m.getString("sha256"),
                    url = url,
                    patchUrl = patchUrl,
                    signature = m.optString("signature").ifEmpty { null }?.let { android.util.Base64.decode(it, android.util.Base64.DEFAULT) },
                    patches = hops,
                    baseId = m.optString("baseId").ifEmpty { null },
                )
        }
        return Manifest(
            version = o.getLong("version"),
            channel = o.optString("channel", "stable"),
            minAppVersion = if (o.has("minAppVersion")) o.getLong("minAppVersion") else null,
            maxAppVersion = if (o.has("maxAppVersion")) o.getLong("maxAppVersion") else null,
            rolloutPercent = o.optInt("rollout", 100).coerceIn(0, 100),
            modules = modules,
            retract = parseRetract(o),
            layoutPatches = parseLayoutPatches(o),
        )
    }

    /**
     * Parses the optional top-level `"layoutPatches"` array. A patch entry needs `layout` and
     * `sha256`, plus the ops themselves either inline (`ops`, a JSON array; the hash covers its
     * canonical form, recomputed and checked before anything applies) or by reference (`url`, an MVP
     * binary payload; the hash covers the exact downloaded bytes, checked after the fetch). A clear
     * entry (`"clear": true`) needs only `layout` and retracts the layout's stored patch.
     * `signature` is required only when [Config.publicKey] is set, exactly like module entries.
     */
    private fun parseLayoutPatches(o: JSONObject): List<LayoutPatchEntry> {
        val arr = o.optJSONArray("layoutPatches") ?: return emptyList()
        val out = ArrayList<LayoutPatchEntry>(arr.length())
        for (i in 0 until arr.length()) {
            val e = arr.getJSONObject(i)
            val layout = e.getString("layout")
            if (unsafeLayoutName(layout)) {
                throw com.morpho.core.error.MorphoUpdateException(com.morpho.core.error.MorphoException.Code.UPDATE_MANIFEST, "layout patch has an unsafe layout name", null, com.morpho.core.error.ErrorContext(source = "update manifest", attribute = "layoutPatches.layout", expected = "a plain layout name: no path separators, no '..', no control characters", actual = layout))
            }
            val signature = e.optString("signature").ifEmpty { null }?.let { android.util.Base64.decode(it, android.util.Base64.DEFAULT) }
            if (e.optBoolean("clear", false)) {
                if (e.has("ops") || e.has("url")) {
                    throw com.morpho.core.error.MorphoUpdateException(com.morpho.core.error.MorphoException.Code.UPDATE_MANIFEST, "layout patch $layout is both a clear and a patch", null, com.morpho.core.error.ErrorContext(source = "update manifest", attribute = "layoutPatches.clear", expected = "either clear: true or an ops array, not both"))
                }
                out += LayoutPatchEntry(layout = layout, ops = emptyList(), opsJson = "", sha256 = "", signature = signature, clear = true)
                continue
            }
            val url = e.optString("url").ifEmpty { null }
            val opsArr = e.optJSONArray("ops")
            if (url != null && opsArr != null) {
                throw com.morpho.core.error.MorphoUpdateException(com.morpho.core.error.MorphoException.Code.UPDATE_MANIFEST, "layout patch $layout has both ops and a url", null, com.morpho.core.error.ErrorContext(source = "update manifest", attribute = "layoutPatches.ops", expected = "either an ops array or an MVP payload url, not both"))
            }
            if (url != null) {
                // Binary delivery: the sha256 (and signature) cover the MVP payload bytes, checked
                // after download. The ops arrive when the payload is fetched and decoded.
                out += LayoutPatchEntry(layout = layout, ops = emptyList(), opsJson = "", sha256 = e.getString("sha256"), signature = signature, url = url)
                continue
            }
            if (opsArr == null) {
                throw com.morpho.core.error.MorphoUpdateException(com.morpho.core.error.MorphoException.Code.UPDATE_MANIFEST, "layout patch $layout has no ops", null, com.morpho.core.error.ErrorContext(source = "update manifest", attribute = "layoutPatches.ops", expected = "a JSON array of view operations, or a url to an MVP payload"))
            }
            val canonical = canonicalJson(opsArr)
            val entry =
                LayoutPatchEntry(
                    layout = layout,
                    ops = parseViewOps(layout, opsArr),
                    opsJson = canonical,
                    sha256 = e.getString("sha256"),
                    signature = signature,
                )
            out += entry
        }
        return out
    }

    /** One ops array element -> one [com.morpho.core.patch.ViewOp]. Unknown op names are rejected. */
    private fun parseViewOps(
        layout: String,
        arr: JSONArray,
    ): List<com.morpho.core.patch.ViewOp> {
        val out = ArrayList<com.morpho.core.patch.ViewOp>(arr.length())
        for (i in 0 until arr.length()) {
            val o = arr.getJSONObject(i)
            val target = o.getString("target")
            out +=
                when (o.getString("op")) {
                    "set" ->
                        com.morpho.core.patch.ViewOp.Set(
                            target,
                            attrs = o.optJSONObject("attrs")?.let { jsonToKotlinMap(it) } ?: emptyMap(),
                            layoutParams = o.optJSONObject("layoutParams")?.let { jsonToKotlinMap(it) } ?: emptyMap(),
                        )
                    "remove" -> com.morpho.core.patch.ViewOp.Remove(target)
                    "replace" ->
                        com.morpho.core.patch.ViewOp.Replace(
                            target,
                            parseViewNode(layout, o.getJSONObject("view")),
                        )
                    else ->
                        throw com.morpho.core.error.MorphoUpdateException(com.morpho.core.error.MorphoException.Code.UPDATE_MANIFEST, "layout patch $layout op $i has an unknown op", null, com.morpho.core.error.ErrorContext(source = "update manifest", attribute = "layoutPatches.ops[$i].op", expected = "set, remove or replace", actual = o.optString("op")))
                }
        }
        return out
    }

    /** A `replace` op's view is one layout node object; the streaming parser reads it as a one-node document. */
    private fun parseViewNode(
        layout: String,
        view: JSONObject,
    ): com.morpho.core.parser.LayoutNode =
        try {
            com.morpho.core.parser.MoshiStreamingParser().parse(("{\"root\":" + canonicalJson(view) + "}").byteInputStream())
        } catch (e: Exception) {
            throw com.morpho.core.error.MorphoUpdateException(com.morpho.core.error.MorphoException.Code.UPDATE_MANIFEST, "layout patch $layout has a view that does not parse: ${e.message}", e, com.morpho.core.error.ErrorContext(source = "update manifest", attribute = "layoutPatches.ops.view", expected = "one layout node object"))
        }

    private fun jsonToKotlinMap(o: JSONObject): Map<String, Any?> {
        val out = LinkedHashMap<String, Any?>(o.length())
        for (k in o.keys()) out[k] = jsonToKotlin(o.get(k))
        return out
    }

    private fun jsonToKotlin(v: Any?): Any? =
        when (v) {
            null, JSONObject.NULL -> null
            is JSONObject -> jsonToKotlinMap(v)
            is JSONArray -> (0 until v.length()).map { jsonToKotlin(v.get(it)) }
            else -> v
        }

    /**
     * The canonical JSON text hashes and signatures cover: object keys sorted, array order kept, no
     * insignificant whitespace, strings/numbers in org.json's own escaping. A build side canonicalizes
     * Public so a build/signing tool canonicalizes the ops array with exactly the client's rule.
     */
    public fun canonicalJson(v: Any?): String {
        val sb = StringBuilder()
        writeCanonical(v, sb)
        return sb.toString()
    }

    private fun writeCanonical(
        v: Any?,
        sb: StringBuilder,
    ) {
        when (v) {
            null, JSONObject.NULL -> sb.append("null")
            is JSONObject -> {
                sb.append('{')
                val keys = ArrayList<String>(v.length())
                for (k in v.keys()) keys += k
                keys.sort()
                keys.forEachIndexed { i, k ->
                    if (i > 0) sb.append(',')
                    sb.append(JSONObject.quote(k)).append(':')
                    writeCanonical(v.get(k), sb)
                }
                sb.append('}')
            }
            is JSONArray -> {
                sb.append('[')
                for (i in 0 until v.length()) {
                    if (i > 0) sb.append(',')
                    writeCanonical(v.get(i), sb)
                }
                sb.append(']')
            }
            is String -> sb.append(JSONObject.quote(v))
            is Boolean -> sb.append(if (v) "true" else "false")
            is Number -> sb.append(JSONObject.numberToString(v))
            else -> sb.append(JSONObject.quote(v.toString()))
        }
    }

    /** `"retract": true` = every installed module, `"retract": ["name", ...]` = those modules, absent/false = none. */
    private fun parseRetract(o: JSONObject): Set<String>? {
        val field = o.opt("retract") ?: return null
        return when (field) {
            JSONObject.NULL -> null
            is Boolean -> if (field) emptySet() else null
            is JSONArray -> (0 until field.length()).mapTo(HashSet()) { field.getString(it) }
            else ->
                throw com.morpho.core.error.MorphoUpdateException(
                    com.morpho.core.error.MorphoException.Code.UPDATE_MANIFEST,
                    "retract must be true or a list of module names",
                    null,
                    com.morpho.core.error.ErrorContext(source = "update manifest", attribute = "retract", expected = "true or a JSON array of module names", actual = field.javaClass.simpleName),
                )
        }
    }

    // versionCode is the only field below API 28; longVersionCode is the modern one above it.
    @Suppress("DEPRECATION")
    private fun appVersionCode(app: Context): Long {
        val info = app.packageManager.getPackageInfo(app.packageName, 0)
        return if (android.os.Build.VERSION.SDK_INT >= 28) info.longVersionCode else info.versionCode.toLong()
    }

    private fun appVersionName(app: Context): String = app.packageManager.getPackageInfo(app.packageName, 0).versionName ?: ""

    /**
     * The identity of this build: package name, version code and version name. A manifest module
     * entry carries the same string in `"baseId"`, recorded from this function when the module was
     * built, and a module whose base id is not this one is skipped before it is downloaded. Two
     * builds with the same version code and name share a base id, so bump one of them when the
     * classes a module compiles against change.
     */
    public fun baseId(app: Context): String = "${app.packageName}:${appVersionCode(app)}:${appVersionName(app)}"

    /** ConnectivityManager's word on whether the active network is metered; no network counts as not metered (the check then fails the usual way). */
    private fun isMetered(app: Context): Boolean {
        val cm = app.getSystemService(Context.CONNECTIVITY_SERVICE) as? android.net.ConnectivityManager ?: return false
        return cm.isActiveNetworkMetered
    }

    // =========================================================================
    // State: last applied manifest, per-module current/previous versions (for rollback)
    // =========================================================================

    internal class ModuleRecord(
        val version: Int,
        val sha256: String,
        val entryClass: String,
        val previousVersion: Int?,
        val previousSha256: String?,
        val previousEntryClass: String?,
        /** Base64 of the manifest signature this record was installed under (null when unsigned mode). */
        val signature: String? = null,
        val previousSignature: String? = null,
    )

    internal class State(
        var lastManifestVersion: Long,
        val installId: String,
        val modules: MutableMap<String, ModuleRecord>,
        /** ETag and body of the last manifest served, for conditional checks. */
        var manifestEtag: String? = null,
        var manifestBody: String? = null,
        /** Freshly installed modules not yet confirmed healthy; see [enforceHealth]/[confirmHealthy]. */
        val unconfirmedModules: MutableSet<String> = mutableSetOf(),
        var unconfirmedLaunches: Int = 0,
        /** Accumulated per-module install cost; see [metrics]. */
        val metrics: MutableMap<String, ModuleMetrics> = mutableMapOf(),
        /** The last crash seen while an update was active; see [recordCrashes]/[crashRecord]. */
        var crash: CrashRecord? = null,
        /** Modules that are staged and not active yet; see [stage]/[activateStaged]. */
        val staged: MutableMap<String, StagedRecord> = linkedMapOf(),
    )

    private var cachedState: State? = null

    private fun state(app: Context): State {
        cachedState?.let { return it }
        val f = stateFile(app)
        val st =
            if (f.isFile) {
                try {
                    val o = JSONObject(f.readText())
                    val mods = HashMap<String, ModuleRecord>()
                    val m = o.optJSONObject("modules") ?: JSONObject()
                    for (k in m.keys()) {
                        val r = m.getJSONObject(k)
                        mods[k] =
                            ModuleRecord(
                                r.getInt("version"), r.getString("sha256"), r.getString("entryClass"),
                                if (r.has("previousVersion")) r.getInt("previousVersion") else null,
                                r.optString("previousSha256").ifEmpty { null },
                                r.optString("previousEntryClass").ifEmpty { null },
                                r.optString("signature").ifEmpty { null },
                                r.optString("previousSignature").ifEmpty { null },
                            )
                    }
                    State(
                        o.optLong("lastManifestVersion", 0),
                        o.optString("installId").ifEmpty { newInstallId() },
                        mods,
                        o.optString("manifestEtag").ifEmpty { null },
                        o.optString("manifestBody").ifEmpty { null },
                        (o.optJSONArray("unconfirmed") ?: JSONArray()).let { arr -> (0 until arr.length()).mapTo(mutableSetOf()) { arr.getString(it) } },
                        o.optInt("unconfirmedLaunches", 0),
                        (o.optJSONObject("metrics") ?: JSONObject()).let { mj ->
                            val out = HashMap<String, ModuleMetrics>()
                            for (k in mj.keys()) {
                                val q = mj.getJSONObject(k)
                                out[k] = ModuleMetrics(k, q.getInt("applyCount"), q.getLong("lastApplyMillis"), q.getLong("lastApplyBytes"), q.getLong("totalApplyBytes"))
                            }
                            out
                        },
                        o.optJSONObject("crash")?.let { c ->
                            CrashRecord(
                                c.optString("cause", "unknown"),
                                c.optString("detail").ifEmpty { null },
                                (c.optJSONArray("modules") ?: JSONArray()).let { arr -> (0 until arr.length()).map { arr.getString(it) } },
                                c.optLong("manifestVersion", 0),
                                c.optLong("at", 0),
                            )
                        },
                        (o.optJSONObject("staged") ?: JSONObject()).let { sj ->
                            val out = LinkedHashMap<String, StagedRecord>()
                            for (k in sj.keys()) {
                                val q = sj.getJSONObject(k)
                                out[k] =
                                    StagedRecord(
                                        q.getString("name"),
                                        q.getInt("version"),
                                        q.getString("entryClass"),
                                        q.getString("sha256"),
                                        q.optBoolean("prepared", false),
                                        q.optLong("at", 0),
                                    )
                            }
                            out
                        },
                    )
                } catch (e: Exception) {
                    android.util.Log.w("MorphoUpdate", "update state was unreadable; starting fresh", e)
                    State(0, newInstallId(), HashMap())
                }
            } else {
                State(0, newInstallId(), HashMap())
            }
        cachedState = st
        return st
    }

    private fun save(
        app: Context,
        st: State,
    ) {
        val mods = JSONObject()
        for ((k, r) in st.modules) {
            mods.put(
                k,
                JSONObject()
                    .put("version", r.version)
                    .put("sha256", r.sha256)
                    .put("entryClass", r.entryClass)
                    .apply {
                        r.previousVersion?.let { put("previousVersion", it) }
                        r.previousSha256?.let { put("previousSha256", it) }
                        r.previousEntryClass?.let { put("previousEntryClass", it) }
                        r.signature?.let { put("signature", it) }
                        r.previousSignature?.let { put("previousSignature", it) }
                    },
            )
        }
        val o =
            JSONObject()
                .put("lastManifestVersion", st.lastManifestVersion)
                .put("installId", st.installId)
                .put("modules", mods)
                .apply {
                    st.manifestEtag?.let { put("manifestEtag", it) }
                    st.manifestBody?.let { put("manifestBody", it) }
                    if (st.unconfirmedModules.isNotEmpty()) put("unconfirmed", JSONArray(st.unconfirmedModules.toList()))
                    if (st.unconfirmedLaunches > 0) put("unconfirmedLaunches", st.unconfirmedLaunches)
                    if (st.staged.isNotEmpty()) {
                        val sj = JSONObject()
                        for ((k, r) in st.staged) {
                            sj.put(
                                k,
                                JSONObject()
                                    .put("name", r.name)
                                    .put("version", r.version)
                                    .put("entryClass", r.entryClass)
                                    .put("sha256", r.sha256)
                                    .put("prepared", r.prepared)
                                    .put("at", r.stagedAtMillis),
                            )
                        }
                        put("staged", sj)
                    }
                    st.crash?.let { c ->
                        put(
                            "crash",
                            JSONObject()
                                .put("cause", c.cause)
                                .put("detail", c.detail ?: "")
                                .put("modules", JSONArray(c.modules))
                                .put("manifestVersion", c.manifestVersion)
                                .put("at", c.atMillis),
                        )
                    }
                    if (st.metrics.isNotEmpty()) {
                        val mj = JSONObject()
                        for ((k, v) in st.metrics) {
                            mj.put(
                                k,
                                JSONObject()
                                    .put("applyCount", v.applyCount)
                                    .put("lastApplyMillis", v.lastApplyMillis)
                                    .put("lastApplyBytes", v.lastApplyBytes)
                                    .put("totalApplyBytes", v.totalApplyBytes),
                            )
                        }
                        put("metrics", mj)
                    }
                }
        val f = stateFile(app)
        f.parentFile?.mkdirs()
        val tmp = File(f.parentFile, "${f.name}.tmp")
        tmp.writeText(o.toString())
        if (!tmp.renameTo(f)) throw com.morpho.core.error.MorphoUpdateException(com.morpho.core.error.MorphoException.Code.UPDATE_STATE, "Could not store update state")
    }

    private fun stateFile(app: Context): File = File(app.filesDir, "morpho-update/state.json")

    /** Manifests larger than this are never kept for conditional checks; they are just re-downloaded. */
    private const val MAX_CACHED_MANIFEST_BYTES = 256 * 1024

    private fun newInstallId(): String = java.util.UUID.randomUUID().toString()

    private fun entryClassAllowed(
        app: Context,
        cfg: Config,
        entryClass: String,
    ): Boolean = (cfg.allowedEntryPackages.ifEmpty { listOf(app.packageName) }).any { entryClass.startsWith(it) }

    /** Fetches [url] through the custom fetch if one is set, otherwise through the guarded https downloader. */
    private fun download(
        app: Context,
        cfg: Config,
        url: String,
        module: String?,
    ): ByteArray {
        cfg.fetch?.let { return it(url, cfg.connectTimeoutMs, cfg.readTimeoutMs) }
        checkTransport(cfg, url)
        val cb = cfg.onProgress
        return httpGet(
            url,
            cfg.connectTimeoutMs,
            cfg.readTimeoutMs,
            cfg.maxDownloadBytes,
            cfg.pinnedKeySha256,
            if (cb == null) null else { read, total -> cb(module, read, total) },
        )
    }

    /**
     * Fetches the manifest with conditional-GET support. A server that answers "not modified" costs
     * headers only; the cached copy is reused, and a failed module run still retries from that copy.
     */
    private fun fetchManifest(
        app: Context,
        cfg: Config,
    ): ByteArray {
        if (cfg.manifestFetch == null && cfg.fetch != null) {
            // The plain fetch hook predates ETag support; keep its exact old behavior.
            return cfg.fetch.invoke(cfg.endpoint, cfg.connectTimeoutMs, cfg.readTimeoutMs)
        }
        val st: State
        synchronized(stateLock) { st = state(app) }
        val resp =
            if (cfg.manifestFetch != null) {
                cfg.manifestFetch.invoke(cfg.endpoint, st.manifestEtag, cfg.connectTimeoutMs, cfg.readTimeoutMs)
            } else {
                checkTransport(cfg, cfg.endpoint)
                httpGetManifest(cfg, st.manifestEtag)
            }
        val body = resp.body
        if (body != null) {
            if (body.size <= MAX_CACHED_MANIFEST_BYTES) {
                synchronized(stateLock) {
                    val cur = state(app)
                    cur.manifestEtag = resp.etag
                    cur.manifestBody = String(body, Charsets.UTF_8)
                    save(app, cur)
                }
            }
            return body
        }
        return st.manifestBody?.toByteArray(Charsets.UTF_8)
            ?: throw com.morpho.core.error.MorphoUpdateException(
                com.morpho.core.error.MorphoException.Code.UPDATE_HTTP,
                "Server answered not modified but there is no cached manifest",
                null,
                com.morpho.core.error.ErrorContext(url = cfg.endpoint, expected = "a manifest body on the first check", actual = "not modified"),
            )
    }

    /** Manifest GET that sends If-None-Match and reports 304 as a null body with the ETag seen. */
    private fun httpGetManifest(
        cfg: Config,
        etag: String?,
    ): ManifestResponse {
        val c = URL(cfg.endpoint).openConnection() as HttpURLConnection
        c.connectTimeout = cfg.connectTimeoutMs
        c.readTimeout = cfg.readTimeoutMs
        c.instanceFollowRedirects = false
        if (etag != null) c.setRequestProperty("If-None-Match", etag)
        try {
            if (c is javax.net.ssl.HttpsURLConnection && cfg.pinnedKeySha256.isNotEmpty() && !matchesPin(c.serverCertificates.toList(), cfg.pinnedKeySha256)) {
                throw com.morpho.core.error.MorphoUpdateException(com.morpho.core.error.MorphoException.Code.UPDATE_POLICY, "Server certificate does not match the pinned key", null, com.morpho.core.error.ErrorContext(url = cfg.endpoint, expected = "a pinned key", actual = "unpinned certificate"))
            }
            val code = c.responseCode
            if (code == HttpURLConnection.HTTP_NOT_MODIFIED) {
                return ManifestResponse(null, c.getHeaderField("ETag") ?: etag)
            }
            if (code !in 200..299) throw com.morpho.core.error.MorphoUpdateException(com.morpho.core.error.MorphoException.Code.UPDATE_HTTP, "Server answered with an error status", null, com.morpho.core.error.ErrorContext(url = cfg.endpoint, expected = "HTTP 200..299", actual = "HTTP $code"))
            val cb = cfg.onProgress
            val body = streamBody(c, cfg.endpoint, cfg.maxDownloadBytes, if (cb == null) null else { read, total -> cb(null, read, total) })
            return ManifestResponse(body, c.getHeaderField("ETag"))
        } finally {
            c.disconnect()
        }
    }

    /** Throws a MorphoUpdateException (UPDATE_POLICY) when [url] breaks the https or host rules. */
    public fun checkTransport(
        cfg: Config,
        url: String,
    ) {
        val uri = java.net.URI(url)
        if (uri.scheme != "https" && !(cfg.allowInsecureHttp && uri.scheme == "http")) {
            throw com.morpho.core.error.MorphoUpdateException(com.morpho.core.error.MorphoException.Code.UPDATE_POLICY, "Only https URLs are allowed", null, com.morpho.core.error.ErrorContext(url = url, expected = "https", actual = uri.scheme ?: "none"))
        }
        val allowed = cfg.allowedHosts.ifEmpty { setOf(java.net.URI(cfg.endpoint).host ?: "") }
        if (uri.host == null || allowed.none { it.equals(uri.host, ignoreCase = true) }) {
            throw com.morpho.core.error.MorphoUpdateException(com.morpho.core.error.MorphoException.Code.UPDATE_POLICY, "Host is not allowed", null, com.morpho.core.error.ErrorContext(url = url, expected = allowed.joinToString(", "), actual = uri.host ?: "none", hint = "Add the host to Config.allowedHosts if you serve updates from it."))
        }
    }

    /** True when any certificate's public key hashes to one of [pins] (base64 or lowercase hex SHA-256). */
    public fun matchesPin(
        certs: List<java.security.cert.Certificate>,
        pins: Set<String>,
    ): Boolean {
        if (pins.isEmpty()) return true
        val wanted = pins.map { it.trim().lowercase() }.toSet()
        return certs.any { c ->
            val d = MessageDigest.getInstance("SHA-256").digest(c.publicKey.encoded)
            val hex = com.morpho.core.util.Hashes.hex(d)
            val b64 = java.util.Base64.getEncoder().encodeToString(d).lowercase()
            hex in wanted || b64 in wanted
        }
    }

    private fun httpGet(
        url: String,
        connectTimeoutMs: Int,
        readTimeoutMs: Int,
        maxBytes: Long,
        pins: Set<String>,
        progress: ((read: Long, total: Long) -> Unit)? = null,
    ): ByteArray {
        val c = URL(url).openConnection() as HttpURLConnection
        c.connectTimeout = connectTimeoutMs
        c.readTimeout = readTimeoutMs
        // A redirect could leave the allowed hosts, so it is never followed.
        c.instanceFollowRedirects = false
        try {
            val code = c.responseCode
            if (c is javax.net.ssl.HttpsURLConnection && pins.isNotEmpty() && !matchesPin(c.serverCertificates.toList(), pins)) {
                throw com.morpho.core.error.MorphoUpdateException(com.morpho.core.error.MorphoException.Code.UPDATE_POLICY, "Server certificate does not match the pinned key", null, com.morpho.core.error.ErrorContext(url = url, expected = "a pinned key", actual = "unpinned certificate"))
            }
            if (code !in 200..299) throw com.morpho.core.error.MorphoUpdateException(com.morpho.core.error.MorphoException.Code.UPDATE_HTTP, "Server answered with an error status", null, com.morpho.core.error.ErrorContext(url = url, expected = "HTTP 200..299", actual = "HTTP $code"))
            return streamBody(c, url, maxBytes, progress)
        } finally {
            c.disconnect()
        }
    }

    /** Reads a response body, enforcing the size cap from the header and again while streaming. */
    private fun streamBody(
        c: HttpURLConnection,
        url: String,
        maxBytes: Long,
        progress: ((read: Long, total: Long) -> Unit)?,
    ): ByteArray {
        if (c.contentLengthLong > maxBytes) {
            throw com.morpho.core.error.MorphoUpdateException(com.morpho.core.error.MorphoException.Code.UPDATE_POLICY, "Download is larger than allowed", null, com.morpho.core.error.ErrorContext(url = url, expected = "at most $maxBytes bytes", actual = "${c.contentLengthLong} bytes"))
        }
        return c.inputStream.use { ins ->
            val total = c.contentLengthLong
            val out = java.io.ByteArrayOutputStream()
            val buf = ByteArray(16 * 1024)
            while (true) {
                val n = ins.read(buf)
                if (n < 0) break
                if (out.size() + n > maxBytes) {
                    throw com.morpho.core.error.MorphoUpdateException(com.morpho.core.error.MorphoException.Code.UPDATE_POLICY, "Download is larger than allowed", null, com.morpho.core.error.ErrorContext(url = url, expected = "at most $maxBytes bytes", actual = "more than $maxBytes bytes"))
                }
                out.write(buf, 0, n)
                progress?.invoke(out.size().toLong(), total)
            }
            out.toByteArray()
        }
    }
}
