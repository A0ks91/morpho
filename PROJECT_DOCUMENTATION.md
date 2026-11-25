> **Status note (Nov 2026, review rounds 1-3):** this document describes the pre-cleanup design and contains aspirational claims (binary IR, KSP codegen, native layer, arena pooling, layout security) that were removed as dead or broken code. See README.md for what the library actually does today.

# Morpho — JSON-Driven Android UI Inflation Engine

## Overview

**Morpho** is an Android library that inflates native Android UI from JSON layout descriptors at runtime — no XML, no `setContentView()`, no recompilation. Layouts are parsed, compiled to a compact binary IR, and cached for near-zero-allocation inflation. The project includes a KSP annotation processor for compile-time view/attribute registration and a Gradle plugin.

## Recent Changes

### Java Interop (Full Pass)
- All public API methods on `Morpho` object now annotated with `@JvmStatic` — Java callers write `Morpho.initialize(ctx)` instead of `Morpho.INSTANCE.initialize(ctx)`
- KSP code generator (`MorphoProcessor.kt`) emits `@JvmStatic` on all generated public methods: `CompiledAdapters.registerAll()`, `CompiledAttributeSetters.registerAll()`, `PrecompiledBlueprints.getBlueprint()`, `PrecompiledBlueprints.getPackedAttrs()`
- `JvmOverloads` added to all public methods with default parameter values (`inflateAsync`, `inflateSync`, `inflateWithBindings`, `inflateWithScope`) and to `InflateException` constructor
- Inline `reified` functions (`parseBlueprint`) left as Kotlin-only (reified type parameters have no Java equivalent)

### Performance Optimizations

| Category | File | Change | Impact |
|----------|------|--------|--------|
| **Bug fix** | `MoshiStreamingParser.kt` | Fixed dead `copyInto` — array growth was never assigned back, causing crash on layouts with >64 children. Also fixed `filterNotNull().toMutableList()` → pre-sized `ArrayList` | Prevents crash on large layouts; saves 2 list allocations per node |
| **Bug fix** | `LayoutNodePool.kt` | Removed `also { addLast(it) }` from all 3 acquire methods — pool was adding freshly-created objects back, causing unbounded growth and never reusing pooled entries | Pool now correctly reuses recycled objects; eliminates memory leak over many parses |
| **Bug fix** | `MorphoAttributes.kt` | Fixed TOCTOU race in `registerCustomAttr()` — replaced double-check with atomic `getOrPut` | Thread-safe custom attribute registration |
| **Data structure** | `DirectAttributeSetters.kt` | Replaced `ConcurrentHashMap<Int, (View,Any)->Unit>` with `Array<(View,Any)->Unit?>` indexed by attrId; removed `ClassCastException` try-catch from hot apply path | No boxing, no concurrency overhead, O(1) lookup; exception table removed from every attribute apply |
| **Lambda elimination** | `ViewPropertyApplyer.kt` | Replaced all 9 `?.let{}` calls with `if` checks across 3 methods | 9 lambda allocations eliminated per attribute pass |
| **Lambda elimination** | `ViewInflator.kt` | Replaced `?.let{}` → `if` for tag setting (2 occurrences) | 2 lambdas saved per inflated node |
| **Allocation elimination** | `ViewAdapter.kt` | `applyAttribute()` now calls `DirectAttributeSetters.apply()` directly instead of building a full `ViewBlueprint` (~7 objects) per call | ~7 objects saved per single-attribute apply |
| **Allocation elimination** | `ViewInflator.kt` | Cached default `wrap_content`/`wrap_content` `LayoutParams` singleton | 1 allocation saved per child with default layout params |
| **Allocation elimination** | `MoshiStreamingParser.kt` | Reusable arrays for children/values; pre-sized `ArrayList` build | 2 intermediate `List` allocations saved per node |
| **Regex** | `AsyncAttributePipeline.kt` | Dimension regex extracted from method body to `private val` (was recompiled on every call) | Eliminates regex recompilation overhead (~hundreds of μs per call) |
| **Sorting** | `PackedAttributeArray.kt` | Replaced recursive quicksort with iterative (explicit stack) | Eliminates stack overflow risk on large attribute arrays |

| Metric | Value |
|---|---|
| **Kotlin files** | 113 |
| **Gradle/config files** | 8 |
| **Total Kotlin lines** | 9,650 |
| **Config lines** | 422 |
| **Modules** | 3 (`app`, `ksp-processor`, `morpho-gradle-plugin`) |

---

## Project Tree

