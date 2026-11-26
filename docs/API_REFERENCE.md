> **Status note (Nov 2026, review rounds 1-3):** this document describes the pre-cleanup design and may contain aspirational claims (binary IR, KSP codegen, native layer, arena pooling, layout security) that were removed as dead or broken code. See README.md for what the library actually does today.

# Morpho UI Framework — API Reference

## Core API

### `Morpho` (com.morpho.api.Morpho)
Main entry point for the Morpho UI framework.

| Method | Description |
|--------|-------------|
| `initialize(context)` | Registers default view adapters and action handlers |
| `inflateAsync(container, inputStream, cacheKey?, onComplete)` | Async layout inflation with skeleton/caching |
| `inflateSync(container, inputStream, cacheKey?)` | Synchronous layout inflation |
| `inflateWithBindings(container, inputStream, cacheKey?, viewModel?)` | Inflation with data binding |
| `inflateWithScope(container, inputStream, scope, cacheKey?)` | Inflation with binding scope |
| `prefetch(context, inputStream, cacheKey)` | Pre-cache a layout in background |
| `prefetchAll(context, inputs)` | Pre-cache multiple layouts |
| `getPackedAttrs(cacheKey)` | Get cached PackedAttributeArray |
| `setViewModel(cacheKey, viewModel)` | Bind a view model |
| `rebind(cacheKey)` | Re-evaluate all bindings |
| `setBindingVariable(cacheKey, name, value)` | Set a binding variable |
| `enableRenderNodeFastPath` | Global switch for the RenderNode fast path (default on; costs nothing until a view opts in) |

### Per-view render caching (`cacheLayer`)

Mark a view that stays visually static with `cacheLayer="true"` to give it a
hardware layer (RenderNode fast path): faster redraws in exchange for one GPU
layer per marked view. Works in every format (XML, JSON, MorphoML, binary),
has to be set per view, and unmarked views are never touched, so the default
is off. Put it on views that do not change; a frequently changing view would
re-record its layer on every change. Recycled views have the layer cleared.

## Parsing & Compilation

### `MoshiStreamingParser`
Streaming JSON parser that produces LayoutNode AST trees.

### `BlueprintCompiler`
Compiles LayoutNode AST into optimized ViewBlueprint + PackedAttributeArray.

### `BinaryCompiler` / `IREncoder` / `IRDecoder`
Binary IR (MRPH format) for ultra-fast cached loading.

### `PackedAttributeArray`
Zero-boxing IntArray-based attribute store. Replaces SparseArray<Any?>.

### `AttrHashIndex`
Minimal perfect hash function for O(1) attribute lookup.

### `LayoutAttributeMatrix`
CSR (Compressed Sparse Row) storage for multi-node attributes.

## View System

### `ViewAdapter<T>`
Interface for creating and applying attributes to views.

| Method | Description |
|--------|-------------|
| `createView(context)` | Create a new view instance |
| `applyAttributes(view, blueprint)` | Apply all attributes from a blueprint |
| `applyAttribute(view, attrId, value)` | Apply a single attribute |
| `reset(view)` | Reset view state before pooling |

### Built-in Adapters
- `TextViewAdapter`, `ButtonAdapter`, `ImageViewAdapter`
- `LinearLayoutAdapter`, `ScrollViewAdapter`, `RecyclerViewAdapter`
- `MorphoOptimizedViewGroupAdapter`, `MorphoTextureViewAdapter`
- `ConstraintLayoutAdapter`

## Data Binding

### `ViewDataBinder`
Two-way data binding engine with `@{...}` expression syntax.

### `BindingExpression`
Expression parser and evaluator for `@{...}` syntax.

### `FlowBinding`
Lifecycle-aware Flow/StateFlow to View binding.

## State Management

### `StateManager`
Central state orchestration with dirty-set diffing.

### `StateDiffEngine`
Optimized incremental view state application.

