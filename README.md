# Morpho

[![Kotlin](https://img.shields.io/badge/kotlin-2.4.21-blue.svg)]()
[![Android](https://img.shields.io/badge/android-API%2024%2B-green.svg)]()
[![License](https://img.shields.io/badge/license-Apache%202.0-blue.svg)]()

Morpho inflates native Android UI from JSON at runtime. No XML, no recompile. It works on API 24 and up.

## Install

JitPack:

```kotlin
repositories { maven("https://jitpack.io") }
dependencies { implementation("com.github.A0ks91:morpho:<tag>") }
```

Maven Central (after the first release is published):

```kotlin
dependencies { implementation("io.github.a0ks91:morpho:<version>") }
```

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

Dependency injection: `Morpho` is a static facade over a `MorphoEngine`. Create your own `MorphoEngine(dispatchers, parser, compiler)` for tests or when you want no global state.

## Layout format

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

Morpho also has its own, shorter language, MorphoML (see `docs/LANGUAGE.md`); the engine detects it automatically.

A JSON layout file has a `root` node. Each node has a `type`, optional `id`, `attributes` (static values), `layoutParams`, `bindings` (attribute name to expression), `interaction`, `accessibility` and `children`.

Binding expressions use `@{...}` (one way) and `@={...}` (two way). Values are typed (Int, Float, Boolean, String, null). Supported: `+ - * /`, comparisons, `== !=`, `&& || !` (and `and or not`), `cond ? a : b`, and string literals.

Editor support: point your editor at `docs/morpho-layout.schema.json` for completion and validation of `type` and attribute names. A unit test keeps it in step with the code.

## Extension points

Code can also be added at runtime: see docs/RUNTIME_MODULES.md (`MorphoModules.load`, hash-checked, replace with rollback).

| Point | API |
|-------|-----|
| Custom view type | `ViewFactoryRegistry.register("MyView", MyViewAdapter())` |
| Custom action | `ActionRegistry.register("share", object : ActionHandler { override fun handle(context, view, binding) { ... } })` |
| Server-driven layouts | `SduiEngine(context, baseUrl)` with ETag caching, retry and request dedup |
| Threads and tests | pass a `MorphoDispatchers` to `MorphoEngine` |

## Controlling views and lists

```kotlin
val root = Morpho.inflateSync(container, stream).getOrThrow()
MorphoView.set(MorphoView.find(root, "title")!!, "text", "Hello")     // same handling as a layout
MorphoView.onRefresh(root, "swipe") { reload(); MorphoView.setRefreshing(root, "swipe", false) }
MorphoView.onTextChanged(root, "search") { query -> filter(query) }
```

RecyclerView takes `layoutManager` (`linear`, `grid`, `staggered`), `spanCount`, `orientation`, `reverseLayout`, `hasFixedSize`. `MorphoListAdapter` adds background DiffUtil, view types, headers and footers, item click and load-more; build item views from a layout with `Morpho.inflate(context, blueprint)`.

FlexboxLayout and SwipeRefreshLayout are built in. Apps using the library get `swiperefreshlayout` and `flexbox` as transitive dependencies.

## State

`MorphoViewModel` exposes one immutable `MorphoUiState` as a `StateFlow`. Change it through its methods only.

## Modules

- `:app` is the library (`com.morpho`).
- `:sample` is a demo application that depends on `:app`.

## Build and test

```
./gradlew :app:testDebugUnitTest
./gradlew :app:assembleRelease      # R8 on
./gradlew :sample:assembleDebug
```

Publishing is configured in `app/build.gradle.kts` (`publishToMavenLocal` works with no credentials). Release signing and Central credentials come from environment variables or Gradle properties and are never stored in the repo.

## Status

Compose support hosts Morpho Views inside Compose. A native Compose renderer is planned. See `IMPROVEMENT_PLAN.md` and the review File for known gaps.