```
morpho/
├── build.gradle.kts                          # Root build (6 lines)
├── settings.gradle.kts                       # Module declarations (27 lines)
├── gradle.properties                         # JVM args (14 lines)
├── gradle/libs.versions.toml                 # Version catalog (108 lines)
│
├── app/                                      # Android library module
│   ├── build.gradle.kts                      # App build config (131 lines)
│   ├── consumer-rules.pro                    # ProGuard consumer rules (31 lines)
│   ├── proguard-rules.pro                    # ProGuard rules (64 lines)
│   │
│   ├── src/main/
│   │   ├── AndroidManifest.xml
│   │   ├── assets/layouts/
│   │   │   ├── sample.json                   # Sample layout (44 lines)
│   │   │   └── sample_login.json             # Login form layout (152 lines)
│   │   ├── java/com/morpho/                  # 113 Kotlin files, ~9,650 lines
│   │   ├── resources/morpho/schema/JsonSchema.json
│   │   └── res/                              # Android resources
│   │
│   ├── src/test/java/com/morpho/             # 5 test files
│   ├── src/testFixtures/                     # 2 fixture files (Java + Kotlin)
│   ├── src/androidTest/                      # 2 instrumented test files
│   └── src/tooling/                          # 1 tooling file
│
├── ksp-processor/                            # KSP annotation processor module
│   ├── build.gradle.kts                      # (13 lines)
│   └── src/main/kotlin/com/morpho/ksp/
│       └── MorphoProcessor.kt                # KSP processor (740 lines)
│
├── morpho-gradle-plugin/                     # Gradle plugin module
│   ├── build.gradle.kts                      # (28 lines)
│   └── src/main/kotlin/com/morpho/gradle/
│       └── MorphoGradlePlugin.kt             # Gradle plugin (64 lines)
│
├── docs/
│   ├── API_REFERENCE.md                      # API docs (199 lines)
│   └── OPTIMIZATION_STRATEGIES.md            # Opt. strategies (1,316 lines)
└── graphify-out/                             # Knowledge graph output
```

---

## Module: `app` — Core Library (11,605 Kotlin lines, 131 files)

### `com.morpho` — Top-Level (3 files, 202 lines)

| File | Lines | Purpose |
|---|---|---|
| `MainActivity.kt` | 71 | Sample activity demonstrating Morpho inflation |
| `sample/CustomViews.kt` | 98 | Custom view implementations for the sample app |
| `compose/MorphoComposeView.kt` | 39 | Compose interop — wraps inflated Morpho views in `AndroidView` |

### `com.morpho.api` — Public API (1 file, 405 lines)

| File | Lines | Key Classes | Purpose |
|---|---|---|---|
| `Morpho.kt` | 405 | `Morpho`, `InflateException` | Primary public entry point. All public methods annotated with `@JvmStatic` for Java interop; constructors with defaults use `@JvmOverloads`. Methods: `initialize()`, `prefetch()`, `prefetchAll()`, `inflateAsync()`, `inflateSync()`, `inflateWithBindings()`, `inflateWithScope()`, `parseBlueprint()`, `applyPatch()`, `setViewModel()`, `getBinder()`, `rebind()`, `setBindingVariable()`, `getPackedAttrs()`, `setBinaryCacheEnabled()`, `setFallbackEnabled()` |

### `com.morpho.annot` — Annotations (1 file, 33 lines)

| File | Lines | Purpose |
|---|---|---|
| `LayoutValidation.kt` | 33 | Custom annotations for layout validation constraints |

### `com.morpho.adapters` — Widget Adapter Registry (1 file, 64 lines)

| File | Lines | Purpose |
|---|---|---|
| `WidgetAdapters.kt` | 64 | Registers built-in adapters for standard Android widgets (TextView, ImageView, Button, etc.) |

### `com.morpho.integration` — Lifecycle Integration (3 files, 213 lines)

| File | Lines | Key Classes | Purpose |
|---|---|---|---|
| `MorphoActivity.kt` | 36 | `MorphoActivity` | Base `AppCompatActivity` subclass with automatic Morpho binding |
| `MorphoDelegate.kt` | 63 | `MorphoDelegate` | Delegating helper that manages lifecycle, state save/restore, inflation |
| `MorphoComposable.kt` | 114 | `MorphoComposable` | Jetpack Compose composable functions for embedding Morpho layouts |

### `com.morpho.sdui` — Server-Driven UI (1 file, 112 lines)

| File | Lines | Key Classes | Purpose |
|---|---|---|---|
| `SduiEngine.kt` | 112 | `SduiEngine`, `LayoutVariant` | Fetches layouts from a remote server, caches them, inflates with variant support (Tablet, Landscape, DarkMode, Foldable, etc.) |

### `com.morpho.testing` — Testing Utilities (1 file, 62 lines)

| File | Lines | Purpose |
|---|---|---|
| `LayoutSnapshot.kt` | 62 | Snapshot testing utilities for capturing and comparing inflated layouts |