### `IncrementalPatchEngine`
Delta-only attribute patching for RecyclerView items.

### `StateMachine`
Generic state machine with transition validation and listeners.

## View Pooling

### `ViewPool`
Per-type view recycling with LRU eviction and metrics.

### `AdaptiveViewPool`
Self-tuning pool with hit-rate-based optimal sizing.

### `MorphoArena`
Bump-allocator for zero-GC inflation (64KB pre-allocated arena).

### `ThreadLocalBuffers`
Reusable thread-local buffer cache for hot-path allocations.

## Rendering

### `DirectMappedBinary`
Memory-mapped zero-parse binary format (mmap + cast).

### `NativeEngineBridge`
JNI bridge to C++ native scene graph renderer.

### `HardwareBufferRenderer`
Hardware-accelerated offscreen rendering.

### `BatchPropertyApplicator`
Choreographer-coalesced batch property updates with requestLayout suppression.

## Animation

### `LayoutAnimations`
JSON-defined property animations with transitions, staggering, and coroutine support.

## Navigation

### `NavigationGraph`
Declarative navigation graph with deep linking, back stack, and route matching.

## Server-Driven UI

### `SduiEngine`
Remote layout fetching with caching, variant resolution, and preloading.

### `LayoutVariantResolver`
Screen-size/dark-mode/orientation based layout variant resolution.

## Security

### `IntegrityChecker`
SHA-256 / HMAC-SHA256 layout integrity verification.

### `LayoutSignVerifier`
Cryptographic signature verification for secure layout distribution.

## Performance

### `MorphoProfiler`
Built-in frame timing, allocation tracking, and slow operation detection.

### `MorphoBenchmark`
JUnit benchmark harness for layout inflation and attribute lookup.

## Integration

### `MorphoActivity`
Base activity for simplest integration tier — override `getLayoutSource()` and `getCacheKey()`.

### `MorphoDelegate`
Lifecycle-aware delegate for Compose-ready integration.

### `MorphoComposable`
Compose `@Composable` function for embedding morpho layouts in Compose UI.

## Testing

### `LayoutSnapshot`
Headless bitmap capture and pixel-diff for layout snapshot testing.

## Plugin System

### `PluginSystem`
Plugin registry with lifecycle management and view adapter auto-registration.

### `MorphoPlugin`
Plugin interface with `id`, `version`, `onInitialize`, `viewAdapters()`.

## Internationalization

### `MorphoLocalization`
Locale-aware string bundle system with `String.localize()` extension.

## Validation

### `FormValidator`
Declarative form validation (required, email, min/max length, regex, numeric).

## Gradle Plugin

### `com.morpho` Gradle Plugin
Build-time layout validation, preprocessing, and KSP configuration.

## Optimization Reference

| Optimization | File | Effect |
|---|---|---|
| PackedAttributeArray | `core/parser/PackedAttributeArray.kt` | Zero-boxing, 8 bytes/attr |
| Perfect Hashing (MPHF) | `core/parser/AttrHashIndex.kt` | O(1) ~3ns lookup |
| CSR Storage | `core/parser/LayoutAttributeMatrix.kt` | Single-alloc multi-node |
| Arena Allocator | `core/pool/MorphoArena.kt` | Zero-GC inflation |
| ThreadLocalBuffers | `core/pool/ThreadLocalBuffers.kt` | Zero-alloc hot paths |
| Direct-Map Binary IR | `core/ir/DirectMappedBinary.kt` | mmap + cast, zero parsing |
| Batch Property Applier | `core/dispatch/BatchPropertyApplicator.kt` | requestLayout suppression |
| Template + Delta | `core/parser/ViewBlueprintCloner.kt` | RecyclerView perf |
| Adaptive Pool | `core/pool/AdaptiveViewPool.kt` | Self-tuning pool |
| requestLayout Suppression | `core/dispatch/BatchPropertyApplicator.kt` | Single measure/layout pass |
