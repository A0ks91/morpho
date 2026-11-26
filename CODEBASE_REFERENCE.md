> **Status note (Nov 2026, review rounds 1-3):** this document describes the pre-cleanup design and contains aspirational claims (binary IR, KSP codegen, native layer, arena pooling, layout security) that were removed as dead or broken code. See README.md for what the library actually does today.

# Morpho SDUI Framework — Complete Codebase Reference

> Server-Driven UI (SDUI) library for Android. The server sends JSON describing UI, the client renders it at runtime.

---

## Project Structure

```
morpho/
├── app/                          # Main library module (all source code)
├── ksp-processor/                # Kotlin Symbol Processing (code generation at build time)
├── morpho-gradle-plugin/         # Gradle plugin for build-time tasks
├── settings.gradle.kts           # Module declarations
├── build.gradle.kts              # Root build config
└── app/build.gradle.kts          # App/library dependencies
```

---

## Architecture Overview

```
┌─────────────────────────────────────────────────────┐
│  Client App                                         │
│  ┌─────────────────────────────────────────────┐   │
│  │  Morpho.kt (Main API Facade)               │   │
│  │  inflateAsync() / inflateSync()             │   │
│  └──────────┬──────────────────────┬───────────┘   │
│             │                      │               │
│  ┌──────────▼──────┐  ┌───────────▼───────────┐  │
│  │  Parser Layer   │  │  Render Layer          │  │
│  │  MoshiStreaming │  │  ViewInflator          │  │
│  │  NativeReader   │  │  DirectViewInflation   │  │
│  │  BlueprintCompiler│ │  ViewFactoryRegistry   │  │
│  └──────────┬──────┘  └───────────┬───────────┘  │
│             │                      │               │
│  ┌──────────▼──────────────────────▼───────────┐  │
│  │  Core: Pool, Bind, State, Dispatch, IR      │  │
│  └─────────────────────────────────────────────┘  │
└─────────────────────────────────────────────────────┘
```

---

## The 3-Layer Pipeline

### Layer 1: Parse → ViewBlueprint