### `com.morpho.ui` — UI Theme & Debug (4 files, 179 lines)

| File | Lines | Purpose |
|---|---|---|
| `ui/debug/LayoutDebugOverlay.kt` | 79 | Debug overlay showing layout bounds, attributes, and hierarchy |
| `ui/theme/Color.kt` | 10 | Color definitions for Morpho theme |
| `ui/theme/Theme.kt` | 57 | Material3 theme configuration |
| `ui/theme/Type.kt` | 33 | Typography definitions |

### `com.morpho.core` — Core Engine (82 files, ~7,800 lines)

The engine is organized into 20 sub-packages:

---

#### `core/animation` — Layout Animations (2 files, 167 lines)

| File | Lines | Key Classes | Purpose |
|---|---|---|---|
| `LayoutAnimations.kt` | 128 | `LayoutAnimator`, `AnimationSpec`, `TransitionSet` | Animate layout changes (appear, disappear, move, resize) with declarative specs |
| `ViewAnimations.kt` | 39 | `ViewAnimator` | Low-level view property animation helpers |

#### `core/benchmark` — Profiling (1 file, 105 lines)

| File | Lines | Key Classes | Purpose |
|---|---|---|---|
| `MorphoProfiler.kt` | 105 | `MorphoProfiler`, `ProfilingMetrics` | Frame time tracking, marker-based profiling, allocation recording, jank detection |

#### `core/bind` — Data Binding (9 files, 1,096 lines)

| File | Lines | Key Classes | Purpose |
|---|---|---|---|
| `BindingExpression.kt` | 379 | `BindingExpression`, `ExpressionParser` | Full expression language parser/evaluator for data binding (property access, arithmetic, logical, ternary) |
| `BindingExtractor.kt` | 75 | `BindingExtractor` | Extracts binding expressions from layout JSON at parse time |
| `BindingScope.kt` | 38 | `BindingScope` | Scoped variable resolution for binding expressions |
| `FlowBinding.kt` | 77 | `FlowBinding` | Coroutine-based reactive binding: binds `Flow<T>` / `StateFlow<T>` to `TextView`, `View` visibility, alpha |
| `ObservableArrayList.kt` | 70 | `ObservableArrayList` | Observable list implementation for reactive UIs |
| `ObservableArrayMap.kt` | 46 | `ObservableArrayMap` | Observable map implementation for reactive UIs |
| `ObservableProperty.kt` | 128 | `ObservableProperty`, `PropertyChangeSupport` | Observable property with change listeners |
| `StringStore.kt` | 34 | `StringStore` | String resource cache for efficient lookups |
| `ViewDataBinder.kt` | 249 | `ViewDataBinder` | Bridges blueprint attribute changes to live view updates; handles property change notifications |

#### `core/dispatch` — Event Dispatch (4 files, 540 lines)

| File | Lines | Key Classes | Purpose |
|---|---|---|---|
| `BatchPropertyApplicator.kt` | 114 | `BatchPropertyApplicator` | Batches view property updates for coalesced application (supports `postTransform`, `getPendingCount`) |
| `EventDispatcher.kt` | 49 | `EventDispatcher` | Generic event dispatch with handler maps and view eviction |
| `RenderThreadDispatcher.kt` | 236 | `RenderThreadDispatcher` | Posts property transformations to the render thread; optimizes alpha, translation, scale, rotation via `RenderNode`; coalesces per-view updates |
| `ZeroAllocEventDispatcher.kt` | 141 | `ZeroAllocEventDispatcher`, `FastEvent`, `EventPool`, `EventRouter`, `FastEventBus` | Zero-allocation event dispatch with object pooling for click/long-click/focus events |

#### `core/events` — Action Handling (2 files, 38 lines)

| File | Lines | Purpose |
|---|---|---|
| `ActionHandler.kt` | 19 | Interface for handling layout actions (navigation, state changes) |
| `ActionRegistry.kt` | 19 | Registry mapping action names to handlers |

#### `core/expr` — Expression Evaluation (1 file, 181 lines)

| File | Lines | Key Classes | Purpose |
|---|---|---|---|
| `ExpressionEvaluator.kt` | 181 | `ExpressionEvaluator` | Evaluates embedded expressions in layout attributes at runtime; supports math, string ops, property access |

#### `core/i18n` — Internationalization (1 file, 54 lines)

| File | Lines | Key Classes | Purpose |
|---|---|---|---|
| `Localization.kt` | 54 | `Localization`, `StringLookup` | Runtime locale switching, string resource lookup with fallback chains |

#### `core/inflate` — View Inflation (3 files, ~300 lines)

