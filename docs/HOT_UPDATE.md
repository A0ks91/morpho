# Hot updates

Hot updates live in their own optional module. Add `implementation("com.github.A0ks91.morpho:morpho-update")` only if your app wants them; apps without it carry none of this code, and so cannot receive executable updates at all. The package is still `com.morpho.runtime`, so imports do not change. Patching itself (`ByteDelta`) stays in `morpho-core`, because layout patches and the CLI use it too.

`MorphoUpdate` is Morpho's self-contained update client. It checks your server for a manifest, downloads what changed, verifies it, applies it atomically, and can roll back, all without an app update. It covers the four ways a module can change:

1. **Change code inside a class or file.** Ship a small binary patch (`patchUrl`, [ByteDelta](../morpho-core/src/main/java/com/morpho/core/patch/ByteDelta.kt) format) against the version the device is running. Only the patch crosses the network.
2. **Replace a class.** Ship a new module file (`url`) whose entry class registers the replacement in its `install`. The old module is swapped atomically and its registrations are disposed.
3. **Add a class.** Add a module (or a new class inside one) that registers new adapters, actions or services. Nothing else on the device changes.
4. **Rewrite a class entirely.** Same mechanism as replacing: a new module file with the rewritten class. Version numbers make the ordering explicit.

On top of that: signature verification, rollback to the previous version, version targeting, staged rollout by channel and percentage, automatic checks against your endpoint, fallback to bundled code, and patch size reporting.

## Google Play boundary