**Input**: JSON stream from server
**Output**: `ViewBlueprint` tree (Morpho's intermediate representation)

```json
{
  "version": 1,
  "root": {
    "type": "LinearLayout",
    "id": "root",
    "layoutParams": {"width": "match_parent", "height": "wrap_content"},
    "attributes": {"orientation": "vertical", "padding": "16"},
    "children": [
      {"type": "TextView", "attributes": {"text": "Hello World"}}
    ]
  }
}
```

**How compilation works** (`BlueprintCompiler.compile()`):
1. Walk the `LayoutNode` tree depth-first
2. For each node, convert string attributes like `"text"` → integer `Attr.TEXT` via `Attr.fromString()`
3. Build a `SparseArray<Any?>` of all attributes
4. Optionally pack into `PackedAttributeArray` for O(log n) binary-search access
5. Compute layout params (width/height in pixels from `"match_parent"` / `"wrap_content"` / dp values)
6. Extract interaction bindings (click actions, etc.)

### Layer 2: Cache → Fast Path Decisions

**Multiple cache tiers** (checked in order):

```
1. ConcurrentHashMap<ViewBlueprint>  (in-memory, instant)
2. PrecompiledBlueprints              (build-time generated, zero parse)
3. BuiltMirLoader                     (pre-built MIR assets)
4. DirectMappedBinary                 (memory-mapped binary, O(log n) attr lookup)
5. Standard binary IR                 (byte array decode)
6. Runtime JSON parse                 (slowest path)
```

### Layer 3: Inflate → Android Views

**Two inflation paths**:

1. **Standard**: `ViewInflator.inflate(blueprint)` — creates View objects, applies attributes
2. **Fast path**: `DirectViewInflation.fromMappedBinary()` — reads directly from `DirectMappedBinary`

---

## What Happens When a Developer Uses the Library

### Step 1: Initialization

```kotlin
// Application.onCreate()
Morpho.initialize(this)
```

This does:
1. `CompiledAdapters.registerAll()` — registers KSP-generated adapters
2. `CompiledAttributeSetters.registerAll()` — registers direct setter functions
3. Registers 9 built-in adapters (TextView, LinearLayout, etc.) with `ViewFactoryRegistry`
4. Registers "toast" action with `ActionRegistry`
5. `BuiltMirLoader.init()` — loads pre-built MIR assets
6. `ViewPool.warmupFromBlueprints()` — pre-creates views
7. Registers `MemoryPressureManager` listener
8. Enables `RenderNodeFastPath` if configured

### Step 2: Inflation

```kotlin
Morpho.inflateAsync(container, inputStream, "home_screen") { view ->
    // view is ready
}
```

This does:
1. Check `blueprints["home_screen"]` → if hit, inflate directly from cached blueprint
2. Check `GenBlueprints.getBlueprint("home_screen")` → if hit, inflate precompiled
3. Check `BuiltMirLoader.loadFromAssets(context, "home_screen")` → if hit, inflate
4. Check `IRCacheManager.loadDirectMapped(context, "home_screen")` → if hit, use `DirectViewInflation`
5. Check `IRCacheManager.load(context, "home_screen")` → decode binary, compile, inflate
6. Parse JSON stream → `LayoutNode` → `ViewBlueprint` → inflate → cache

### Step 3: View Inflation (inside `ViewInflator.inflate()`)

For each `ViewBlueprint` node:
1. `resolveThemeContext()` — wrap context if `@style/` theme attribute
2. `ViewPool.acquire(type, id)` — get recycled or new view
3. Fast path: if view already matches blueprint ID and has children → re-apply attributes only
4. `ViewFactoryRegistry.getAdapter(type)` → get adapter
5. `adapter.applyAttributes(view, blueprint)` → set all properties
6. `interactionController.bind(view, blueprint)` → attach click/longClick listeners
7. `AccessibilityInjector.inject(view, blueprint)` → set content descriptions
8. For ViewGroups: recursively inflate children, create typed `LayoutParams`, `addView()`

### Step 4: Attribute Application (inside adapters)

```kotlin
ViewPropertyApplier.applyCommonAttributes(view, blueprint)
// Sets: visibility, alpha, background, padding, margins, width, height
```

Then adapter-specific attributes (e.g., `TextViewAdapter`):
- `textView.text = blueprint.getStringAttr(Attr.TEXT)`
- `textView.setTextColor(blueprint.getIntAttr(Attr.TEXT_COLOR))`
- `textView.textSize = blueprint.getFloatAttr(Attr.TEXT_SIZE)`

### Step 5: Event Handling

When user taps a view:
1. `InteractionController` fires the click listener
2. `EventDispatcher` looks up the `ActionBinding` from `MorphoTags.getInteractionData(view)`
3. `ActionRegistry.getHandler(binding.action)` → gets handler
4. `handler.handle(context, view, binding)` → executes action

### Step 6: Data Binding

```kotlin
val binder = Morpho.getBinder("home_screen")
binder?.setVariable("userName", "Alice")
binder?.rebindAll()
```

This:
1. `BindingScope.setVariable("userName", "Alice")` → stores in `IntArray(128)` + `StringStore`
2. `rebindAll()` → for each bound view, re-evaluates `BindingExpression`
3. `ExpressionEvaluator` evaluates ternary expressions using thread-local `DoubleArray` stack
4. `ViewAdapter.applyAttribute(view, attrId, newValue)` → updates view property

### Step 7: State Persistence

```kotlin
// In MorphoDelegate.onStop():
StateManager.saveState(context, scopeName, rootView)

// In MorphoDelegate.onCreate() after inflation:
StateManager.restoreState(context, scopeName, view)
```

### Step 8: Incremental Patching

```kotlin
Morpho.applyPatch(container, patchJson)
```

This:
1. Parse patch JSON → `ViewBlueprint`
2. `StateDiffEngine.markDirty()` on all existing children
3. For each patch child: if exists → `applyDiff()` (update properties), if new → inflate and add
4. `StateDiffEngine.clearDirty()` on main thread

### Step 9: Cleanup

```kotlin
Morpho.destroy()
```

This:
1. Cancels coroutine scope
2. Clears blueprint cache
3. Clears all binders
4. Resets `isInitialized` flag

---

## Key Data Structures

### ViewBlueprint (the core IR)

```kotlin
class ViewBlueprint(
    val type: String,          // "TextView", "LinearLayout", etc.
    val id: String?,           // optional view ID
    val layoutParams: LayoutParams,
    val attrs: SparseArray<Any?>,           // all attributes (boxed)
    val packedAttrs: PackedAttributeArray?, // compact binary search version
    val typedAttrs: TypedAttributeArray?,   // type-separated version
    val children: List<ViewBlueprint>,
    val interactKeys: IntArray,             // interaction attribute keys
    val interactActions: List<ActionBinding>,// action descriptors
    val accessKeys: IntArray,               // accessibility attribute keys
    val accessValues: Array<String?>,       // accessibility values
    val flags: Int                          // bitmask flags
)
```

### PackedAttributeArray (ultra-fast attribute lookup)

```kotlin
class PackedAttributeArray(private val pairs: LongArray) {
    // Each Long = (key << 32) | (value & 0xFFFFFFFF)
    // Sorted by key → binary search O(log n)

    fun getInt(key: Int): Int      // Extract lower 32 bits
    fun has(key: Int): Boolean     // Binary search
    fun getString(key: Int): String? // Returns null (int-only)
}
```

### TypedAttributeArray (type-separated storage)

```kotlin
class TypedAttributeArray(
    val intKeys: IntArray, val intValues: IntArray,
    val floatKeys: IntArray, val floatValues: FloatArray,
    val stringKeys: IntArray, val stringValues: Array<String?>,
    val boolKeys: IntArray, val boolValues: BooleanArray
)
// Each type bucket sorted independently → binary search within type
```

### LayoutNode (raw parsed tree)

```kotlin
data class LayoutNode(
    val type: String,
    val id: String?,
    val persistence: PersistenceMode,
    val attributes: Map<String, Any>?,     // raw string-keyed attrs
    val layoutParams: Map<String, Any>?,
    val children: List<LayoutNode>?,
    val interaction: Map<String, ActionBinding>?,
    val accessibility: AccessibilityMetadata?,
    val bindings: Map<String, String>?
)
```

---

## Complete File Reference

### Package: `api/` — The Public Entry Point

| File | What It Does | Links To | When Developer Uses It |
|------|-------------|----------|----------------------|
| **`Morpho.kt`** | Main API facade. Singleton. `inflateAsync()`, `inflateSync()`, `inflateWithBindings()`, `prefetch()`, `applyPatch()`, `initialize()`, `destroy()`, `clearCache()`. Maintains `ConcurrentHashMap<String, ViewBlueprint>`. | `ViewInflator`, `BlueprintCompiler`, `MoshiStreamingParser`, `StreamingBlueprintReader`, `NativeBlueprintReader`, `IRCacheManager`, `IREncoder`, `IRDecoder`, `BuiltMirLoader`, `GenBlueprints`, `ViewDataBinder`, `StateDiffEngine`, `ViewPool`, `MemoryPressureManager`, `RenderNodeFastPath`, `IntegrityChecker`, `HotLayoutTracker`, `ActionRegistry`, `CompiledAdapters`, `CompiledAttributeSetters` | `Morpho.initialize(app)` once in `Application.onCreate()`, then `Morpho.inflateAsync(container, inputStream, cacheKey)` |

### Package: `integration/` — Developer Integration Helpers

| File | What It Does | Links To | When Developer Uses It |
|------|-------------|----------|----------------------|
| **`MorphoActivity.kt`** | Abstract base Activity. Override `getLayoutSource()` and `getCacheKey()`. Auto-inflates on `onCreate`. | `MorphoDelegate` | `class MyScreen : MorphoActivity()` |
| **`MorphoDelegate.kt`** | Lifecycle observer. Inflation on `onCreate`, state save on `onStop`, cleanup on `onDestroy`. Works with any Activity/Fragment. | `Morpho.inflateAsync`, `StateManager`, `ViewPool` | `val delegate = MorphoDelegate(this, container, stream, "key"); delegate.bind(this)` |
| **`MorphoComposable.kt`** | Jetpack Compose integration. Three overloads: JSON string, InputStream, or pre-parsed ViewBlueprint. Also `MorphoComposableLazy` with placeholder. | `Morpho.inflateAsync`, `MorphoDelegate`, `ViewInflator` | `MorphoComposable(json = jsonString, modifier = Modifier.fillMaxWidth())` |

### Package: `sdui/` — Remote Layout Fetching

| File | What It Does | Links To | When Developer Uses It |
|------|-------------|----------|----------------------|
| **`SduiEngine.kt`** | Fetches layout JSON from HTTPS server, caches in `ConcurrentHashMap`, inflates. `fetchLayout()`, `inflateRemote()`, `preload()`. Enforces HTTPS, 1MB limit. | `Morpho.inflateAsync`, `SduiHttpClient` | `val engine = SduiEngine(context, "https://api.example.com"); engine.inflateRemote("home_screen") { view -> }` |

### Package: `view/adapter/` — View Creation & Attribute Application

| File | What It Does | Links To |
|------|-------------|----------|
| **`ViewAdapter.kt`** | Interface. `createView(context)`, `applyAttributes(view, blueprint)`, `applyAttribute(view, attrId, value)`, `reset(view)`. | `DirectAttributeSetters`, `MorphoTags` |
| **`TextViewAdapter.kt`** | Creates `TextView`, applies text/textColor/textSize/textStyle/typeface/maxLines/ellipsize. | `ViewPropertyApplier`, `Attr` |
| **`ImageViewAdapter.kt`** | Creates `ImageView`, applies src/scaleType/tint. | `ViewPropertyApplier`, `Attr` |
| **`ButtonAdapter.kt`** | Creates `Button`, applies text/textColor/clickable. | `ViewPropertyApplier` |
| **`LinearLayoutAdapter.kt`** | Creates `LinearLayout`, applies orientation/gravity/weight. | `ViewPropertyApplier` |
| **`ScrollViewAdapter.kt`** | Creates `ScrollView`. | `ViewPropertyApplier` |
| **`RecyclerViewAdapter.kt`** | Creates `RecyclerView` with `SimpleCache` (true LRU via `LinkedHashMap(accessOrder=true)`). | `ViewPropertyApplier` |
| **`ConstraintLayoutAdapter.kt`** | Creates `ConstraintLayout`, applies constraint layout params. | `ViewPropertyApplier` |
| **`MorphoOptimizedViewGroupAdapter.kt`** | Creates optimized `FrameLayout`. | `ViewPropertyApplier` |
| **`MorphoTextureViewAdapter.kt`** | Creates `MorphoTextureView`. | `ViewPropertyApplier` |
| **`ViewPropertyApplier.kt`** | Applies common attributes (visibility, alpha, background, padding, margins, size) to any View. Only sets when value changed. | `Attr`, `ResourceResolver` |

### Package: `view/custom/` — Custom View Support

| File | What It Does | Links To |
|------|-------------|----------|
| **`CustomViewRegistry.kt`** | Registry for user-defined custom views beyond the 9 builtins | `ViewFactoryRegistry` |
| **`MorphoTextureView.kt`** | Custom `TextureView` implementation for video/surface rendering | `MorphoTextureViewAdapter` |

### Package: `core/parser/` — JSON → ViewBlueprint Compilation

| File | What It Does | Links To |
|------|-------------|----------|
| **`ViewBlueprint.kt`** | Core IR data class. Type, id, attrs (3 tiers: `SparseArray`, `TypedAttributeArray`, `PackedAttributeArray`), children, interactions, accessibility, flags. `getIntAttr()`, `getFloatAttr()`, `getBooleanAttr()`, `getStringAttr()`, `hasAttr()`, `deepCopy()`. `@Transient cacheKey`. | `TypedAttributeArray`, `PackedAttributeArray`, `ActionBinding`, `LayoutParamsBlueprint` |
| **`LayoutNode.kt`** | Raw parsed tree. Output of JSON parsing, input to `BlueprintCompiler`. Attrs as `Map<String, Any>`. | `ActionBinding`, `AccessibilityMetadata`, `TouchMode` |
| **`BlueprintCompiler.kt`** | Compiles `LayoutNode` → `ViewBlueprint`. String attrs → integer IDs. Builds `SparseArray`, optionally `TypedAttributeArray`/`PackedAttributeArray`. Computes dp→px. Extracts interactions/accessibility. | `LayoutNode`, `ViewBlueprint`, `Attr`, `TypedAttributeArray`, `PackedAttributeArray`, `AttrIdCache`, `ResourceResolver` |
| **`MoshiStreamingParser.kt`** | SAX-style streaming JSON parser. Produces `LayoutNode` tree. Zero-copy. | `LayoutNode`, `ActionBinding`, `AccessibilityMetadata` |
| **`StreamingBlueprintReader.kt`** | Produces `ViewBlueprint` directly (skips `LayoutNode`). | `ViewBlueprint`, `ActionBinding` |
| **`NativeBlueprintReader.kt`** | JNI-backed parser (calls C++ `morpho-json-parser`). Fastest parse path. | `ViewBlueprint` |
| **`NativeJsonParser.kt`** | Lower-level native JSON parser wrapper | `LayoutNode` |
| **`PackedAttributeArray.kt`** | Compact storage. Key-value packed into `Long` (key<<32 \| value). Sorted, binary search. `LongArray` (no boxing). | None |
| **`TypedAttributeArray.kt`** | Type-separated arrays with binary search. Pre-sized `ArrayList(n)`. | None |
| **`AttrIdCache.kt`** | `HashMap<String, Int>` caching `Attr.fromString()` results | `Attr` |
| **`AttrHashIndex.kt`** | Hash-based index for fast multi-attribute lookup | None |
| **`LayoutParser.kt`** | Higher-level parser wrapping `MoshiStreamingParser` with error recovery | `MoshiStreamingParser`, `LayoutErrorRecovery` |
| **`LayoutErrorRecovery.kt`** | Tolerant JSON parsing, recovers from malformed input | `LayoutNode` |
| **`MorphoBufferReader.kt`** | Binary buffer reader for MRPH format. Varint decoding. | `ViewBlueprint`, `PackedAttributeArray` |
| **`MrphBlueprintReader.kt`** | Reads MRPH binary format → `ViewBlueprint` tree | `MorphoBufferReader`, `ViewBlueprint` |
| **`MrphEncoder.kt`** | Encodes `ViewBlueprint` → MRPH binary. String pool dedup (`HashSet`), `HashMap` pool index, `ThreadLocal` int buffer. | `ViewBlueprint` |
| **`ViewBlueprintCloner.kt`** | Deep-clones `ViewBlueprint` trees | `ViewBlueprint` |
| **`BuiltMirLoader.kt`** | Loads pre-built MIR layout assets from APK assets. `LruCache(32)` bounded. | `ViewBlueprint`, `BlueprintCompiler` |
| **`HotLayoutTracker.kt`** | Tracks access frequency. Sliding window + `ConcurrentHashMap`. Single-pass `getHotKeys()`. | `IRCacheManager`, `BlueprintCompiler`, `ViewTemplateCache` |

### Package: `core/inflate/` — View Inflation

| File | What It Does | Links To |
|------|-------------|----------|
| **`ViewInflator.kt`** | Core inflation engine. Recursive tree walk. Acquires views from `ViewPool`, applies via adapters, binds interactions, injects accessibility, creates typed `LayoutParams`. Contains `MorphoTags` (blueprint ID, interaction data, state checksum on views via `View.setTag()`). | `ViewPool`, `ViewFactoryRegistry`, `InteractionController`, `AccessibilityInjector`, `MorphoResources`, `PersistenceMode` |
| **`DirectViewInflation.kt`** | Fast-path from `DirectMappedBinary`. Skips `ViewBlueprint` intermediate. Reads packed longs directly. | `DirectMappedBinary`, `ViewPool`, `ViewFactoryRegistry` |
| **`RenderNodeFastPath.kt`** | API 29+ optimization. Caches static (no-interaction) view trees as RenderNodes. | `ViewBlueprint.cacheKey` |
| **`PagingInflater.kt`** | Lazy inflation for large lists. Inflates on-demand during scroll. | `ViewInflator`, `ViewBlueprint` |

### Package: `core/inflation/` — Advanced Inflation

| File | What It Does | Links To |
|------|-------------|----------|
| **`AsyncAttributePipeline.kt`** | Parallel attribute resolution using `Dispatchers.Default`. | `ResourceResolver`, `ViewBlueprint` |
| **`LayeredInflater.kt`** | Multi-layer inflation: base + overlay compositing | `ViewInflator`, `ViewBlueprint` |
| **`MorphoViewStub.kt`** | Lazy-loading view stub. Defers inflation. Stream closed in `finally`. | `ViewInflator`, `ViewBlueprint` |
| **`ResolvedAttributeStore.kt`** | Caches resolved attribute values (dp→px, `@string/` → actual) | `ResourceResolver` |

### Package: `core/render/` — Attribute Resolution & Application

| File | What It Does | Links To |
|------|-------------|----------|
| **`MorphoAttributes.kt`** | Integer constants for all attribute IDs. `Attr.TEXT = 1`, `Attr.VISIBILITY = 2`, etc. `Attr.fromString("text")` → int. | None |
| **`DirectAttributeSetters.kt`** | Registry of `(View, Any) -> Unit` setter lambdas indexed by attribute ID. `@Volatile` array, lock-free reads. | `Attr`, `View` |
| **`ResourceResolver.kt`** | Resolves `"16dp"` → Float px, `"#FF0000"` → Int color, `"@string/name"` → String. Thread-safe cache (256). Prefix check before regex. | `android.content.res.Resources` |
| **`LayoutSnapshot.kt`** | Captures view tree state snapshot for comparison | `ViewBlueprint` |

### Package: `core/bind/` — Data Binding

| File | What It Does | Links To |
|------|-------------|----------|
| **`ViewDataBinder.kt`** | Central binding coordinator. Tracks `TextWatcher` per view (prevents leaks). Applies expressions, manages variables, triggers rebind. | `BindingExpression`, `BindingExtractor`, `Bindable`, `ActionRegistry` |
| **`BindingExpression.kt`** | Compiles/evaluates `"expr1 ? expr2 : expr3"`. Stack-based (no recursion). Cached with single `synchronized` lock. | `ExpressionEvaluator`, `Bindable` |
| **`BindingExtractor.kt`** | Parses `"${viewModel.name}"`. Mutable list backtracking O(n). Extracts variable references. | `BindingExpression` |
| **`BindingScope.kt`** | Named variable store. `IntArray(128)` + `LongArray(2)` bitmask. `StringStore` for strings. Implements `Bindable`. | `Attr`, `StringStore`, `Bindable` |
| **`FlowBinding.kt`** | Kotlin `Flow` → Android view property with lifecycle management. `bindText()`, `bindVisibility()`, `bindAlpha()`, `bindState()`. `synchronized(jobLock)`. | `LifecycleOwner`, `Job`, `Flow`, `StateFlow` |
| **`StringStore.kt`** | O(1) direct-indexed `Array<String?>(128)`. Keys bounded 0..127. | None |
| **`ObservableProperty.kt`** | Observable property delegate notifying listeners on change | `Bindable` |
| **`ObservableArrayList.kt`** | Observable `ArrayList` with change notifications | `Bindable` |
| **`ObservableArrayMap.kt`** | Observable `ArrayMap` with change notifications | `Bindable` |

### Package: `core/dispatch/` — Event Dispatching

| File | What It Does | Links To |
|------|-------------|----------|
| **`EventDispatcher.kt`** | Full-featured event system. Action binding resolution, debounce tracking. `WeakReference` keyed by `Long` (identityHashCode). | `ActionRegistry`, `ActionBinding`, `ActionHandler` |
| **`ZeroAllocEventDispatcher.kt`** | Lightweight dispatch. Direct `view.performClick()`/`performLongClick()`. Zero allocation. `EventPool` for `FastEvent` recycling. `EventRouter` for view-scoped routing. `FastEventBus` for topic pub/sub. Local val for `event.type` (prevents stale read). | `View`, `FastEvent`, `EventPool` |
| **`BatchPropertyApplicator.kt`** | Batches view property updates. Reusable collections. | `View` |
| **`RenderThreadDispatcher.kt`** | Dispatches work to Android render thread | `View` |

### Package: `core/events/` — Action System

| File | What It Does | Links To |
|------|-------------|----------|
| **`ActionHandler.kt`** | Interface: `handle(context, view, binding)`. Contains `ToastAction` (built-in "toast"). | `ActionBinding` |
| **`ActionRegistry.kt`** | `ConcurrentHashMap<String, ActionHandler>`. Whitelist model — only registered actions execute. | `ActionHandler` |

### Package: `core/expr/` — Expression Evaluation

| File | What It Does | Links To |
|------|-------------|----------|
| **`ExpressionEvaluator.kt`** | Evaluates ternary/binary expressions. Thread-local primitive `DoubleArray` stack with stack pointer. Zero allocation per call. | `Bindable` |

### Package: `core/ir/` — Binary IR System

| File | What It Does | Links To |
|------|-------------|----------|
| **`DirectMappedBinary.kt`** | Flat byte array + integer offsets. Zero-copy attr lookup. `mmap()` / `mmapFromBytes()`. | `IRCacheManager` |
| **`BinaryCompiler.kt`** | Compiles `LayoutNode` → `DirectMappedBinary` | `LayoutNode`, `DirectMappedBinary` |
| **`IRCacheManager.kt`** | Two-tier cache: `LruCache<DirectMappedBinary>(16)` + `LruCache<ByteArray>(8)`. `saveDirectMapped()` uses `Channels.newChannel` pipe (single-copy). | `DirectMappedBinary`, `IREncoder`, `IRDecoder` |

### Package: `core/state/` — State Management

| File | What It Does | Links To |
|------|-------------|----------|
| **`StateDiffEngine.kt`** | Incremental diffing. `dirtyViews` SparseArray. `shouldSkip()` via `isDirtyOrChild` (single check). `mainHandler` hoisted to class field. | `ViewBlueprint`, `MorphoTags`, `View` |
| **`IncrementalPatchEngine.kt`** | Binary patch format. `synchronized` SparseArrays. | `ViewBlueprint`, `StateDiffEngine` |
| **`StateSyncEngine.kt`** | Compresses/decompresses state streams. `Deflater`/`Inflater` `end()` in `finally`. | `View` |
| **`StateManager.kt`** | High-level: `saveState()`, `restoreState()`, `clearState()` per scope. | `ViewStateRegistry`, `BinaryStatePersistence` |
| **`StateMachine.kt`** | Finite state machine for view lifecycle | `ViewState` |
| **`ViewState.kt`** | Data class: view's persisted state (position, visibility, scroll, text) | None |
| **`ViewStateRegistry.kt`** | `ConcurrentHashMap` storing `ViewState` per view ID | `ViewState` |
| **`BlueprintHotReloader.kt`** | Hot-reloads blueprint changes. `CopyOnWriteArrayList` + `ConcurrentHashMap`. | `ViewBlueprint` |
| **`ChangeTracker.kt`** | Tracks which attributes changed on each view | `View` |
| **`BinaryStatePersistence.kt`** | Serializes/deserializes view state to binary | `ViewState`, `StateManager` |
| **`MorphoSharedMemory.kt`** | Shared memory for cross-process state | `StateManager` |

### Package: `core/pool/` — View & Buffer Pooling

| File | What It Does | Links To |
|------|-------------|----------|
| **`ViewPool.kt`** | Thread-safe view pool. `ConcurrentHashMap<String, TypePoolEntry>`. `ViewQueue` (circular buffer). `persistentPool` + `persistentViewIds` (`ConcurrentHashMap.newKeySet()` for O(1) release). `reset(view)` clears tags/transforms/children. | `ViewFactoryRegistry`, `ViewAdapter` |
| **`AdaptiveViewPool.kt`** | Memory-pressure-aware pool variant | `ViewPool`, `MemoryPressureManager` |
| **`ThreadLocalBuffers.kt`** | Thread-local `ByteBuffer`, `IntArray`, `ByteArray` reuse. `clearAll()` clears in-place. | None |
| **`MorphoArena.kt`** | Arena allocator for batch small-object allocation. Bounds-checked. | None |
| **`MemoryPressureManager.kt`** | Monitors `onTrimMemory()`. Notifies listeners for cache clearing. | `ViewPool`, `IRCacheManager` |

### Package: `core/interaction/` — User Interaction

| File | What It Does | Links To |
|------|-------------|----------|
| **`InteractionController.kt`** | Binds click/longClick/focus listeners based on blueprint interaction data | `EventDispatcher`, `ActionRegistry`, `ViewBlueprint`, `MorphoTags` |
| **`AccessibilityInjector.kt`** | Injects content descriptions, focus navigation, accessibility actions | `ViewBlueprint`, `AccessibilityHelpers` |
| **`AccessibilityHelpers.kt`** | Utility methods for accessibility node info, traversal actions | None |

### Package: `core/animation/` — View Animations

| File | What It Does | Links To |
|------|-------------|----------|
| **`ViewAnimations.kt`** | Property animations (alpha, translation, scale, rotation) | `View` |
| **`LayoutAnimations.kt`** | Layout change animations (add/remove/reorder) | `ViewGroup` |

### Package: `core/security/` — Layout Security

| File | What It Does | Links To |
|------|-------------|----------|
| **`IntegrityChecker.kt`** | HMAC-SHA256. `isConfigured()`, `computeHash(bytes)`. | None |
| **`LayoutSignVerifier.kt`** | Cryptographic layout signature verification | `IntegrityChecker` |

### Package: `core/resource/` — Resource Bridging

| File | What It Does | Links To |
|------|-------------|----------|
| **`ResourcesBridge.kt`** | Bridges server resource references to Android resources | `ResourceResolver`, `MorphoResources` |
| **`ResourcesTypes.kt`** | Constants: `STYLE`, `DRAWABLE`, `STRING`, etc. | None |

### Package: `core/lifecycle/` — Lifecycle Management

| File | What It Does | Links To |
|------|-------------|----------|
| **`PersistenceMode.kt`** | Enum: `TRANSIENT` (normal) vs `PERSISTENT` (survives pool clears) | `ViewBlueprint` |
| **`MultiWindowSupport.kt`** | Handles multi-window/foldable state changes | `StateDiffEngine` |

### Package: `core/navigation/` — Navigation

| File | What It Does | Links To |
|------|-------------|----------|
| **`NavigationGraph.kt`** | Server-driven navigation graph. Routes screen transitions. | `ActionRegistry` |

### Package: `core/validation/` — Layout Validation

| File | What It Does | Links To |
|------|-------------|----------|
| **`LayoutValidator.kt`** | Validates blueprint trees (required attrs, valid types, depth limits) | `ViewBlueprint` |

### Package: `core/util/` — Utilities

| File | What It Does | Links To |
|------|-------------|----------|
| **`LayoutDiffer.kt`** | Computes diffs between two `ViewBlueprint` trees | `ViewBlueprint` |
| **`MorphoAssertions.kt`** | Debug assertion helpers for blueprint validation | `ViewBlueprint` |
| **`SafeLazy.kt`** | Thread-safe lazy delegate handling exceptions | None |
| **`ViewExtensions.kt`** | Kotlin extensions on `View` (dp→px, findParent, etc.) | `View` |

### Package: `core/i18n/` — Internationalization

| File | What It Does | Links To |
|------|-------------|----------|
| **`Localization.kt`** | Server-driven locale: RTL, text direction, locale formatting | `ViewBlueprint`, `ResourceResolver` |

### Package: `core/benchmark/` — Performance Profiling

| File | What It Does | Links To |
|------|-------------|----------|
| **`MorphoProfiler.kt`** | Measures inflation time, parse time, cache hit rate | `Morpho` |

### Package: `core/plugin/` — Plugin System

| File | What It Does | Links To |
|------|-------------|----------|
| **`PluginSystem.kt`** | Extensible plugin architecture. Register custom adapters, actions, parsers. | `ViewFactoryRegistry`, `ActionRegistry` |

### Package: `core/vm/` — ViewModel Integration

| File | What It Does | Links To |
|------|-------------|----------|
| **`MorphoViewModel.kt`** | Base ViewModel. Observable properties, binding support. | `Bindable`, `ObservableProperty` |

### Package: `core/view/` — View Infrastructure

| File | What It Does | Links To |
|------|-------------|----------|
| **`ViewFactoryRegistry.kt`** | Central registry. 9-slot builtin fast-path array + `ConcurrentHashMap`. `getAdapter(type)`. `getAdapterByView(view)` walks class hierarchy. | `ViewAdapter` |
| **`ViewPreMeasurementCache.kt`** | `ConcurrentHashMap<Int, MeasureResult>`. Evicts entries >5s. Single-pass `evictStale()`. | `View` |
| **`MorphoOptimizedViewGroup.kt`** | Custom ViewGroup with skip-measure-if-unchanged optimization | `ViewGroup` |

### Package: `annot/` — Annotations

| File | What It Does | Links To |
|------|-------------|----------|
| **`MorphoAttr.kt`** | `@MorphoAttr` for custom attribute IDs | `Attr` |
| **`LayoutValidation.kt`** | `@LayoutValidation` for compile-time validation | `LayoutValidator` |
| **`AttrType.java`** | Java enum: INT, FLOAT, STRING, BOOL, COLOR, DIMEN | `Attr` |
| **`MorphoView.java`** | Java annotation for morpho-compatible views | `ViewAdapter` |

### Package: `adapters/` — Batch Registration

| File | What It Does | Links To |
|------|-------------|----------|
| **`WidgetAdapters.kt`** | Convenience batch-registration of all built-in adapters | `ViewFactoryRegistry`, all adapters |

### Package: `sample/` — Examples

| File | What It Does | Links To |
|------|-------------|----------|
| **`CustomViews.kt`** | Example custom view implementations | `ViewAdapter`, `ViewFactoryRegistry` |

### Package: `testing/` — Test Helpers

| File | What It Does | Links To |
|------|-------------|----------|
| **`LayoutSnapshot.kt`** | Captures and compares view tree snapshots | `View`, `ViewBlueprint` |

---

## KSP Processor Module

| File | What It Does | Links To |
|------|-------------|----------|
| **`MorphoProcessor.kt`** | KSP annotation processor. Scans `@MorphoView`, `@MorphoAttr`, `@PrecompiledLayout`. Generates: `CompiledAdapters`, `CompiledAttributeSetters`, `PrecompiledBlueprints`, `MorphoResources`. | All `annot/` annotations |

## Gradle Plugin Module

| File | What It Does | Links To |
|------|-------------|----------|
| **`MorphoGradlePlugin.kt`** | Build-time plugin. Triggers KSP, validates layouts, generates resource maps. | `MorphoProcessor` (indirect) |

---

## Native Code (C++)

| File | What It Does |
|------|-------------|
| `morpho-json-parser.cpp` | C++ JSON parser — fastest parse path (called by `NativeBlueprintReader` via JNI) |
| `morpho-bytecode.cpp` + `.h` | Bytecode compiler for expression evaluation |
| `morpho-compiler.cpp` | IR compiler: layout node → binary |
| `morpho-native.cpp` | JNI bridge between Kotlin and C++ |
| `morpho-optimizer.cpp` | Layout tree optimizer (merge, prune, reorder) |
| `morpho-scheduler.cpp` | Frame-synchronized work scheduler |
| `morpho_mmap.cpp` | Memory-mapped file I/O for `DirectMappedBinary` |
| `morpho_renderer.cpp` + `morpho_hardware_renderer.cpp` | Hardware-accelerated rendering |
| `morpho_wasm.cpp` | WebAssembly runtime bridge |
| `morpho-sha256.h` | SHA-256 hash for integrity checking |

---

## Tests

| File | What It Tests |
|------|--------------|
| `DirectMappedBinaryTest.kt` | Binary format encoding/decoding round-trips |
| `AttrHashIndexTest.kt` | Attribute hash index lookups |
| `PackedAttributeArrayTest.kt` | Packed attribute binary search correctness |
| `ViewBlueprintTest.kt` | Blueprint compilation, attribute storage tiers |
| `AdaptiveViewPoolTest.kt` | Memory-pressure-aware pool behavior |
| `MorphoArenaTest.kt` | Arena allocator correctness |
| `ThreadLocalBuffersTest.kt` | Thread-local buffer reuse |
| `ViewPoolTest.kt` | View acquisition, release, pooling |
| `StateDiffEngineTest.kt` | Incremental diff application |

---

## Thread Safety Patterns

| Pattern | Where Used | Why |
|---------|-----------|-----|
| `ConcurrentHashMap` | ViewPool, blueprints, binders, persistentPool | Lock-free reads, concurrent writes |
| `@Volatile` | isInitialized, enableBinaryCache, DirectAttributeSetters.setters | Cross-thread visibility |
| `synchronized(lock)` | StateDiffEngine, FlowBinding, EventDispatcher | Mutually exclusive updates |
| `ThreadLocal` | ExpressionEvaluator stack, MrphEncoder intBuf, ThreadLocalBuffers | Per-thread buffer reuse |
| `AtomicInteger` | PoolMetrics, HotLayoutTracker | Lock-free counters |
| `ConcurrentHashMap.newKeySet()` | ViewPool persistentViewIds | O(1) reverse index |

---

## Developer API Quick Reference

### Initialization
```kotlin
Morpho.initialize(context)  // Call once in Application.onCreate()
```

### Inflation
```kotlin
// Async (recommended)
Morpho.inflateAsync(container, inputStream, "cache_key") { view -> }

// Sync
val result = Morpho.inflateSync(container, inputStream, "cache_key")

// With data binding
Morpho.inflateWithBindings(container, inputStream, "key", viewModel)

// With binding scope
Morpho.inflateWithScope(container, inputStream, scope, "key")

// Prefetch (background cache warming)
Morpho.prefetch(context, inputStream, "cache_key")

// Batch prefetch
Morpho.prefetchAll(context, listOf("key1" to stream1, "key2" to stream2))
```

### Compose Integration
```kotlin
// From JSON string
MorphoComposable(json = jsonString, cacheKey = "my_layout")

// From InputStream
MorphoComposable(inputStream = stream, cacheKey = "my_layout")

// From pre-parsed blueprint
MorphoComposable(blueprint = myBlueprint)

// Lazy with placeholder
MorphoComposableLazy(json = jsonString, placeholder = { CircularProgressIndicator() })
```

### Activity Integration
```kotlin
class MyScreen : MorphoActivity() {
    override fun getLayoutSource(): InputStream = assets.open("layout.json")
    override fun getCacheKey(): String = "my_screen_v1"
}
```

### Delegate Integration
```kotlin
class MyFragment : Fragment() {
    private lateinit var delegate: MorphoDelegate

    override fun onCreateView(...): View {
        val container = FrameLayout(requireContext())
        delegate = MorphoDelegate(requireContext(), container, stream, "key")
        delegate.bind(viewLifecycleOwner)
        return container
    }
}
```

### Data Binding
```kotlin
// Set variable
Morpho.setBindingVariable("key", "userName", "Alice")

// Full rebind
Morpho.rebind("key")

// Get binder
val binder = Morpho.getBinder("key")
```

### Flow Binding
```kotlin
val binding = FlowBinding.create(this)  // LifecycleOwner
binding.bindText(textView, textFlow)
binding.bindVisibility(view, visibilityFlow)
binding.bindAlpha(view, alphaFlow)
binding.bindState(textView, stateFlow)
binding.cancelAll()  // Manual cleanup
```

### Custom Actions
```kotlin
// Implement ActionHandler
class NavigateAction : ActionHandler {
    override fun handle(context: Context, view: View, binding: ActionBinding) {
        val destination = binding.target ?: return
        // Navigate to destination
    }
}

// Register during init
ActionRegistry.register("navigate", NavigateAction())
```

### Custom View Types
```kotlin
class MyWidgetAdapter : ViewAdapter<MyWidget> {
    override fun createView(context: Context) = MyWidget(context)

    override fun applyAttributes(view: MyWidget, blueprint: ViewBlueprint) {
        super.applyAttributes(view, blueprint)  // common attrs
        // type-specific attrs
        view.setCustomProp(blueprint.getIntAttr(Attr.CUSTOM_PROP))
    }
}

// Register
ViewFactoryRegistry.register("MyWidget", MyWidgetAdapter())
```

### Server Layout JSON Format
```json
{
  "version": 1,
  "root": {
    "type": "LinearLayout",
    "id": "root",
    "layoutParams": {
      "width": "match_parent",
      "height": "wrap_content",
      "margins": "16dp"
    },
    "attributes": {
      "orientation": "vertical",
      "padding": "16dp",
      "background": "#FFFFFF"
    },
    "interaction": {
      "onClick": {
        "action": "navigate",
        "target": "detail_screen"
      }
    },
    "accessibility": {
      "contentDescription": "Main container"
    },
    "children": [
      {
        "type": "TextView",
        "attributes": {
          "text": "@string/welcome",
          "textSize": "24sp",
          "textColor": "#333333"
        }
      },
      {
        "type": "Button",
        "attributes": {
          "text": "Click Me",
          "background": "@color/primary"
        },
        "interaction": {
          "onClick": {
            "action": "toast",
            "target": "Hello World!"
          }
        }
      }
    ]
  }
}
```

### Resource References
| Format | Example | Resolves To |
|--------|---------|-------------|
| Dimension literal | `"16dp"`, `"1.5sp"`, `"120px"` | Float (pixels) |
| Color hex | `"#FF0000"`, `"#F00"`, `"#80FF0000"` | Int (Color) |
| String resource | `"@string/app_name"` | String |
| Dimension resource | `"@dimen/margin_large"` | Float (pixels) |
| Color resource | `"@color/primary"` | Int (Color) |
| Integer resource | `"@integer/max_items"` | Int |
| Boolean resource | `"@bool/is_tablet"` | Boolean |
| Style theme | `"@style/MyTheme"` | ContextThemeWrapper |

---

## Performance Optimizations Applied

1. **Primitive arrays over boxed**: `LongArray` instead of `Array<Long>`, `IntArray` instead of `List<Int>`
2. **Pre-size collections**: `ArrayList(n)` when size known
3. **O(1) lookups replace O(n)**: Direct-indexed arrays, `ConcurrentHashMap.newKeySet()` reverse index
4. **Eliminate intermediate allocations**: Channels pipe instead of triple copy, single-pass filtering
5. **Thread-local buffers**: Reuse `ByteBuffer` / `DoubleArray` per thread
6. **True LRU**: `LinkedHashMap(accessOrder=true)` for `RecyclerViewAdapter.SimpleCache`
7. **Skip redundant work**: `isDirtyOrChild` subsumes `isDirty`, skip `toSparseArray()` when packed attrs exist
8. **Cache hit on rebind**: If view already matches blueprint ID, re-apply attributes without rebuilding children
9. **Builtin fast-path array**: 9 most common types use array index (O(1)) instead of HashMap lookup
10. **String pool dedup**: `HashSet<String>` for O(1) dedup in `MrphEncoder`

---

## File Count Summary

| Category | Count |
|----------|-------|
| Kotlin source files | 98 |
| Java source files | 2 |
| KSP processor files | 1 |
| Gradle plugin files | 1 |
| Build scripts | 5 |
| Test files | 9 |
| C++ source files | 11 |
| **Total source files** | **~127** |