| File | Lines | Key Classes | Purpose |
|---|---|---|---|
| `DirectViewInflation.kt` | 70 | `DirectViewInflation` | Fast-path single-view inflation from DirectMappedBinary — creates blueprint + applies attrs directly |
| `PagingInflater.kt` | 78 | `PagingInflater` | Lazy/incremental inflater for large layouts — inflates children in chunks |
| `ViewInflator.kt` | ~160 | `ViewInflator` | Recursive view inflater: walks blueprint tree, creates views via factory registry, applies attributes (uses typed getters from ViewBlueprint directly instead of `getAttr`/`toString`), handles interactions |

#### `core/inflation` — Async/Pipelined Inflation (3 files, ~260 lines)

| File | Lines | Key Classes | Purpose |
|---|---|---|---|
| `AsyncAttributePipeline.kt` | 121 | `AsyncAttributePipeline` | Pipelined attribute resolution — processes attributes on background threads |
| `LayeredInflater.kt` | ~30 | `LayeredInflater` | Wraps ViewInflator, directly inflates (skeleton step removed — compile-time flattening is sufficient) |
| `MorphoViewStub.kt` | 82 | `MorphoViewStub` | Lazy inflation stub — delays child inflation until measured or explicitly inflated |
| `ResolvedAttributeStore.kt` | 59 | `ResolvedAttributeStore` | Caches resolved attribute values to avoid redundant resolution |

#### `core/interaction` — Accessibility & Interaction (3 files, 113 lines)

| File | Lines | Key Classes | Purpose |
|---|---|---|---|
| `AccessibilityHelpers.kt` | 46 | `AccessibilityHelpers`, `A11yAnnouncer` | Accessibility description setters, role assignment, debounced announcement |
| `AccessibilityInjector.kt` | 27 | `AccessibilityInjector` | Injects accessibility metadata into inflated views |
| `InteractionController.kt` | 40 | `InteractionController` | Manages click/long-click/focus interaction setup on views |

#### `core/ir` — Intermediate Representation (3 files, 581 lines)

| File | Lines | Key Classes | Purpose |
|---|---|---|---|
| `BinaryCompiler.kt` | 135 | `BinaryCompiler` | Compiles `LayoutNode` tree to compact binary IR (ByteBuffer) |
| `DirectMappedBinary.kt` | 140 | `DirectMappedBinary` | Memory-mapped binary layout: `mmap()` + header/section validation; supports direct navigation without full deserialization |
| `IRCacheManager.kt` | 306 | `IRCacheManager`, `IREncoder`, `IRDecoder`, `PackedAttrNode` | LRU memory + disk cache for compiled IR; encoder/decoder for custom binary format; `decodeToPacked()` for zero-alloc decode |

#### `core/lifecycle` — Lifecycle (2 files, 91 lines)

| File | Lines | Key Classes | Purpose |
|---|---|---|---|

| `PersistenceMode.kt` | 17 | `PersistenceMode` | Enum: `TRANSIENT`, `PERSISTENT`, `SESSION` — controls view state save/restore behavior |

#### `core/navigation` — Navigation (1 file, 100 lines)

| File | Lines | Key Classes | Purpose |
|---|---|---|---|
| `NavigationGraph.kt` | 100 | `NavigationGraph`, `NavDestination` | Declarative navigation graph: route registration, argument handling, nested graphs |

#### `core/parser` — Layout Parsing (8 files, ~965 lines)

| File | Lines | Key Classes | Purpose |
|---|---|---|---|
| `LayoutNode.kt` | 44 | `LayoutNode`, `TouchMode` | Core data class for parsed layout JSON tree |
| `ViewBlueprint.kt` | 163 | `ViewBlueprint`, `LayoutParamsBlueprint`, `Margins` | Final compiled blueprint: packed attrs via typed getters (`getIntAttr`, `getFloatAttr`, `getBooleanAttr`, `getStringAttr` — all hit `packedAttrs` first for O(1) lookup, fall back to SparseArray); interaction keys, accessibility, preload targets |
| `MoshiStreamingParser.kt` | 273 | `MoshiStreamingParser` | Stream-based JSON parser using Moshi; validates schema, resolves `$ref`, handles errors. Uses manually-grown reusable arrays for children/values (avoids `filterNotNull().toMutableList()` allocations); uses `ArrayList` with pre-sized capacity |
| `BlueprintCompiler.kt` | 167 | `BlueprintCompiler` | Compiles `LayoutNode` → `ViewBlueprint`; resolves inheritance, compresses attributes |
| `PackedAttributeArray.kt` | 118 | `PackedAttributeArray` | Int-array backed attribute store (keys + values in parallel int arrays); `from()` factory, `hasKey()`, `getInt()`, `getString()` |
| `LayoutErrorRecovery.kt` | 59 | `LayoutErrorRecovery` | Graceful degradation on parse errors — fallback views, partial rendering |
| `ViewBlueprintCloner.kt` | 105 | `ViewBlueprintCloner` | Deep-clones blueprints with optional attribute overrides |
| `LayoutParser.kt` | 25 | `LayoutParser` | Interface for layout parsers |
| `MorphoBufferReader.kt` | 88 | `MorphoBufferReader` | Binary buffer reading utilities (varint, string, etc.) |

