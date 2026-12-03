# Morpho UI Framework — API Reference

Package root: `com.morpho`. The library module is `:app`. Everything listed here exists in current main; the source of truth for layout `type` and attribute names is `docs/morpho-layout.schema.json`, which a unit test keeps in step with the code.

## Core API

### `Morpho` (com.morpho.api.Morpho)
Static facade over the default `MorphoEngine`. Main entry points:

| Method | Description |
|--------|-------------|
| `initialize(context)` | One-time setup |
| `inflateAsync(container, stream, cacheKey, onError, onComplete)` | Async inflate; format auto-detected (JSON, MorphoML, Android XML, MRPH) |
| `inflateAsync(container, stream, cacheKey, viewModel, onError, onComplete)` | Same, with a `MorphoViewModel` wired to `@{}` bindings |
| `inflateSync(container, stream, cacheKey): Result<View>` | Blocking inflate |
| `inflateWithBindings(container, stream, cacheKey, viewModel): Result<View>` | Blocking inflate with bindings |
| `inflate(context, blueprint)` | Build a view from an already-compiled `ViewBlueprint` (list items) |
| `parseBlueprint(bytes / stream / json): Result<ViewBlueprint>` | Parse and compile without inflating |
| `prefetch(context, stream, cacheKey)` / `prefetchAll(...)` | Warm the blueprint cache |
| `setViewModel(cacheKey, viewModel)` / `rebind(cacheKey)` | Attach or re-run bindings on an already-inflated layout |
| `setBindingVariable(cacheKey, name, value)` | Set one binding variable |
| `getBinder(cacheKey)` / `getCachedBlueprint(key)` / `getPackedAttrs(cacheKey)` | Inspect cached state |
| `setFallbackEnabled(enabled)` / `clearCache()` / `setResourceLookup(lookup)` | Runtime configuration |

### `MorphoEngine`
The engine behind `Morpho`. Construct your own (`dispatchers`, `parser`, `compiler`) for tests or when you want no global state. Throws/carries `InflateException`.

### `MorphoDispatchers`
Pluggable dispatchers so all threading (including parsing) is test-controlled.

## State and binding

### `MorphoViewModel` (core.vm)
A `ViewModel` that plugs into the binding engine. `setValue(name, value)` / `getValue(name)` drive `@{}` bindings live: a write pushes to every bound view on screen. `setLoading(Boolean)` / `setError(String?)` maintain the exposed `StateFlow<MorphoUiState>` (`isLoading`, `error`). Two-way `@={}` bindings write edits back. `MorphoViewModelStore` owns ViewModels for hosts that are not ViewModelStores.

### `ViewDataBinder` (core.bind)
Applies `@{}` / `@={}` binding expressions to views and re-applies them when the bound `ObservableBindable` changes. `BindingExpression` is the parser/evaluator for the expression language.

## Controlling views

### `MorphoView` (control)
Programmatic control over an inflated tree:

| Method | Description |
|--------|-------------|
| `find(root, id)` / `findAs<T>(root, id)` | Find a view by its layout `id` |
| `findByTag(root, tag)` / `findAsByTag<T>(root, tag)` / `findAllByTag(root, tag)` | Find by the `tag` attribute |
| `findAllOfType(root, type)` | All views of a layout type, e.g. `"Button"` |
| `set(view, name, value)` / `get(view, name)` | Set/get any attribute with the same handling as a layout |
| `onClick(root, id, action)` / `onTextChanged(root, id, action)` | Attach listeners by id |
| `onRefresh(root, id, action)` / `setRefreshing(root, id, refreshing)` | SwipeRefreshLayout control |

## Events

### `ActionRegistry` / `ActionHandler` / `MorphoEvent` (core.events)
Layouts declare interactions (`interaction` in JSON, `onClick=action:target` in MorphoML). Register named handlers with `ActionRegistry.register("name", handler)`. The `handle(context, view, binding, event)` overload receives a `MorphoEvent` with the event `type`, the new `value` (text, checked state, progress, key code, position), pointer `x`/`y`/`action`, and the raw `motionEvent`/`keyEvent` for the duration of the call.