Read this before shipping. Google Play policy bars apps distributed through Play (and SDKs inside them) from downloading executable code (dex, jars, native libraries) from non-Play sources: [Interpretive Code Loader policy](https://support.google.com/googleplay/android-developer/answer/16559646) and [Android's dynamic code loading guidance](https://developer.android.com/privacy-and-security/risks/dynamic-code-loading). Signing a module proves integrity; it is **not** an exception to that policy.

So:

- **Executable hot updates (`MorphoUpdate`) are for apps distributed outside Google Play**: enterprise distribution, direct downloads, alternative stores that allow it.
- **Data-only updates are fine on Play.** Layout, text, color and config changes travel as data through `LayoutSources` and the layout patch formats, and the running code never changes. Play-distributed apps should use that path for over-the-air UI updates, and Play's own delivery for executable changes.
- Nothing here runs on its own. Updates only happen where the host app explicitly calls `MorphoUpdate.configure(...)` and `checkNow`/`checkAsync`, so turning executable updates on is a visible decision in your code, not a silent default.

## Quickstart

Serve a manifest JSON at your endpoint (format below), then:

```kotlin
MorphoUpdate.configure(
    MorphoUpdate.Config(
        endpoint = "https://updates.example.com/manifest.json",
        channel = "stable",
        publicKey = myPublicKey, // null skips signature checks; see "Signing"
    ),
)

// Somewhere on a background path; checkAsync does the threading for you:
MorphoUpdate.checkAsync(context) { report ->
    when (report.status) {
        MorphoUpdate.Status.APPLIED -> Log.i("update", "applied ${report.totalBytes} bytes")
        MorphoUpdate.Status.UP_TO_DATE, MorphoUpdate.Status.NOTHING_NEW -> Unit
        else -> Log.w("update", "${report.status}: ${report.message}")
    }
}
```

`checkNow(context)` is the blocking version for your own background scheduler (WorkManager, a coroutine, `UpdateBackoff` from `morpho-core.patch` for retry spacing).

## Manifest format

`docs/morpho-update-manifest.schema.json` is a JSON Schema for this format; `UpdateManifestSchemaTest` keeps its field names in step with the parser.

```json
{
  "version": 7,
  "channel": "stable",
  "minAppVersion": 120,
  "maxAppVersion": 140,
  "rollout": 25,
  "modules": [
    {
      "name": "pricing",
      "version": 3,
      "entryClass": "com.example.pricing.PricingModule",
      "sha256": "<64 hex of the file bytes>",
      "url": "https://updates.example.com/pricing-3.jar",
      "signature": "<base64>",
      "baseId": "com.example.app:142:2.4.0"
    },
    {
      "name": "greeter",
      "version": 2,
      "entryClass": "com.example.greeter.GreeterModule",
      "sha256": "<64 hex of the patched result>",
      "patchUrl": "https://updates.example.com/greeter-1to2.mpd",
      "signature": "<base64 over the RESULT hash>"
    }
  ]
}
```

- `version` is a strictly increasing manifest number. A manifest at or below the last applied one is ignored (`UP_TO_DATE`), so replays are harmless.
- `channel` must match the configured channel or the whole manifest is skipped (`WRONG_CHANNEL`). Use `"beta"` for your staged channel.
- `minAppVersion`/`maxAppVersion` (optional, app `versionCode`) gate which app builds a manifest targets (`APP_VERSION_NOT_TARGETED`).
- `rollout` (optional, 0-100) is a stable percentage: each device hashes its persisted install id with the manifest version into a bucket, so the same device stays in (or out) as you raise the percentage, and no device sees partial dice rolls (`NOT_IN_ROLLOUT`).
- Each module names `url` (full file), `patchUrl` (one ByteDelta patch against the stored copy of the running version) or `patches` (base-versioned hops, see "Patch chains"; `url` may sit beside them as the fallback). `sha256` is always the hash of the bytes that get loaded: the file for `url`, the patched result for `patchUrl`/`patches`.
- `baseId` (optional) is the app build the module was compiled against, recorded from `MorphoUpdate.baseId(context)` at build time: package name, version code and version name. A module whose `baseId` is not this build's is skipped before anything is downloaded, because a module compiled against another base build may call classes or resources this one does not have. The module is reported per module, and when every module in a manifest is skipped this way the run ends `Status.BASE_MISMATCH`. Bump the version code or name whenever the classes a module compiles against change, or leave `baseId` out and accept that the module is offered to every build.

## View patches (change or remove existing views)

A manifest can also carry `layoutPatches`: view-level edits to layouts the app already ships, no new layout file and no code involved (Play-safe). Each entry names a layout by its update identity and a list of ops. A layout's update identity is the first of these that has a registered patch: the cache key you inflate with, its LayoutSources/include name, or the layout document's own name. Every format can carry one: the JSON document's top-level `"name"` (`{"name": "home", "root": {...}}`), the MorphoML `@name home` directive at the top of the file, or a `morpho:name="home"` attribute on the root element of an imported Android-XML layout (`http://schemas.android.com/apk/morpho`). A self-named layout is patched however it is inflated, cache key or not, in XML views and in Compose:

The ops can also arrive as an MVP (Morpho view-patch binary) payload instead of inline JSON: put `url` on the entry (instead of `ops`) and the device downloads `ViewPatchBinary` bytes. `sha256` then hashes the exact payload bytes, `signature` is unchanged (it covers `<layout>:<sha256>` either way), and a payload naming a different layout is refused. Build-side, `ViewPatchBinary.encode(layout, ops)` writes the payload; it is ~40% smaller than the canonical JSON and several times faster to write and to read (measured in `docs/BENCHMARKS.md`). Inline `ops` keeps working unchanged; the two forms can sit side by side in one manifest:

```json
"layoutPatches": [{
  "layout": "home",
  "url": "https://updates.example/home.mvp",
  "sha256": "<sha256 of the .mvp payload bytes>",
  "signature": "<base64>"
}]
```

A patch whose payload cannot be fetched, fails its hash, or names another layout fails the whole check, so the next check retries it. The same MVP bytes are what gets persisted, so an app start decodes binary straight into ops with no JSON parsing.

```json
"layoutPatches": [{
  "layout": "home",
  "ops": [
    {"op": "set", "target": "id:title", "attrs": {"text": "New headline", "oldKey": null}, "layoutParams": {"layout_height": "wrap_content"}},
    {"op": "replace", "target": "0/2", "view": {"type": "Button", "id": "cta", "attributes": {"text": "Try now"}}},
    {"op": "remove", "target": "#legacy_banner"}
  ],
  "sha256": "<sha256 of the canonical ops JSON>",
  "signature": "<base64>"
}, {
  "layout": "onboarding",
  "clear": true,
  "signature": "<base64>"
}]
```

- Targets: `"id:<viewId>"` (or `"#<viewId>"`), a child-index path like `"0/2/1"`, or `"root"`.
- `set` merges: keys it does not mention keep their values, a null value removes the key. `replace` swaps the whole view and its subtree, and the new view keeps what the op does not say: the old view's attributes survive on it (the op's own values win), an op view without an id keeps the old view's id, and layout params are inherited when the op carries none (like `<include>`); children never carry over. Whether a set or carried attribute is valid on the target view type is decided where attributes are applied: each renderer reads only the attributes its view type supports, so an unsupported one is never applied. `remove` drops the view; removing the root is refused.
- Ops apply in order, each seeing the previous result. An op whose target is missing is skipped and logged (`ViewOpReport` in `ViewPatcher`), it never breaks rendering.
- One patch covers both renderers: ops apply to the parsed tree, so the XML view path and the Compose paths (`MorphoNative(json, ..., layoutName = "home")`) render the same change.
- `sha256` covers the canonical ops JSON: object keys sorted, array order kept, no whitespace (`MorphoUpdate.canonicalJson` is the exact rule, public for your build tooling). It is always checked, signed or not. `signature` is required when `Config.publicKey` is set and covers `morpho-update-layoutpatch:v1:<layout>:<sha256>` (`SignatureModuleVerifier.signedLayoutPatchText`).
- Applied patches persist: `MorphoUpdate.restoreLayoutPatches(context)` re-registers them at app start (call it in `Application.onCreate` next to `configure`), and a newer manifest's patch for the same layout replaces the old one. `MorphoUpdate.clearLayoutPatch(context, layout)` removes one. Results come back per layout in `UpdateReport.layoutPatches`.
- A layout name that could escape the patch directory (empty, over 200 characters, or containing `/`, `\` or `..`) is refused: a manifest entry using one fails the whole check (`CHECK_FAILED`), and `clearLayoutPatch` throws instead of deleting anything.
- Persisted patches are verified again at restore, never trusted from disk. Each stored file is one binary envelope (`LayoutPatchStore`, `"MVP" 0x02`) carrying the layout name, the patch's source bytes exactly as they arrived (canonical ops JSON or the MVP payload), the manifest `sha256` of those bytes, a device `seal` and (when the app verifies) `signature`; at startup the name must match the file, the ops are re-canonicalized and their hash checked, the seal must verify, and the signature is verified when `Config.publicKey` is set. Anything that fails — a tampered file, an old-format file from before the full integrity data existed, a name that does not match — is dropped and logged, and the layout renders as shipped.
- The `seal` is an HMAC-SHA256 over `morpho-update-layout-patch-seal:v1:<layout>:<sha256>` under a key created per install: an AndroidKeyStore key when the device offers one (non-exportable, but Android Keystore does not guarantee hardware backing; that depends on the device and the key), otherwise a random key in the app's private files. Treat it as a local tamper check, not a signature: it rejects a hand-edited patch while the key stays protected, where a sha256 alone proves nothing because whoever edits the file can recompute it. A patch sealed by another install (backup transport, hand-placed files) fails the seal and is re-fetched by the next check. The publisher signature is the strong guarantee; the seal only fills the gap when the app does not verify signatures.
- Server-side rollback: an entry with `"clear": true` (and no `ops`) retracts the layout's stored patch, so the layout renders as shipped again — the view-patch counterpart of `"retract"` for modules. A clear carries no `sha256`; its signature covers `morpho-update-layoutpatch-clear:v1:<layout>` (`SignatureModuleVerifier.signedLayoutPatchClearText`), a different signed text from a patch, so a patch signature can never be replayed as a retraction. Entries apply in manifest order, so one manifest can clear a layout and re-patch it. The report's `LayoutPatchReport.cleared` marks them.
- MRPH note: a self-named layout encodes as binary version 4 (older runtimes reject it cleanly); layouts without a `name` keep versions 2 and 3, so nothing already shipped changes.
- Speed: a patched layout is re-parsed and patched once per render load; blueprint caches are generation-stamped so a new patch takes effect on the next inflate, and precompiled blueprints are skipped while a patch targets them. Patching a tree costs microseconds next to parsing it.

## Signing

Set `Config.publicKey` and every module entry must carry a valid signature or nothing downloads or applies (`SIGNATURE_INVALID`). The signed text for a manifest entry is `morpho-update-entry:v2:<name>:<version>:<entryClass>:<sha256>` (`SignatureModuleVerifier.signedEntryText`), where the hash is the load hash described above. Because version and entry class are signed too, a tampered manifest cannot swap them under a valid name and hash. (`MorphoModules.loadSigned`, which loads a file you already hold, still signs `morpho-module:<name>:<sha256>`.) Default algorithm is `SHA256withRSA`. Build-side:

```kotlin
val sha = sha256Hex(moduleBytes) // for patchUrl: sha256 of the patched result
val sig = Signature.getInstance("SHA256withRSA").apply {
    initSign(privateKey)
    update(SignatureModuleVerifier.signedEntryText("pricing", 3, "com.acme.PricingModule", sha))
}.sign()
// base64(sig) goes into the manifest
```

## Crash-loop protection

A bad update that crashes the app at startup can never get a chance to be retracted by a later check, because the check never runs. Two calls close that hole:

```kotlin
class App : Application() {
    override fun onCreate() {
        super.onCreate()
        MorphoUpdate.configure(...)
        MorphoUpdate.recordCrashes(this) // keeps the cause of a crash, not just the launch count
        val rolledBack = MorphoUpdate.enforceHealth(this) // rolls a crashing update back
        ...
        // Once the app has proven stable (first frame, your own smoke check):
        MorphoUpdate.confirmHealthy(this)
    }
}
```

Every successful update marks its modules "unconfirmed". `enforceHealth` counts launches that happen while unconfirmed modules exist; at `Config.maxUnconfirmedLaunches` (default 2) it rolls all of them back through the same state-bound, signature-verified path as `rollback`, so the previous version comes back even when the new one never lets the app reach a check. `confirmHealthy` clears the mark, so an update the app survived is never touched. Nothing here phones home; both calls only read and write local state.

`recordCrashes` adds the cause. It installs an uncaught-exception handler that chains to the one already installed (the app's own, or the platform's), so the crash reaches it unchanged, and writes the throwable's class, message, thread and first stack frames into the state file together with the modules that were active and the manifest version. `crashRecord(context)` returns that record and `confirmHealthy` clears it, so the next launch can say what went wrong instead of only which modules were loaded. The handler never replaces the crash: if writing the record fails, the failure is logged and the crash continues. The idea of keeping the cause tied to the active update comes from Tencent Tinker; see [NOTICE](../NOTICE).

The ordering in this section follows [Tencent Tinker](https://github.com/Tencent/tinker) (BSD 3-Clause, Copyright (C) 2016 THL A29 Limited): prepare away from activation, write the record last, hold a lock on the version in use, refuse a hash mismatch, keep the cause of a crash. No Tinker source code is copied, and Morpho never forces dex optimization through private framework calls, never replaces the app class loader, never touches dexElements and never swaps the AssetManager. See [NOTICE](../NOTICE).

## Stage, then activate

A module can be downloaded and prepared without becoming active, so activation itself is cheap enough to run before the first screen inflates:

```kotlin
// Background thread, when the download completes:
val staged = MorphoUpdate.stage(this, "pricing", bytes, version = 3, entryClass = "com.example.pricing.PricingModule", sha256 = hash, hotClasses = listOf("com.example.pricing.PriceTable"))

// Application.onCreate, before any Activity inflates:
MorphoUpdate.configure(...)
MorphoUpdate.activateStaged(this)
```

`stage` checks the hash (and the signature, when `Config.publicKey` is set), writes the file into `files/morpho-update/staged/` named by its hash rather than by the module name, opens it, resolves and links the entry class and every hot class, and only then writes the staged record into `state.json`. Nothing is registered and no module code runs, so a module that cannot even load is refused while nothing is active. `activateStaged` reads each staged file, checks its hash again, loads it through the same path a downloaded module takes, and records the outcome in one state write made last: what loaded becomes current, is marked unconfirmed for `enforceHealth`, and leaves the staged list.

Both calls hold a file lock on `morpho-update/guard.lock`, so activation and cleanup cannot delete a version another process is using. A staged file whose bytes no longer match its hash is deleted instead of loaded. `staged(context)` lists what is waiting.

## The first frame is never the old one

An update that becomes active after the screen is on shows the base views first and the new ones afterwards, and a changed view shows its old form and then changes. To avoid that, activation happens before any Activity inflates, and it is bounded:

- `morpho-update` declares a `ContentProvider` (`MorphoActivationProvider`). The platform creates it before `Application.onCreate` and before any Activity, and its `onCreate` calls `MorphoUpdate.startup`. That is the same moment an androidx.startup initializer runs, without adding a dependency to the library.
- `startup` is a read of `state.json` plus a register, because `stage` already verified, opened and linked the module. Its cost is measured from process start, not from the moment it is called.
- The budget is `Config.activationBudgetMillis` (default 120 ms). When it is already spent, the process opens on the last known-good generation, logs the elapsed time and the budget, and keeps that generation for the rest of the process. The next process start picks the update up. There is no later swap.
- The decision is pinned per process: a second `startup` call returns the first outcome and never activates anything, so one screen cannot show two generations. `MorphoUpdate.activation()` returns the outcome, and `resetActivationForTests()` clears the pin for tests only.

Because the provider runs before `Application.onCreate`, `MorphoUpdate.configure` has not run yet. Register the config earlier, from `Application.attachBaseContext`:

```kotlin
class App : Application() {
    override fun attachBaseContext(base: Context) {
        super.attachBaseContext(base)
        MorphoUpdate.bootstrap { ctx -> MorphoUpdate.Config(endpoint = "https://updates.example.com/manifest.json", publicKey = key) }
    }
}
```

`startup` does nothing when no config is registered either way, so a library that is on the classpath but unused costs nothing.

What is measured and what is not: the decision time and the generation that drew are recorded on every start (`ActivationOutcome.decisionMillis`, `fromUpdate`, `timedOut`). Time to first display, time to usable content and which generation actually drew, across an update being ready, no update, and a spent budget, can only be measured on a device: Robolectric says nothing about first-frame timing, so no number is claimed here.

## Kill switch (retraction)

A bad release can be pulled back from the server: publish a manifest with a new `version` and a `retract` field, and no module downloads.

```json
{ "version": 8, "channel": "stable", "retract": true, "modules": [] }
```

- `"retract": true` rolls every installed module back to its previous version; `"retract": ["pricing"]` rolls back only the named modules.
- The rollback is the same state-bound path as `MorphoUpdate.rollback`: the stored previous version is re-verified against its recorded signature before anything loads, so a forged or tampered state file cannot aim a retraction at different code.
- Modules with no previous version on disk are reported per module (`"nothing to roll back to"`) and keep running; the run ends `Status.RETRACTED` and the manifest is recorded so it is not processed again.

## Rollback

```kotlin
MorphoUpdate.rollback(context, "pricing")
```

Each applied version records the previous one, and the previous file copy is kept. Rollback reloads the previous copy (downgrades allowed, hash still verified) and updates the record, so a second rollback walks further back when history exists. The bundled fallback is unchanged throughout: unload a module and everything it registered through its `ModuleScope` (adapters, actions, services) is removed, which puts the app back on whatever the app bundle provides.

## Patch chains (update any old version over the wire-cheap path)

A single `patchUrl` only helps devices on exactly the version the patch was made from. `patches` fixes that: one entry can carry several base-versioned patches, and each device downloads the hop made for the version it actually runs.

```json
{
  "name": "pricing",
  "version": 4,
  "entryClass": "com.example.pricing.PricingModule",
  "sha256": "<64 hex of the version-4 result bytes>",
  "url": "https://updates.example.com/pricing-4.jar",
  "patches": [
    { "from": 3, "patchUrl": "https://updates.example.com/pricing-3to4.mpd" },
    { "from": 1, "patchUrl": "https://updates.example.com/pricing-1to4.mpd" }
  ],
  "signature": "<base64 over the same v2 signed text>"
}
```

- The device picks the hop whose `from` equals its installed version and downloads only that patch; the result still has to hash to `sha256`, and the signature still covers the same `name/version/entryClass/sha256` text, so a hop can never change what the result must be.
- `url` is the fallback: when no hop matches the installed version, or the stored base is gone and the patch cannot apply, the full file is downloaded instead. An entry with patches but no `url` fails that module with a clear error when nothing matches.
- A hop is one ByteDelta patch from `from` to this entry's version, made with `ByteDelta.diff(oldBytes, newBytes)` exactly like a single `patchUrl`.

## Install metrics

`MorphoUpdate.metrics(context)` reports what updates have cost this install, accumulated locally over time: per module, how many updates loaded it (`applyCount`), how long the last load took (`lastApplyMillis`), how many bytes the last update downloaded (`lastApplyBytes`, the patch size for a patch update) and the all-time `totalApplyBytes`, plus grand totals. It reads only local state, so charting it in your own analytics is your choice; nothing is sent anywhere by Morpho.

## Wi-Fi-only updates

`Config.requireUnmetered = true` makes a check defer itself before any bytes move when the current network is metered: the run ends `Status.METERED_DEFERRED`, nothing downloads, nothing applies, and the next check on Wi-Fi picks up normally. "Metered" is ConnectivityManager's answer; `Config.meteredCheck` replaces it with your own policy (for example treating roaming as metered).

## Download progress

`Config.onProgress` reports `(module, bytesRead, totalBytes)` once per buffer read while the built-in downloader streams a module file (module name set) or the manifest (null). `totalBytes` is -1 when the server does not send a length. The callback runs on the download thread, so hop to your UI thread there if you need to. A custom `fetch`/`manifestFetch` never fires it — that transport reports progress its own way.

## Conditional checks (ETag)

Frequent checks cost almost nothing on the wire. The first manifest response's ETag is remembered; later checks send it as `If-None-Match`, and a server that answers `304 Not Modified` sends no body — Morpho reuses the cached manifest copy instead. A check that failed at the module stage also retries from that cached copy, so flaky networks don't re-download the manifest either. This works out of the box with the built-in downloader; with your own transport, use `Config.manifestFetch`, which receives the stored ETag and answers with `ManifestResponse(body, etag)` (null body = not modified). The older plain `Config.fetch` hook keeps its exact previous behavior and never sees ETags. Manifests over 256 KB are never cached, just re-downloaded.

## Parallel downloads

Module files download concurrently, `Config.maxConcurrentDownloads` at a time (default 4). Applying them still runs one module at a time in manifest order, so class loading stays deterministic and only the network wait overlaps. Set it to 1 for the old fully sequential behavior.

## Failure behavior

- Downloads and applies are per module; a failed module is reported in `UpdateReport.modules` with its error, and the run ends `MODULE_FAILED`.
- Nothing half-applies: module install is atomic with install-failure rollback in the loader.
- State (last applied manifest, per-module versions and rollback history) is only persisted when every module succeeded, so a partially failed check retries cleanly next time.
- A module whose stored copy no longer matches its pinned hash is replaced, not loaded.

## Patch size reporting

`UpdateReport.totalBytes` sums the bytes downloaded in the run, and each `ModuleReport.bytes` is per module, so for patch updates you see the patch size (not the full file size) and can log or chart what updates actually cost on the wire.

## Scheduling checks

`MorphoUpdate` does not schedule anything by itself. Call `checkAsync` from your own scheduler (WorkManager periodic work is the usual choice). `UpdateBackoff` in `morpho-core.patch` gives you persisted exponential spacing for retries after `CHECK_FAILED`.