#### `core/plugin` — Plugin System (1 file, 65 lines)

| File | Lines | Key Classes | Purpose |
|---|---|---|---|
| `PluginSystem.kt` | 65 | `PluginSystem`, `MorphoPlugin` | Service-loader based plugin architecture for extending inflation, binding, validation |

#### `core/pool` — Object Pooling (5 files, ~530 lines)

| File | Lines | Key Classes | Purpose |
|---|---|---|---|
| `ViewPool.kt` | 222 | `ViewPool`, `PooledView` | Typed view pool with max capacity, eviction policies, transient/clear |
| `AdaptiveViewPool.kt` | 86 | `AdaptiveViewPool` | Self-tuning pool that adjusts capacity based on usage patterns |
| `MorphoArena.kt` | 115 | `MorphoArena`, `IntArrayView`, `FloatArrayView` | Arena allocator for primitive arrays — avoids heap fragmentation |
| `ThreadLocalBuffers.kt` | 51 | `ThreadLocalBuffers` | Thread-local reusable buffers for int, byte, float, object arrays |
| `MemoryPressureManager.kt` | 57 | `MemoryPressureManager` | Listens to `onTrimMemory`/`onLowMemory`, clears caches proportionally |



#### `core/render` — Rendering (3 files, ~360 lines)

| File | Lines | Key Classes | Purpose |
|---|---|---|---|
| `MorphoAttributes.kt` | 216 | `Attr`, `AttrMap` | All known attribute constants (`TEXT=0`, `VISIBILITY=1`, etc.); `fromString()` mapping; attribute value parsing. `registerCustomAttr()` uses atomic `getOrPut` (no TOCTOU race). CompiledAttrs KSP output provides zero-HashMap `fromString()` via when-table |
| `DirectAttributeSetters.kt` | 55 | `DirectAttributeSetters` | Registers and applies direct attribute setters — bypasses reflection. Uses `Array<(View, Any) -> Unit?>` indexed by attrId instead of `ConcurrentHashMap<Int, ...>` — no boxing, no concurrency overhead, O(1) lookup. No try-catch in hot apply path |
| `ResourceResolver.kt` | 93 | `ResourceResolver` | Resolves Android resource references (`@color/`, `@dimen/`, `@string/`, `@drawable/`) |

#### `core/security` — Layout Security (2 files, 68 lines)

| File | Lines | Key Classes | Purpose |
|---|---|---|---|
| `IntegrityChecker.kt` | 40 | `IntegrityChecker` | Checks layout binary integrity (checksum, magic bytes) |
| `LayoutSignVerifier.kt` | 28 | `LayoutSignVerifier` | Verifies cryptographic signatures on layout payloads |

#### `core/state` — State Management (10 files, ~1,010 lines)

| File | Lines | Key Classes | Purpose |
|---|---|---|---|
| `ViewState.kt` | 21 | `TextState`, `CheckState`, `ScrollState` | Serializable view state data classes |
| `ViewStateRegistry.kt` | 70 | `ViewStateRegistry` | Registry of `ViewSerializer` implementations for each view type |
| `StateManager.kt` | 90 | `StateManager` | Scoped state manager: save/restore/clear state per scope name |
| `StateDiffEngine.kt` | 268 | `StateDiffEngine`, `DirtySet` | Incremental diff engine: compares blueprint against current view state, applies only changed attributes; adaptive (switches to incremental mode after threshold) |
| `IncrementalPatchEngine.kt` | 155 | `IncrementalPatchEngine` | Generates minimal patches between old and new blueprints; uses `PackedAttributeArray.keys` for attribute iteration instead of pooling |
| `ChangeTracker.kt` | 125 | `ChangeTracker` | Tracks view hierarchy changes for delta computation |
| `StateSyncEngine.kt` | 131 | `StateSyncEngine` | Synchronizes view state across multiple instances |
| `BinaryStatePersistence.kt` | 48 | `BinaryStatePersistence` | Binary-format state persistence (compact, fast) |
| `MorphoSharedMemory.kt` | 20 | `MorphoSharedMemory` | `SharedMemory`-based inter-process state sharing |
| `StateMachine.kt` | 66 | `StateMachine`, `StateDefinition`, `Transition` | Generic finite state machine for UI states (Idle, Loading, Success, Error, Empty); supports custom transitions |