Supported events: `onClick`, `onLongClick`, `onDoubleClick`, `onContextClick`, `onTouch`, `onKey`, `onFocusChange`, `onFocusGained`, `onBlur`, `onTextChanged`, `onCheckedChanged`, `onProgressChanged`, `onItemSelected`, `onEditorAction`, `onScrollChanged`, `onDrag`, `onHover`, `onGenericMotion`, `onAttach`, `onDetach`, `onLayoutChange`, `onRefresh`, `onCloseIconClick` (a Material Chip's close icon).

`InteractionController` (core.interaction) installs and scrubs listeners; it stores listener refs so pooled views reset cleanly.

## View system

### `ViewAdapter<T>` / `ViewFactoryRegistry` (view.adapter, core.view)
`ViewAdapter` creates a view and applies attributes (`createView`, `applyAttributes`, `applyAttribute`, `reset`). `ViewFactoryRegistry.register("MyView", adapter)` adds custom types. `BuiltinAdapters.registerAll` registers the 70+ built-in types, including RecyclerView, ViewPager2, the Material widgets, FlexboxLayout, SwipeRefreshLayout, CalendarView, SearchView, AutoCompleteTextView and VideoView.

### `CustomViewRegistry` (view.custom)
Registry for app-provided custom views.

### Attributes (core.render)
`Attr` (`MorphoAttributes`) assigns stable integer ids to attribute names and events (`Attr.ON_CLICK` … `Attr.ON_REFRESH`) and registers custom names at runtime. `DirectAttributeSetters` applies the hot attributes without reflection. `MorphoTheme` resolves theme tokens; `MorphoResources` / `ResourceLookup` and `ResourcesBridge` resolve strings, colors and dimensions.

### Resources (core.resource, core.render)
`MorphoResources.register(ResourceTable.parse(chunks))` installs a resource id table (parsed from an R.txt-style dump) so `@color/x`, `@drawable/x`, `@string/x`, `@dimen/x`, `@layout/x` and `?attr/x` resolve by map read. `MorphoResources.strict = true` makes an unknown name resolve to 0 instead of falling back to `Resources.getIdentifier`. `MorphoResources.resetLookup()` restores the default. `ResourceLookup` is the pluggable interface, `ResourcesBridge` adapts a `Resources`-style bridge to it, and `ResourceTable` / `AndroidResourceIds` hold the parsed tables. The Compose renderer resolves through the same path.

## Parsing and compilation

### `LayoutParser` implementations (core.parser)
`MoshiStreamingParser` (JSON), `MorphoMlParser`/`MorphoMlWriter` (MorphoML), `AndroidXmlImporter` (tooling, Android XML; `import` refuses a document instead of converting part of it, `verify` returns the problems with their lines, and `import(xml, typed = true)` reads typed XML that carries the MorphoML markers), `MorphoBinaryParser` (MRPH binary via `MorphoBinary`). All produce a `LayoutNode` tree that `BlueprintCompiler` turns into a `ViewBlueprint`. `PackedAttributeArray` / `TypedAttributeArray` store attributes without boxing. `JsonLayoutScanner` and `MorphoBufferReader` are the low-level scanners.

## Inflation internals (core.inflate)

`LayoutSources` opens a precompiled `<name>.mrph` before the text layout and falls back to text when the binary is missing or corrupt; the Gradle plugin produces those files at build time (see README). `LayoutBinaryCache` keeps a layout that arrived as text as MRPH keyed by the SHA-256 of its bytes, in memory always and on disk after `install(context, maxBytes)` under the app cache, capped and evicted oldest first. `LayoutInflationService` and `ViewInflator` build views from blueprints; `RenderNodeFastPath` skips generic work for common shapes; `ViewPatcher` and `BlueprintDiffer` apply incremental blueprint changes; `LayoutParamsFactory` and `MorphoTags` handle LayoutParams and view tags. `MorphoViewStub` (core.inflation) supports deferred inflation.

## View pooling (core.pool)

`ViewPool` recycles views per type with LRU eviction and metrics; `ThreadLocalBuffers` keeps hot paths allocation-free; `MemoryPressureManager` shrinks pools under trim callbacks.

## State persistence (core.state)

`StateManager` tracks view state across re-inflation; `ViewState` / `ViewStateRegistry` store per-view state; `StateSyncEngine` re-applies it; `BinaryStatePersistence` serializes it. `PersistenceMode` (core.lifecycle) selects the policy per layout node.

## Compose (compose)

| API | Description |
|-----|-------------|
| `MorphoLayout(state, loading, failed)` / `MorphoLayout(json, ...)` | Host an inflated View tree in Compose, stateless or with a remembered state |
| `MorphoLayout(json, viewModel, ...)` | Same, bound to a `MorphoViewModel` |
| `rememberMorphoLayoutState(json)` | Hoistable layout state |
| `MorphoNative(json, modifier, lists, onAction)` | Native Compose renderer: draws real composables for the framework, AppCompat and Material types (Column, Row, Box, Scroll, LazyColumn/LazyRow, Text, Button, TextField, CheckBox, Switch, Slider, Spacer, Image, Card, Chip, ChipGroup, TabLayout, TextInputLayout, CircularProgressIndicator, ViewPager, WebView, ConstraintLayout, CoordinatorLayout and more). `NativeMapper` maps the layout tree to `NativeSpec`. Parser and mapper come from `LocalNativeLayoutParser` / `LocalNativeSpecMapper`; list data comes from the `lists` parameter (default `LocalMorphoLists`) |
| `MorphoShimmerPlaceholder` | Opt-in animated placeholder, for example as the `placeholder` of `MorphoComposableLazy` |

`MorphoComposeView` wraps Compose content inside a Morpho-inflated tree (`ComposeView` layout type).

## Lists

### `MorphoListAdapter<T>` (list)
RecyclerView adapter with background DiffUtil, view types, headers/footers, item click and load-more. Item views are built from a layout blueprint with `Morpho.inflate(context, blueprint)`.

## Navigation

### `MorphoNavigation` (navigation)
`install(allowedRoutes, navigator)` adds the `navigate` and `back` actions with a route allow-list; `MorphoNavigator` is the host callback.

## Server-driven UI (sdui)

`SduiEngine(context, baseUrl)` fetches layouts over `LayoutHttpClient` (pluggable) with ETag caching, retry and request dedup, cached on disk by `DiskLayoutCache`. Failures surface as `SduiException`.

## Patches and deltas (core.patch)

| API | Description |
|-----|-------------|
| `LayoutDiff.diff(old, new, alwaysIncludeFull)` | Small `LayoutPatch` between two layout texts |
| `LayoutPatcher.apply(current, patch)` / `sha256(text)` | `PatchResult.Applied` or `Rejected(Reason)`; a rejected patch changes nothing |
| `ByteDelta.diff(old, new)` / `apply(old, patch)` | Small update file for a module jar or layout; throws `PatchException` on a wrong base or a corrupt patch |
| `ModuleManager.applyPatch(context, name, patch, version, entryClass, sha256)` | Updates a loaded module from a patch against its stored copy; the pinned hash of the full result still decides |
| `UpdateBackoff` | Retry spacing with Retry-After support |

Layout patches and module deltas are separate. A delta is only bytes: check the hash or signature before loading.

## Command line (tooling)

`MorphoCli` (pure JVM): `import-xml`, `to-binary`, `to-text`, `delta`, `apply-delta`, `sha256`, `init`. Build with `gradle :morpho-core:cliJar`.

## Runtime modules (runtime)

`MorphoModules.load` (pinned SHA-256) and `loadSigned` (signature checked by a `ModuleVerifier`) load code at runtime through `MorphoModule` / `ModuleScope`, hash-checked, with replace and rollback and a `ModuleListener` for lifecycle callbacks. See `docs/RUNTIME_MODULES.md`.

### Hot updates (morpho-update)

`MorphoUpdate` is the managed flow on top of the loader: it checks a manifest endpoint and applies what it finds. Executable code updates are for apps distributed outside Google Play; the full guide and the Play boundary are `docs/HOT_UPDATE.md`, the threat model `docs/SECURITY.md`.

```kotlin
MorphoUpdate.configure(MorphoUpdate.Config(endpoint = "https://updates.example.com/manifest.json", publicKey = key))
MorphoUpdate.checkAsync(context) { report -> /* report.status, report.modules, report.layoutPatches, report.totalBytes */ }
```

| API | Description |
|-----|-------------|
| `Config(endpoint, channel, publicKey, …)` | Endpoint and trust options. Signatures required by default (`allowUnsigned` opts out), https only (`allowInsecureHttp` opts out), plus `allowedHosts`, `pinnedKeySha256`, `allowedEntryPackages`, `maxDownloadBytes` |
| `checkNow(context)` / `checkAsync(context, callback)` | Blocking / background check. The `UpdateReport` carries a `Status` (`APPLIED`, `UP_TO_DATE`, `NOTHING_NEW`, `WRONG_CHANNEL`, `APP_VERSION_NOT_TARGETED`, `NOT_IN_ROLLOUT`, `CHECK_FAILED`, `SIGNATURE_INVALID`, `POLICY_VIOLATION`, `MODULE_FAILED`, `RETRACTED`, `METERED_DEFERRED`) and per-module `ModuleReport`s with bytes and millis |
| `rollback(context, name)` | Puts a module back to its previous version; the stored signature is re-verified before anything loads |
| `enforceHealth(context)` / `confirmHealthy(context)` | Crash-loop protection: an update the app never confirmed healthy rolls back after `maxUnconfirmedLaunches` starts |
| `installed(context)` / `metrics(context)` | Installed modules and versions; accumulated per-module apply count, timing and downloaded bytes |
| `lastReport()` | The most recent `UpdateReport` |
| `restoreLayoutPatches(context)` / `clearLayoutPatch(context, layout)` | Re-register persisted view patches at app start / drop one. Manifest `layoutPatches` set, replace or remove views in a shipped layout (target `id:<id>`, `#<id>`, child path or `root`), covering both the XML and Compose render paths; ops arrive inline as JSON or by `url` as an MVP binary payload (`ViewPatchBinary`), hashed and signed like modules in both forms. A `"clear": true` entry retracts a patch from the server. A layout is found by cache key, include name, or its document name (JSON `"name"`, MorphoML `@name`, XML `morpho:name` on the root). Persisted files are re-verified at restore (name, canonical ops hash, a per-install HMAC seal (a local tamper check, not a signature) that catches edits even without `publicKey`, and signature when `publicKey` is set); anything that fails is dropped |

`Config` knobs: `maxConcurrentDownloads` (parallel module downloads), `manifestFetch` (ETag conditional checks over your own transport), `requireUnmetered` and `meteredCheck` (Wi-Fi-only policy), `onProgress` (download progress). Manifest features: channels, app-version targeting, rollout percent, full-file or single-patch modules, patch chains (`patches` hops with a full-file `url` fallback), server-driven retraction (`"retract": true`), and `layoutPatches` view edits (ops `set`/`replace`/`remove`; see `docs/HOT_UPDATE.md` and `docs/morpho-update-manifest.schema.json`). Runtime side: `com.morpho.core.inflate.ViewPatches` (registry) and `com.morpho.core.patch.ViewPatcher`/`ViewOp` (pure tree applier).

## Integration

| Class | Description |
|-------|-------------|
| `MorphoActivity` | Base activity; override `getLayoutSource()` / `getCacheKey()` |
| `MorphoDelegate` | Lifecycle-aware delegate for any host |
| `MorphoComposable` (integration) | Compose functions embedding Morpho layouts, incl. `MorphoComposableLazy` |

## Dev tools

`HotReload` (devtools, debuggable apps only) polls a layout URL and re-delivers changed JSON without a rebuild. `MorphoLinter` (tooling) validates layouts ahead of time: `lint(text)` for JSON and MorphoML, `lint(bytes)` for an MRPH binary, so duplicate ids and id-hash collisions fail with a clear error in every format. `MorphoProfiler` (core.benchmark) records frame timing, allocations and slow operations; the ViewBlueprint attribute benchmark lives in the test sources.

## Generated code

`MorphoInitializer` (core.init) runs generated hooks; `GeneratedCodeHooks` is the contract the KSP processor implements. The `:ksp-processor` module generates view adapters from `@MorphoAttr` annotations at compile time, wired into app builds by the `morpho-gradle-plugin` included build.
