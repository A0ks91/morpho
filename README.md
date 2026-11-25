# Morpho — JSON-Driven Android UI Inflation Engine

[![Kotlin](https://img.shields.io/badge/kotlin-2.4.21-blue.svg)]()
[![Android](https://img.shields.io/badge/android-API%2024%2B-green.svg)]()
[![License](https://img.shields.io/badge/license-Apache%202.0-blue.svg)]()

---

## Overview

**Morpho** is an Android library that inflates native Android UI from JSON layout descriptors at runtime — no XML, no recompilation.

Layouts are:
1. **Parsed** from JSON into an AST (`LayoutNode`) by one streaming parser (`MoshiStreamingParser`)
2. **Compiled** to a `ViewBlueprint` with a type-tagged `PackedAttributeArray` (colors and dimensions resolved at compile time)
3. **Cached** in memory as compiled blueprints
4. **Inflated** to native `View` trees, genuinely asynchronously when you ask for async

### What it does today

| Feature | Description |
|---------|-------------|
| **Runtime JSON Inflation** | Inflate layouts from assets, network, or strings without XML |
| **Async inflation** | `Morpho.inflateAsync` parses off the main thread and calls back on the main thread; failures always reach `onError` |
| **Server-Driven UI** | `SduiEngine` fetches layouts with ETag/Last-Modified caching, retry with backoff, atomic request dedup |
| **Data Binding** | `@{...}` expressions with `Flow`/`StateFlow` reactive binding; bindings keyed per node |
| **Incremental Diff** | `StateDiffEngine` + `IncrementalPatchEngine` for minimal view updates |
| **View Pooling** | `ViewPool` with full listener/state reset; replaced children are returned to the pool |
| **Java Interop** | Public APIs `@JvmStatic` |
| **Compose Integration** | `MorphoComposable` for embedding in Jetpack Compose |

### What was removed (review rounds 1–3, Nov 2026)

These existed on paper or as dead/broken code and were deleted rather than patched:

- The C++/native layer (`app/src/main/cpp`)
- Three competing binary formats (`MRPH` codec, `DirectMappedBinary`, IR encoder) and their caches
- The KSP processor and Gradle plugin as build steps (sources kept in `ksp-processor/` and `morpho-gradle-plugin/`, excluded from the build — see `settings.gradle.kts`)
- A second JSON parser and duplicate attribute-ID tables
- `MorphoArena` / `AdaptiveViewPool` (slower than plain arrays, unused), `ZeroAllocEventDispatcher` (its `postEvent` did nothing), and ~20 other unused classes
- Layout "security" (integrity/signature) classes that were never wired in

One parser, one attribute-ID table, one in-memory cache, one apply path.

---

## Build

- JDK 21, AGP 9.5.3 (built-in Kotlin), Kotlin 2.4.21
- compileSdk 36 (android-37 is not yet in the public SDK; dependencies are pinned to SDK-36-compatible versions)
- minSdk 24, targetSdk per `app/build.gradle.kts`
- `./gradlew :app:assembleDebug` / `:app:assembleRelease` (release runs R8 minify)
- `./gradlew :app:testDebugUnitTest`
- CI: GitHub Actions runs lint, unit tests, and both builds on every branch

## Quick start

```kotlin
Morpho.initialize(context)

Morpho.inflateAsync(container, assets.open("layout.json"), cacheKey = "login",
    onError = { e -> /* always called on failure */ }
) { view ->
    // view is attached to container
}
```

JSON:

```json
{
  "root": {
    "type": "LinearLayout",
    "attributes": {
      "orientation": "vertical",
      "background": "#FF1A1A2E",
      "padding": "16dp"
    },
    "children": [
      {
        "type": "TextView",
        "id": "title",
        "attributes": { "text": "Hello", "textColor": "#FFFFFF", "textSize": "18sp" }
      }
    ]
  }
}
```

Colors and dimensions written as strings are resolved at compile time; integers stay integers end to end.

## Repository layout

- `app/` — the library (single module)
- `ksp-processor/`, `morpho-gradle-plugin/` — former code-generation modules, kept for reference, excluded from the build
- `.github/workflows/ci.yml` — CI

## Notes

- `docs/` and the older audit/optimization documents in the repo root describe the pre-cleanup design; treat their claims with care. This README is the current truth.
- `.gemini/` and `graphify-out/` are analysis artifacts, not part of the library.