#### `core/util` — Utilities (4 files, 250 lines)

| File | Lines | Key Classes | Purpose |
|---|---|---|---|
| `LayoutDiffer.kt` | 75 | `LayoutDiffer` | Diff/Merge algorithm for blueprint trees |
| `MorphoAssertions.kt` | 95 | `MorphoAssertions` | Layout contract assertions (type checks, runtime validation) |
| `SafeLazy.kt` | 62 | `SafeLazy`, `ThreadLocalLazy` | Thread-safe lazy initialization delegates |
| `ViewExtensions.kt` | 18 | Extension functions | View convenience extensions (`markDirty`, `isStateDirty`) |

#### `core/validation` — Validation (1 file, 127 lines)

| File | Lines | Key Classes | Purpose |
|---|---|---|---|
| `LayoutValidator.kt` | 127 | `LayoutValidator` | Validates blueprints against schema (required attrs, type checks, child constraints) |

#### `core/view` — Custom Views (3 files, ~170 lines)

| File | Lines | Key Classes | Purpose |
|---|---|---|---|
| `MorphoOptimizedViewGroup.kt` | 54 | `MorphoOptimizedViewGroup` | Optimized ViewGroup with fast measure/layout paths |
| `ViewFactoryRegistry.kt` | 31 | `ViewFactoryRegistry` | Maps view type strings to adapter factories |
| `ViewPreMeasurementCache.kt` | 83 | `ViewPreMeasurementCache` | Caches measure specs to avoid redundant measure passes |

#### `core/vm` — ViewModel (1 file, 43 lines)

| File | Lines | Key Classes | Purpose |
|---|---|---|---|
| `MorphoViewModel.kt` | 43 | `MorphoViewModel` | `ViewModel` subclass that holds Morpho state across configuration changes |

### `com.morpho.view` — View Adapters (13 files, ~550 lines)

#### `view/adapter` — Built-in Adapters (11 files, ~500 lines)

| File | Lines | Key Classes | Purpose |
|---|---|---|---|
| `ViewAdapter.kt` | 43 | `ViewAdapter<T>` | Base interface: `createView()`, `applyAttributes()`, `applyAttribute()`, `reset()`. `applyAttribute()` calls `DirectAttributeSetters.apply()` directly instead of building a full `ViewBlueprint` per call |
| `ViewPropertyApplyer.kt` | 165 | `ViewPropertyApplyer` | Centralized attribute application: maps `Attr` constants to `View` setters; handles text, visibility, background, padding, alpha, scale, rotation. Uses `if` checks instead of `?.let{}` lambdas in all hot-path methods (9 lambda allocations eliminated per apply pass); uses `when` for numeric type checks instead of `as? Number` |
| `TextViewAdapter.kt` | 40 | `TextViewAdapter` | Adapter for `TextView`: text, text color, text size, gravity, maxLines |
| `ButtonAdapter.kt` | 34 | `ButtonAdapter` | Adapter for `Button` |
| `ImageViewAdapter.kt` | 27 | `ImageViewAdapter` | Adapter for `ImageView`: src, scaleType |
| `LinearLayoutAdapter.kt` | 47 | `LinearLayoutAdapter` | Adapter for `LinearLayout`: orientation, divider |
| `ConstraintLayoutAdapter.kt` | 50 | `ConstraintLayoutAdapter` | Adapter for `ConstraintLayout` |
| `ScrollViewAdapter.kt` | 16 | `ScrollViewAdapter` | Adapter for `ScrollView` |
| `RecyclerViewAdapter.kt` | 90 | `RecyclerViewAdapter` | Adapter for `RecyclerView`: layoutManager, nested scrolling |
| `MorphoOptimizedViewGroupAdapter.kt` | 13 | `MorphoOptimizedViewGroupAdapter` | Adapter for `MorphoOptimizedViewGroup` |
| `MorphoTextureViewAdapter.kt` | 15 | `MorphoTextureViewAdapter` | Adapter for `MorphoTextureView` |

#### `view/custom` — Custom Components (2 files, 65 lines)

| File | Lines | Key Classes | Purpose |
|---|---|---|---|
| `CustomViewRegistry.kt` | 16 | `CustomViewRegistry` | Maps custom view type strings to their classes |
| `MorphoTextureView.kt` | 49 | `MorphoTextureView` | `TextureView` subclass for hardware-accelerated rendering |

---

## Module: `ksp-processor` — KSP Annotation Processor (~588 lines, 1 file)

