# Morpho

[![Kotlin](https://img.shields.io/badge/kotlin-2.4.21-blue.svg)]()
[![Android](https://img.shields.io/badge/android-API%2024%2B-green.svg)]()
[![License](https://img.shields.io/badge/license-Apache%202.0-blue.svg)]()

Morpho inflates native Android UI at runtime from JSON, MorphoML, Android XML or MRPH binary. No recompile, works on API 24 and up.

## Install

Current version: `v0.1.0` (experimental). JitPack serves it from the git tag `v0.1.0`. Nothing is on Maven Central.

Add the JitPack repository, then one dependency brings everything (all modules, View and Compose paths):

```kotlin
// settings.gradle.kts
dependencyResolutionManagement {
    repositories {
        google()
        mavenCentral()
        maven("https://jitpack.io")
    }
}

// app/build.gradle.kts
dependencies { implementation("com.github.A0ks91.morpho:morpho:v0.1.0") }
```

Or pick modules and align them with the bom:

```kotlin
// build.gradle.kts (Kotlin DSL)
dependencies {
    implementation(platform("com.github.A0ks91.morpho:morpho-bom:v0.1.0"))
    implementation("com.github.A0ks91.morpho:morpho-core")
    implementation("com.github.A0ks91.morpho:morpho-xml")
    implementation("com.github.A0ks91.morpho:morpho-compose")
    implementation("com.github.A0ks91.morpho:morpho-appcompat")
    implementation("com.github.A0ks91.morpho:morpho-material")
    implementation("com.github.A0ks91.morpho:morpho-extras")
    implementation("com.github.A0ks91.morpho:morpho-update") // optional: hot updates
}
```

```groovy
// build.gradle (Groovy DSL)
dependencies {
    implementation platform('com.github.A0ks91.morpho:morpho-bom:v0.1.0')
    implementation 'com.github.A0ks91.morpho:morpho-core'
    implementation 'com.github.A0ks91.morpho:morpho-xml'
    implementation 'com.github.A0ks91.morpho:morpho-compose'
    implementation 'com.github.A0ks91.morpho:morpho-appcompat'
    implementation 'com.github.A0ks91.morpho:morpho-material'
    implementation 'com.github.A0ks91.morpho:morpho-extras'
    implementation 'com.github.A0ks91.morpho:morpho-update' // optional: hot updates
}
```

Without the bom, give each line its version: `implementation("com.github.A0ks91.morpho:morpho-material:v0.1.0")`. The umbrella in Groovy: `implementation 'com.github.A0ks91.morpho:morpho:v0.1.0'`. You only need the modules you use; `morpho-xml` and `morpho-compose` bring `morpho-core` with them.

Every module is built and published by the JitPack route (`jitpack.yml` runs `publishToMavenLocal` for all of them, and for the Gradle plugin, which is a separate build). Coordinates, all `com.github.A0ks91.morpho:<artifact>:v0.1.0`:

| Artifact | What it is |
| --- | --- |
| `morpho` | Umbrella: depends on every module below |
| `morpho-bom` | Version alignment (use with `platform(...)`) |
| `morpho-core` | Parsers, MorphoML, MRPH binary, compiler, differ, themes, linter, SDUI. No Android UI dependency on other Morpho modules |
| `morpho-xml` | View path: inflate Views, Android XML import, custom views registry |
| `morpho-compose` | Compose path |
| `morpho-appcompat` | AppCompat views and attributes (SwitchCompat, LinearLayoutCompat and internals) |
| `morpho-material` | Material3 views and attributes (Carousel, date/time/bottom sheet actions and more) |
| `morpho-extras` | Flexbox, SwipeRefreshLayout, ConstraintLayout, CoordinatorLayout, DrawerLayout, ViewPager2 and their layout params |
| `morpho-update` | Optional. Hot updates: `MorphoUpdate`, `MorphoModules`, `ModuleManager`, module signing. Add it only if your app wants runtime code or patch updates |
| `morpho-ksp-processor` | KSP processor: generates view adapters and precompiled blueprints from `@MorphoAttr` and your layouts (use with `ksp(...)`) |
| `morpho-gradle-plugin` | Gradle plugin `io.github.A0ks91.morpho`: builds the resource table from `res/values` |

KSP processor and Gradle plugin (only if you use them):

```kotlin
// app/build.gradle.kts
plugins {
    id("com.google.devtools.ksp")
    id("io.github.A0ks91.morpho") version "0.1.0"
}
dependencies { ksp("com.github.A0ks91.morpho:morpho-ksp-processor:v0.1.0") }
```

```groovy
// build.gradle (Groovy DSL)
dependencies { ksp 'com.github.A0ks91.morpho:morpho-ksp-processor:v0.1.0' }
```

The plugin is build-time only: it generates the Morpho resource table from `res/values` while the build runs and adds nothing at runtime. The `plugins { id("io.github.A0ks91.morpho") version "..." }` form above resolves from the Gradle Plugin Portal once the first Portal release is published. Until then, apply the same plugin from JitPack by mapping the plugin id in settings:

```kotlin
// settings.gradle.kts: JitPack does not serve plugin markers, so map the plugin id to its module
pluginManagement {
    repositories {
        gradlePluginPortal(); google(); mavenCentral()
        maven("https://jitpack.io")
    }
    resolutionStrategy {
        eachPlugin {
            if (requested.id.id == "io.github.A0ks91.morpho") useModule("com.github.A0ks91.morpho:morpho-gradle-plugin:v0.1.0")
        }
    }
}
```

(Checked end to end: a throwaway consumer with exactly this settings block resolved the plugin from the live JitPack `v0.1.0` artifact and ran `morphoPrecompileLayouts` on a layout.)

Not published, on purpose: `:sample` (a demo app) and `:ksp-roundtwo-fixture` (a test fixture for the processor's second KSP round; it only exists so tests can check that generated code from one round is picked up in the next, no consumer needs it).

Every release is a git tag (`v0.1.0`); JitPack builds it on the first request and serves all modules at that tag. A commit hash or a branch name also works as a version for trying unreleased work.

The repository is public, so no access token is needed. Maven Central is not used; the `io.github.a0ks91` publishing setup in the build is optional and the release workflow only runs when started by hand.

Requirements for an app that uses it (checked with a throwaway consumer project against `publishToMavenLocal`): Kotlin 2.4 or newer (the libraries are built with Kotlin 2.4.21; an older compiler fails with an "incompatible version of Kotlin" metadata error), AGP 9.5 and `compileSdk` 37.1 (Compose 1.13 needs it), minSdk 24.

## Quick start

Views:

```kotlin
Morpho.initialize(context)
Morpho.inflateAsync(container, inputStream, cacheKey = "home",
    onError = { Log.e("App", "layout failed", it) }) { view -> /* ready */ }
```

Compose (stateless, hoist the state yourself):

```kotlin
val state = rememberMorphoLayoutState(json)
MorphoLayout(state, loading = { CircularProgressIndicator() }, failed = { Text(it.message ?: "error") })
// or in one call: MorphoLayout(json, loading = { ... }, failed = { ... })
```

To drive a layout from a ViewModel, pass it along and Morpho binds `@{}` expressions to it, including on async inflates:

```kotlin
val vm = HomeViewModel() // a MorphoViewModel subclass
Morpho.inflateAsync(container, stream, cacheKey = "home", viewModel = vm) { view -> /* ready */ }
// Compose equivalent:
MorphoLayout(json, viewModel = vm, loading = { ... }, failed = { ... })
```

There is also a native Compose renderer that draws real composables instead of hosting Views. It covers the framework, AppCompat and Material types: Column, Row, Box, Scroll, LazyColumn/LazyRow, Text, Button, TextField, CheckBox, Switch, Slider, Spacer, Image, Card, Chip, ChipGroup, TabLayout, TextInputLayout, CircularProgressIndicator, ViewPager, WebView, ConstraintLayout, CoordinatorLayout, the AppCompat variants and more:

```kotlin
MorphoNative(json, onAction = { action -> /* button clicks */ })
```

Dependency injection: `Morpho` is a static facade over a `MorphoEngine`. Create your own `MorphoEngine(dispatchers, parser, compiler)` for tests or when you want no global state.

## Resources

Layouts refer to app resources by name: `"@color/brand"`, `"@drawable/logo"`, `"@string/title"`, `"@dimen/pad"`, `"@layout/row"` and theme attributes as `"?attr/colorPrimary"`. Resolution has two modes:

```kotlin
// Recommended: ship your resource ids as a table so lookup is a map read, no reflection.
MorphoResources.register(ResourceTable.parse(readRtxt(context).split('\n').toTypedArray()))

MorphoResources.strict = true   // unknown name -> id 0 instead of a getIdentifier fallback
MorphoResources.resetLookup()   // back to the default lookup (tests, multi-module hosts)
```

Without a table, Morpho resolves names through `Resources.getIdentifier` (and the `android` package), which is slower but needs no setup. Any package works: `"@com.other.app:color/brand"` and `?attr/` theme attributes resolve through the host's resources, and the Compose renderer uses the same resolver, so one setup covers both paths. `ResourceLookup` is the interface if you want your own resolution.

## Layout formats

JSON:

```json
{
  "version": 1,
  "root": {
    "type": "LinearLayout",
    "attributes": { "orientation": "vertical" },
    "children": [
      { "type": "TextView", "bindings": { "text": "Hello @{user.name}" } },
      { "type": "TextView", "bindings": { "visibility": "@{count > 0 ? 0 : 2}", "text": "@{count} items" } }
    ]
  }
}
```

The same tree can be written three other ways, auto-detected on inflation:

- **MorphoML**, Morpho's own shorter language: `docs/LANGUAGE.md`. Values can be marked with where they go and their type (`ai:16`, `as:hello`, `is:root`), which is what the writer emits and what lets the parser read them without guessing.
- **Android XML** layouts, converted by `AndroidXmlImporter`, which verifies the document before it converts anything (well-formed, one root, known namespaces, unique ids, resource and dimension shapes, no DTD or entities) and refuses it with every problem and its line. Typed XML writes the MorphoML markers so no value is guessed. `include`, `fragment` and `ViewStub` become nodes the engine expands. `examples/` has the same screen in all four formats: `docs/XML_IMPORT.md`.
- **MRPH binary**, a compact pre-compiled form: `docs/BINARY.md`.

A JSON layout file has a `root` node. Each node has a `type`, optional `id`, `attributes` (static values), `layoutParams`, `bindings` (attribute name to expression), `interaction`, `accessibility` and `children`.

Binding expressions use `@{...}` (one way) and `@={...}` (two way: text, `checked` on Switch/CheckBox, `progress` on SeekBar, `rating` on RatingBar). Values are typed (Int, Float, Boolean, String, null). Supported: `+ - * /`, comparisons, `== !=`, `&& || !` (and `and or not`), `cond ? a : b`, and string literals.

Over 70 view types work out of the box, including RecyclerView, ViewPager2, the Material widgets, FlexboxLayout, SwipeRefreshLayout, CalendarView, SearchView, AutoCompleteTextView and VideoView. The full list is registered in `BuiltinAdapters.registerAll`; anything missing can be added through `ViewFactoryRegistry.register`.

Editor support: point your editor at `docs/morpho-layout.schema.json` for completion and validation of `type` and attribute names. A unit test keeps it in step with the code.

## Extension points

Code can also be added at runtime: see `docs/RUNTIME_MODULES.md` (`MorphoModules.load`, hash-checked, replace with rollback).

| Point | API |
|-------|-----|
| Custom view type and attrs | `CustomViews.register("Gauge", { Gauge(it) }) { intAttr("max", default = 100) { v, x -> v.max = x } }`, then `{"type": "Gauge", "max": 50}` (see below) |
| Custom view type, full control | `ViewFactoryRegistry.register("MyView", MyViewAdapter())` |
| Custom action | `ActionRegistry.register("share", object : ActionHandler { override fun handle(context, view, binding) { ... } })` |
| Navigation actions | `MorphoNavigation.install(allowedRoutes) { ctx, route -> ... }` adds `navigate`/`back` with a route allow-list |
| Server-driven layouts | `SduiEngine(context, baseUrl)` with ETag caching, retry and request dedup |
| Threads and tests | pass a `MorphoDispatchers` to `MorphoEngine` |

### Custom views and attributes

```kotlin
CustomViews.register("Gauge", { Gauge(it) }) {
    intAttr("max", default = 100) { view, value -> view.max = value }
    floatAttr("level", default = 0f) { view, value -> view.level = value }
    stringAttr("unit") { view, value -> view.unit = value }
    boolAttr("animated", default = true) { view, value -> view.animated = value }
}
```

The names in `intAttr`/`floatAttr`/`stringAttr`/`boolAttr` are declared in the build, not invented at runtime: declare each one with `@MorphoAttr("max")`, build once, and commit the attribute catalog the processor points at (`morpho.attrIdsFile`). The build then assigns the id, and a spec name that was never declared fails with the attribute, the surface and the declaration to add. Binding paths (`@{user.name}`) and the view model's named values are app state rather than attributes, so they need no declaration.

`{"type": "Gauge", "max": 50, "level": 0.4, "unit": "km"}` now inflates a `Gauge`, and the common attributes (size, margins, background, click) work as on any view. An attribute with a `default` goes back to it when a layout leaves it out, so a pooled view never keeps the last screen's value. Without a default the attribute is only applied when set.

## Events

Layouts declare interactions inline: `interaction` in JSON, `onClick=action:target` in MorphoML. All 23 events are supported: `onClick onLongClick onDoubleClick onContextClick onTouch onKey onFocusChange onFocusGained onBlur onTextChanged onCheckedChanged onProgressChanged onItemSelected onEditorAction onScrollChanged onDrag onHover onGenericMotion onAttach onDetach onLayoutChange onRefresh onCloseIconClick`.

```kotlin
ActionRegistry.register("addToCart", object : ActionHandler {
    override fun handle(context: Context, view: View, binding: ActionBinding, event: MorphoEvent) {
        // event.value carries the new text, checked state, progress, key code, ...
    }
})
```

## Controlling views and lists

```kotlin
val root = Morpho.inflateSync(container, stream).getOrThrow()
MorphoView.set(MorphoView.find(root, "title")!!, "text", "Hello")     // same handling as a layout
MorphoView.onRefresh(root, "swipe") { reload(); MorphoView.setRefreshing(root, "swipe", false) }
MorphoView.onTextChanged(root, "search") { query -> filter(query) }

// views can also be located by their tag attribute:
MorphoView.findByTag(root, "cta")
MorphoView.findAllByTag(root, "draggable")
MorphoView.findAllOfType(root, "Button")
```

RecyclerView takes `layoutManager` (`linear`, `grid`, `staggered`), `spanCount`, `orientation`, `reverseLayout`, `hasFixedSize`. `MorphoListAdapter` adds background DiffUtil, view types, headers and footers, item click and load-more; build item views from a layout with `Morpho.inflate(context, blueprint)`.

FlexboxLayout and SwipeRefreshLayout are built in. Apps using the library get `swiperefreshlayout` and `flexbox` as transitive dependencies.

## Performance

Compiled layouts are cached on disk (MRPC container) so warm starts skip text parsing. Static views can be marked `cacheLayer="true"` in any format to get a hardware layer; unmarked views are untouched and the default is off. Measured JVM numbers live in `docs/PERFORMANCE.md`.

For development, `HotReload` (debuggable apps only) polls a layout URL on your dev machine and re-delivers changed JSON without a rebuild.

## State

`MorphoViewModel` holds the values your `@{}` bindings read, and writing to it pushes the change to every bound view immediately:

```kotlin
class HomeViewModel : MorphoViewModel()
vm.setValue("user.name", "Abdel")   // bound TextViews update now, on the views already on screen
vm.setLoading(true); vm.setError(null)
```

Two-way `@={}` bindings (text, checked, progress, rating) write user edits back into the same ViewModel. `state` is also exposed as a `StateFlow<MorphoUiState>` (`isLoading`, `error`) for observers. After swapping data wholesale, call `Morpho.rebind(cacheKey)` to re-run every binding.

## Updating layouts and code without an app update

Two separate paths. Keep them separate.

**Layout text patches** (data only, no code runs). `LayoutDiff.diff(old, new)` makes a small `LayoutPatch` (edits plus the hash of the old text and of the result). `LayoutPatcher.apply(current, patch)` returns `PatchResult.Applied` or `PatchResult.Rejected(reason)` (`STALE_BASE`, `BAD_POSITION`, `OVERLAP`, `RESULT_HASH_MISMATCH`, ...). A stale or damaged patch changes nothing. A small edit measured 140 bytes against 121,793 bytes for a full resend. `UpdateBackoff` spaces out retries.

**Runtime code modules** (executable, so trust matters). `MorphoModules.load(context, name, file, entryClass, expectedSha256)` loads a hash-pinned dex jar. `MorphoModules.loadSigned(..., signature, verifier)` checks a signature (`ModuleVerifier`) over the file hash first. Also `unload`, `registerService` / `service`, `loadClass` / `newInstance`, `addListener`, `loadedNames`. `ByteDelta.diff` / `apply` ship a module as a small delta (126 bytes against 2,000,000 when 100 bytes changed in a synthetic file; real dex files shift more, so measure yours); the rebuilt file must still pass the hash or signature check. Nothing in a layout can load code. Read `docs/RUNTIME_MODULES.md` before using it. It has not run on a real device.

**Hot updates end to end** (the `morpho-update` module, built on the loader). `MorphoUpdate` does the whole flow: `configure(Config(endpoint, publicKey = …))` once, then `checkNow(context)` or `checkAsync(context) { report -> … }`. The manifest picks a channel, an app-version window and a rollout percent; modules ship as full files, one patch, or a patch chain with a full-file fallback, and only the changed bytes cross the network. Downloads run in parallel with progress callbacks, re-checks send an ETag and cost headers only when nothing changed, a Wi-Fi-only policy is one flag, a `"retract": true` manifest is a server-side kill switch, and crash-loop protection rolls an update back when the app keeps dying before confirming healthy. Signatures are required by default and cover name, version, entry class and hash; rollbacks re-verify the stored signature, and every refusal is a typed error. `installed(context)` and `metrics(context)` say what is loaded and what updates cost. Manifest `layoutPatches` edit the views an app already ships (set attributes, replace, remove, targeted by id or child path) in both the XML and Compose paths, signed and hashed like modules, delivered as inline JSON ops or as a compact MVP binary payload by URL (about 40% smaller, several times faster to write and read), with a `"clear": true` entry as the server-side rollback; a layout is found by its cache key, include name, or its own document name (JSON `"name"`, MorphoML `@name`, or `morpho:name` on an imported XML root), persisted patches carry a local HMAC seal under a per-install key (a tamper check, not a signature) and are hash- and signature-verified again at app start, so a hand-edited patch is caught with or without `publicKey`, and `restoreLayoutPatches(context)` re-applies them. The guide is `docs/HOT_UPDATE.md`, the threat model `docs/SECURITY.md`. Executable updates are for apps distributed outside Google Play; data-only layout updates are the Play-safe path.

## Command line

`gradle :morpho-core:cliJar` writes `morpho-core/build/libs/morpho-cli.jar`; run it on a plain JVM: `java -jar morpho-cli.jar <command> <files>` with `import-xml`, `to-binary`, `to-text`, `delta`, `apply-delta`, `sha256`, `init`. `MorphoLinter` checks a layout ahead of time (unknown types and attributes, bad nesting, duplicate or colliding ids) for JSON, MorphoML and MRPH binary. Inflate itself also refuses two different ids that would share one View id, with a message naming both.

## Build-time tools

`:ksp-processor` generates view adapters and precompiled blueprints from `@MorphoAttr` and your layouts; `morpho-gradle-plugin` wires it into an app build. R8 keep rules ship as `consumer-rules.pro` in each module.

The plugin also converts layouts to MRPH binary at build time. By default it converts every layout under `src/main/assets` and `src/main/res/layout` and puts the `.mrph` files in the app's assets, or it converts exactly the files you name:

```kotlin
morpho {
    precompileFiles = listOf("src/main/assets/screens/home.mml")  // optional: a list replaces discovery
}
```

A named file that does not convert fails the build and names the file; a discovered file that does not convert is a warning, because the text layout is still there.

A layout that arrives as text at runtime (from a server, say) is remembered as binary once it has been parsed: `LayoutBinaryCache.install(context)` keeps it under the app cache, keyed by the SHA-256 of the text, capped and evicted oldest first. The next time the same text is opened it is not parsed again (1205.5 us to parse the 601-node screen against 62.7 us for a hit in memory; a hit on disk adds one file read and the 143.9 us binary decode). Without `install` only the in-memory half is used, and nothing is written. At runtime a precompiled `<name>.mrph` is opened before the text layout and decoded as binary: 143.9 us against about 800 us to parse the same 601-node screen from MorphoML, and 611.6 us from JSON. Includes, view stubs and fragments load through the same path, so they get the binary form too. Nothing breaks without the plugin: a layout with no `.mrph` parses from text as before.

## Speed

Measured numbers (JVM only, with how to rerun them) are in `docs/BENCHMARKS.md`. Device-only measurements (start-up, frame timing, real dex load) have not been made.

## Modules

| Module | Holds | Depends on |
|--------|-------|------------|
| `morpho-core` | parsers, MorphoML, MRPH binary, compiler, differ, themes, linter, SDUI | nothing in Morpho |
| `morpho-xml` | View path: inflater, base adapters, lists, control API, runtime modules | core |
| `morpho-compose` | Compose path: `MorphoLayout` host and the native renderer `MorphoNative` | core only |
| `morpho-appcompat` | AppCompat views and attributes (SwitchCompat, LinearLayoutCompat and internals) | xml |
| `morpho-material` | Material3 views and attributes (all sweeps, Carousel, date/time/bottom sheet actions) | xml |
| `morpho-extras` | Flexbox, SwipeRefreshLayout, ConstraintLayout, CoordinatorLayout, DrawerLayout, ViewPager2 and their layout params | xml |
| `morpho-bom` | version alignment for all of the above | none |
| `:app` | umbrella artifact `morpho`: bridge code between View and Compose, plus all tests | every module |

Other pieces: `:ksp-processor` generates view adapters at compile time, `morpho-gradle-plugin` (included build) wires it into app builds, `:sample` is a demo app.

Notes on recent behavior:

- `headerLayout` on NavigationView needs the `@layout/name` form; a bare name is not resolved.
- The abstract `ViewGroup` type is registered as a FrameLayout.
- Compose injection points: `LocalNativeLayoutParser` and `LocalNativeSpecMapper` swap the parser and mapper; `MorphoNative(spec, modifier, lists, onAction)` takes list data and the action handler as parameters (state hoisting), with `LocalMorphoLists` as the default.
- `ShimmerDrawable` (View) and `MorphoShimmerPlaceholder` (Compose) are opt-in loading placeholders, off unless you use them.

## Build and test

```
./gradlew :app:testDebugUnitTest
./gradlew :app:assembleRelease      # R8 on
./gradlew :sample:assembleDebug
```

Publishing for every module and the bom is configured once in `gradle/publishing.gradle.kts` (`publishToMavenLocal` works with no credentials; the version comes from `-PVERSION_NAME`, default `0.1.0-SNAPSHOT`). Release signing and Central credentials come from environment variables or Gradle properties and are never stored in the repo.

## Credits

The update module's staging and activation design follows ideas from [Tencent Tinker](https://github.com/Tencent/tinker) (BSD 3-Clause, Copyright (C) 2016 THL A29 Limited). No Tinker source code is copied; see [NOTICE](NOTICE) for what was adopted and under which license.

## Status

`v0.1.0` is served through JitPack (see Install); Maven Central and the Gradle Plugin Portal are not used yet. CI runs the unit tests on every push. Nothing has run on a real device (see `docs/DEVICE_TESTS.md`), so treat the dex loader as not production ready.

## Docs index

- `docs/GUIDELINES.md`: the whole system in one place: layouts, naming and identity rules, view patches, the manifest format, the MVP binary, signing and the security model.
- `docs/API_INDEX.md`: every public declaration in every module, generated from the code by a test.
- `docs/API_REFERENCE.md`: every public entry point, by area, with how to use it.
- `docs/SUPPORTED.md`: views and attributes, and what is deliberately out, with reasons.
- `docs/COVERAGE.md`, `docs/COVERAGE_ATTRS.md`, `docs/COVERAGE_LAYOUT.md`: generated coverage tables (attributes read by each view type).
- `docs/LANGUAGE.md` (MorphoML), `docs/XML_IMPORT.md`, `docs/BINARY.md`: layout formats. `examples/` has the same screen in every format, checked by a test.
- `docs/RUNTIME_MODULES.md`, `docs/BASELINE_PROFILE.md`, `docs/DEVICE_TESTS.md`: modules, start-up profile, device tests.
- `docs/HOT_UPDATE.md`, `docs/SECURITY.md`: the hot-update guide (manifest format, signing, patch chains, kill switch, crash-loop protection, Wi-Fi-only policy, metrics) and the security threat model.
- `docs/ERRORS.md`: the `MorphoException` hierarchy and error codes.
- `docs/PERFORMANCE.md`, `docs/BENCHMARKS.md`, `docs/STATIC_ANALYSIS.md`, `docs/PROPOSALS.md` (ideas only, not implemented), `CHANGELOG.md`.