| File | Lines | Key Classes | Purpose |
|---|---|---|---|
| `MorphoProcessor.kt` | ~588 | `MorphoProcessor`, `MorphoProcessorProvider`, `AdapterInfo`, `DirectSetterInfo` | KSP `SymbolProcessor` that scans for `@MorphoView` and `@MorphoAttr` annotations, generates 5 files: `CompiledAdapters`, `CompiledAttributeSetters`, `CompiledAttrs`, `CompiledResources`, `PrecompiledBlueprints`. All generated public methods include `@JvmStatic` for Java interop. Includes resource scanning from `res/`, layout JSON parsing from `assets/layouts/`, and style reference resolution. |

Key generated outputs:
- **CompiledAdapters** — `registerAll()` with `@JvmStatic`, priority-sorted `batchRegister`
- **CompiledAttributeSetters** — `registerAll()` with `@JvmStatic`, direct property/function setters bypassing reflection
- **CompiledAttrs** — `fromString()` + `nameFor()` pure when-tables (no HashMap), `const val` for custom attrs
- **PrecompiledBlueprints** — `getBlueprint()`/`getPackedAttrs()` with `@JvmStatic`; pre-built `ViewBlueprint` trees from JSON layouts with packed attribute arrays for O(1) numeric attribute access

---

## Module: `morpho-gradle-plugin` — Gradle Plugin (64 lines, 1 file)

| File | Lines | Key Classes | Purpose |
|---|---|---|---|
| `MorphoGradlePlugin.kt` | 64 | `MorphoGradlePlugin` | `Plugin<Project>` that configures KSP, adds Morpho dependencies, creates `preprocessLayouts` task for build-time layout compilation |



## Build & Config Files (8 files, 422 lines)

| File | Lines | Purpose |
|---|---|---|
| `build.gradle.kts` (root) | 6 | Plugin declarations (Android, Kotlin, KSP) |
| `settings.gradle.kts` | 27 | Module includes: `:app`, `:ksp-processor`, `:morpho-gradle-plugin` |
| `gradle.properties` | 14 | JVM args (2048m heap), Kotlin code style |
| `gradle/libs.versions.toml` | 108 | Version catalog: AGP 9.1.1, Kotlin 2.2.10, Compose BOM 2024.09.00, Moshi 1.15.2, etc. |
| `app/build.gradle.kts` | 131 | Android library config: compileSdk 37, minSdk 24, Compose, KSP, C++ native build (CMake), all dependencies |
| `ksp-processor/build.gradle.kts` | 13 | Kotlin JVM module with KSP API dependency |
| `morpho-gradle-plugin/build.gradle.kts` | 28 | Gradle plugin module with `java-gradle` and `kotlin` plugins |
| `app/consumer-rules.pro` | 31 | ProGuard rules shipped with the library |
| `app/proguard-rules.pro` | 64 | ProGuard rules for the app module |

---

## Data Flow: Layout JSON → Inflated View

```
JSON Layout File
       │
       ├─► (compile time, KSP) ◄──┐
       │     PrecompiledBlueprints │  (generated ViewBlueprint trees with
       │     (cached)              │   PackedAttributeArray + typed getters)
       │                           │
       ├─► (runtime)               │
       ▼                           │
MoshiStreamingParser.parse(InputStream)
  └─ Validates schema ($ref, version)
  └─ Produces LayoutNode tree
       │
       ▼
BlueprintCompiler.compile(LayoutNode)
  └─ Resolves inheritance
  └─ Compresses attributes
  └─ Produces ViewBlueprint tree (with packedAttrs)
       │
       ├─► BinaryCompiler.compile()
       │     └─ Compact binary IR (ByteBuffer)
       │     └─ Cached via IRCacheManager (memory + disk)
       │     └─ DirectViewInflation (mmap → ViewBlueprint → inflate)
       │
       ▼
ViewInflator.inflate(blueprint)
  ├─ ViewFactoryRegistry → get adapter for type
  ├─ adapter.createView(context)
  ├─ ViewPropertyApplyer.applyCommonAttributes(view, blueprint)
  │     └─ Uses typed getters (getIntAttr/getFloatAttr/getBooleanAttr)
  │        └─ O(1) packedAttrs → View setters (visibility, alpha,
  │           background, padding, enabled, clickable)
  ├─ adapter.applyAttributes(view, blueprint)
  │     └─ Uses typed getters for numeric attrs (textSize, padding,
  │         orientation flags); getStringAttr for text/scaleType/gravity
  ├─ Set interactions (click, long-click, focus)
  └─ Recursively inflate children
       │
       ▼
Inflated View tree (attached to container)
```

---

## Architecture Highlights

### Java Interop
- All public API methods on `Morpho` object annotated with `@JvmStatic` — Java callers use `Morpho.initialize(ctx)` not `Morpho.INSTANCE.initialize(ctx)`
- All KSP-generated code (`CompiledAdapters`, `CompiledAttributeSetters`, `CompiledAttrs`, `PrecompiledBlueprints`) emits `@JvmStatic` on public methods
- Default parameter overloads use `@JvmOverloads` for Java compatibility
- Inline `reified` functions (`parseBlueprint`) are Kotlin-only by nature

### Pipeline Collapse: Attribute Lookup
**Before (6 stages):** `JSON → LayoutNode → SparseArray → blueprint.getAttr(k) → SparseArray.binarySearch() → box → unbox`

**After (2 stages):** `JSON → PackedAttributeArray → blueprint.getIntAttr(k) → O(1) int[].get()`

- `ViewBlueprint.getIntAttr()` / `getFloatAttr()` / `getBooleanAttr()` hit `packedAttrs` first (O(1) int-array lookup), fall back to SparseArray (O(log N))
- All adapters use typed getters directly — eliminates 8 SparseArray binary searches per view in `ViewPropertyApplyer.applyCommonAttributes`
- `ViewInflator` reads `Attr.VISIBILITY` from packedAttrs instead of flag decoding

### Zero-Allocation Inflation Path
1. `PackedAttributeArray.from(keys, values)` creates int-array-backed store (2 parallel int arrays); uses iterative quicksort
2. `MorphoArena` provides arena-allocated `IntArrayView`/`FloatArrayView` — no per-frame heap allocations
3. `DirectAttributeSetters` uses `Array<(View,Any)->Unit?>` indexed by attrId — no boxing, no `ConcurrentHashMap` overhead, no try-catch in hot path
4. `ViewPropertyApplyer` uses `if` checks instead of `?.let{}` lambdas — saves 9 lambda allocations per attribute pass
5. `ViewInflator` caches default `wrap_content` `LayoutParams` singleton — saves 1 allocation per child with default LPs
6. `ViewAdapter.applyAttribute()` calls `DirectAttributeSetters.apply()` directly — saves ~7-object `ViewBlueprint` allocation per attribute
7. `MoshiStreamingParser` uses pre-sized `ArrayList` instead of `filterNotNull().toMutableList()` — saves 2 intermediate list allocations per node

### Incremental Diff Engine
- `StateDiffEngine` tracks dirty views via open-addressing hash set (`DirtySet`)
- `IncrementalPatchEngine` computes minimal patches between old/new blueprints
- Auto-switches to incremental mode after 10+ attribute updates

### Two-Tier Caching
1. **Memory**: `LruCache<String, DirectMappedBinary>` (16 entries) + blueprint cache cleared on `onTrimMemory`
2. **Disk**: `filesDir/morpho_ir/<key>.mir` — memory-mapped via `mmap()`

### Object Pooling
```
ThreadLocalBuffers (per-thread, no synchronization)
  └─ ViewPool (typed views with transient/clear)
       └─ AdaptiveViewPool (self-tuning based on usage)
            └─ MorphoArena (primitive arrays, arena-allocated)
```

### Server-Driven UI
- `SduiEngine` fetches layouts from remote URLs, caches in memory
- `LayoutVariant` enum enables variant-specific layouts (Tablet, Landscape, DarkMode, Foldable, Compact, Accessibility)

### Security
- `IntegrityChecker`: binary checksum/magic validation
- `LayoutSignVerifier`: cryptographic signature verification on layout payloads

---

## Test Files (5 unit + 2 instrumented + 4 fixture = ~460 lines)

| File | Lines | Purpose |
|---|---|---|
| `MorphoParserTest.kt` | 61 | Parser + compiler integration test (JSON → LayoutNode → ViewBlueprint) |
| `BinaryIRTest.kt` | 53 | Binary IR save/load round-trip test |
| `ArchitectureOptimizationTest.kt` | 73 | Tests bit-packed flags, RenderThreadDispatcher coalescing |
| `ViewStateTest.kt` | 65 | Tests TextView/CheckBox serializer round-trips |
| `MorphoProcessorTest.kt` | 105 | KSP CodeGenerator/KSPLogger interface compliance tests |
| `ViewPropertyApplyerTest.kt` | 63 | Tests typed getter attr application (visibility, alpha, background, padding) |
| `ExampleInstrumentedTest.kt` | 23 | Basic instrumentation smoke test |
| `MorphoBenchmark.kt` | 204 | Macrobenchmark for inflation performance |
| `JavaFixtures.java` (testFixtures) | 19 | Java test view adapters, attribute constants, and color attr for interop testing |
| `JavaTestView.java` (testFixtures) | 30 | Java-side test view with getters/setters for attribute application |
| `JavaTestViewAdapter.java` (testFixtures) | 27 | Java `ViewAdapter` implementation using `@MorphoView` annotation |
| `KotlinFixtures.kt` (testFixtures) | 40 | Kotlin test view adapter, test view, and custom attribute constants |
