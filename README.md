# Morpho — JSON-Driven Android UI Inflation Engine

[![Build Status](https://img.shields.io/badge/build-passing-brightgreen)]()
[![Kotlin](https://img.shields.io/badge/kotlin-2.2.10-blue.svg)]()
[![Android](https://img.shields.io/badge/android-37%2B-green.svg)]()
[![License](https://img.shields.io/badge/license-Apache%202.0-blue.svg)]()

---

## 📖 Overview

**Morpho** is a high-performance Android library that inflates native Android UI from JSON layout descriptors at runtime — **no XML, no `setContentView()`, no recompilation**.

Layouts are:
1. **Parsed** from JSON into an AST (`LayoutNode`)
2. **Compiled** to an optimized `ViewBlueprint` with `PackedAttributeArray` (zero-boxing, O(1) attribute access)
3. **Cached** as compact binary IR (MRPH format) via memory-mapped files
4. **Inflated** to native `View` trees with near-zero allocation

### Key Capabilities

| Feature | Description |
|---------|-------------|
| **Runtime JSON Inflation** | Inflate layouts from assets, network, or strings without XML |
| **Compile-time Code Gen** | KSP processor generates `CompiledAdapters`, `CompiledAttributeSetters`, `CompiledAttrs`, `PrecompiledBlueprints` |
| **Server-Driven UI** | `SduiEngine` fetches layouts from remote servers with variant support (Tablet, DarkMode, Landscape, etc.) |
| **Data Binding** | Full expression language `@{...}` with `Flow`/`StateFlow` reactive binding |
| **Incremental Diff** | `StateDiffEngine` + `IncrementalPatchEngine` for minimal view updates |
| **View Pooling** | `ViewPool` → `AdaptiveViewPool` → `MorphoArena` (arena allocator) |
| **Binary IR** | `DirectMappedBinary` via `mmap()` — zero-parse loading |
| **Security** | Layout integrity checking + cryptographic signature verification |
| **Java Interop** | All public APIs `@JvmStatic`; generated code Java-compatible |
| **Compose Integration** | `MorphoComposable` for embedding in Jetpack Compose |

---

## 🏗 Architecture

```
┌─────────────────────────────────────────────────────────────────┐
│                        MORPHO MODULES                           │
├─────────────────┬─────────────────────┬─────────────────────────┤
│     app         │   ksp-processor     │  morpho-gradle-plugin   │
│  (library)      │  (annotation proc)  │    (build plugin)       │
└────────┬────────┴──────────┬───────────┴───────────┬─────────────┘
         │                   │                       │
         ▼                   ▼                       ▼
┌─────────────────────────────────────────────────────────────────┐
│                        CORE ENGINE                               │
│  ┌──────────┐ ┌──────────┐ ┌──────────┐ ┌──────────┐           │
│  │  Parse   │ │ Compile  │ │  Cache   │ │ Inflate  │           │
│  │ (Moshi)  │ │Blueprint │ │ (Binary) │ │ (View)   │           │
│  └──────────┘ └──────────┘ └──────────┘ └──────────┘           │
│        │           │           │           │                    │
│        └───────────┴───────────┴───────────┘                    │
│                          ▼                                       │
│              ┌─────────────────────┐                             │
│              │   View System       │                             │
│              │ (Adapters/Pool/Attr)│                             │
│              └─────────────────────┘                             │
└─────────────────────────────────────────────────────────────────┘
```

### Data Flow: JSON → Inflated View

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
  └─ Compresses attributes → PackedAttributeArray
  └─ Produces ViewBlueprint tree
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
  ├─ ViewPropertyApplier.applyCommonAttributes(view, blueprint)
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

## 📦 Modules

### 1. `app` — Core Library (`com.morpho`)

**113+ Kotlin files, ~10,000 lines** organized into 20 sub-packages:

| Package | Purpose | Key Classes |
|---------|---------|-------------|
| `com.morpho.api` | Public entry point | `Morpho`, `InflateException` |
| `com.morpho.annot` | KSP annotations | `@MorphoView`, `@MorphoAttr` |
| `com.morpho.adapters` | Built-in widget adapters | `WidgetAdapters` |
| `com.morpho.integration` | Activity/Compose integration | `MorphoActivity`, `MorphoDelegate`, `MorphoComposable` |
| `com.morpho.sdui` | Server-driven UI | `SduiEngine`, `LayoutVariant` |
| `com.morpho.core.init` | Initialization facade | `MorphoInitializer` |
| `com.morpho.core.parser` | JSON → LayoutNode → ViewBlueprint | `MoshiStreamingParser`, `BlueprintCompiler`, `PackedAttributeArray` |
| `com.morpho.core.ir` | Binary IR (MRPH format) | `BinaryCompiler`, `DirectMappedBinary`, `IRCacheManager` |
| `com.morpho.core.inflate` | View inflation (modular) | `ViewInflator`, `DirectViewInflation`, `LayoutInflationService`, `InflationConfig` |
| `com.morpho.core.inflation` | Async/pipelined inflation | `AsyncAttributePipeline`, `LayeredInflater`, `MorphoViewStub` |
| `com.morpho.core.render` | Attribute application | `DirectAttributeSetters`, `MorphoAttributes`, `ResourceResolver` |
| `com.morpho.core.pool` | Object pooling | `ViewPool`, `AdaptiveViewPool`, `MorphoArena`, `ThreadLocalBuffers` |
| `com.morpho.core.bind` | Data binding | `BindingExpression`, `ViewDataBinder`, `FlowBinding` |
| `com.morpho.core.state` | State management | `StateDiffEngine`, `IncrementalPatchEngine`, `StateManager` |
| `com.morpho.core.dispatch` | Event dispatch | `ZeroAllocEventDispatcher`, `BatchPropertyApplicator` |
| `com.morpho.core.animation` | Layout animations | `LayoutAnimator`, `ViewAnimator` |
| `com.morpho.core.navigation` | Navigation graph | `NavigationGraph` |
| `com.morpho.core.security` | Security | `IntegrityChecker`, `LayoutSignVerifier` |
| `com.morpho.core.validation` | Validation | `LayoutValidator` |
| `com.morpho.core.view` | Custom views & adapter registry | `MorphoOptimizedViewGroup`, `ViewFactoryRegistry`, `BuiltinAdapters` |
| `com.morpho.view.adapter` | View adapters | `TextViewAdapter`, `ImageViewAdapter`, `RecyclerViewAdapter`, etc. |

### 2. `ksp-processor` — KSP Annotation Processor

Generates 5 compile-time artifacts from `@MorphoView` and `@MorphoAttr` annotations:

| Generated File | Purpose |
|----------------|---------|
| `CompiledAdapters` | `registerAll()` — priority-sorted `batchRegister` |
| `CompiledAttributeSetters` | `registerAll()` — direct property/function setters |
| `CompiledAttrs` | `fromString()` + `nameFor()` pure when-tables, `const val` for custom attrs |
| `PrecompiledBlueprints` | `getBlueprint()`/`getPackedAttrs()` — pre-built `ViewBlueprint` trees |
| `MorphoResources` | Resource ID bridge for `@style/`, `@color/`, `@string/` references |

### 3. `morpho-gradle-plugin` — Gradle Plugin

Configures KSP, adds Morpho dependencies, creates `preprocessLayouts` task for build-time layout compilation, generates `MorphoResources` from XML resources.

---

## 🏛 Modular Architecture (NEW)

Morpho now follows **SOLID principles** with a clean modular architecture separating concerns:

### Core Components

| Component | Class | Responsibility | SRP |
|-----------|-------|----------------|-----|
| **Inflation Logic** | `LayoutInflationService` | All inflation strategies (async, sync, binary, MIR, precompiled) | ✅ Single responsibility |
| **Initialization** | `MorphoInitializer` | Facade for subsystem init (binary cache, precompiled, MIR, RenderNode, memory pressure) | ✅ Facade pattern |
| **Adapter Registry** | `BuiltinAdapters` | 35 built-in adapters in 5 categories with selective registration | ✅ Registry pattern |

### Dependency Flow

```
Morpho (public API)
    │
    ├─► LayoutInflationService (inflation logic)
    │       ├─► MoshiStreamingParser
    │       ├─► BlueprintCompiler
    │       └─► BlueprintCache (LruBlueprintCache)
    │
    ├─► BuiltinAdapters (adapter registration)
    │       └─► ViewFactoryRegistry
    │
    └─► MorphoInitializer (subsystem initialization)
            ├─► IRCacheManager
            ├─► BuiltMirLoader
            ├─► ViewPool
            ├─► RenderNodeFastPath
            └─► MemoryPressureManager
```

### Benefits

- **Testability**: Each component can be mocked independently
- **Maintainability**: Clear separation of concerns
- **Flexibility**: Swap implementations (e.g., custom BlueprintCache)
- **No Circular Dependencies**: Broken via `InflationConfig` companion object
- **Selective Registration**: Use only needed adapters for smaller app size

---

## 🚀 Quick Start

### Installation

**Root `build.gradle.kts`:**
```kotlin
plugins {
    alias(libs.plugins.android.library) apply false
    alias(libs.plugins.kotlin.compose) apply false
    alias(libs.plugins.kotlin.jvm) apply false
    alias(libs.plugins.google.devtools.ksp) apply false
}
```

**`settings.gradle.kts`:**
```kotlin
include(":app")
include(":ksp-processor")
includeBuild("morpho-gradle-plugin")
```

**App module `build.gradle.kts`:**
```kotlin
plugins {
    alias(libs.plugins.android.library)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.google.devtools.ksp)
    id("com.morpho") version "1.0.0"
}

morpho {
    resDir = "${project.projectDir}/src/main/res/values"
    packageName = "com.morpho.generated"
}

ksp {
    arg("module", "morpho")
    arg("generateCompatCompanion", "true")
    arg("allowAllTargets", "true")
    arg("assetsDir", "src/main/assets/layouts")
    arg("projectDir", project.projectDir.absolutePath)
}

dependencies {
    ksp(project(":ksp-processor"))
}
```

### Basic Usage

**1. Initialize Morpho (in Application or Activity):**
```kotlin
class MyApp : Application() {
    override fun onCreate() {
        super.onCreate()
        Morpho.initialize(this)  // Registers all 35 built-in adapters
    }
}
```

**2. Create a JSON Layout (`assets/layouts/login.json`):**
```json
{
  "version": 1,
  "root": {
    "type": "LinearLayout",
    "attributes": {
      "orientation": "vertical",
      "padding": 16,
      "background": "@color/background"
    },
    "children": [
      {
        "type": "TextView",
        "id": "title",
        "attributes": {
          "text": "Welcome",
          "textSize": 24,
          "textColor": "@color/primary",
          "gravity": "center"
        }
      },
      {
        "type": "Button",
        "id": "loginBtn",
        "attributes": {
          "text": "Login",
          "onClick": "onLoginClick"
        }
      }
    ]
  }
}
```

**3. Inflate the Layout:**
```kotlin
// Async (recommended)
Morpho.inflateAsync(
    container = findViewById(R.id.container),
    inputStream = assets.open("layouts/login.json"),
    cacheKey = "login"
) { view ->
    // View is ready
    view.findViewById<Button>("loginBtn").setOnClickListener {
        // Handle login
    }
}

// Sync (for testing/prefetching)
val view = Morpho.inflateSync(container, assets.open("layouts/login.json"), "login")
```

**4. With Data Binding:**
```kotlin
val viewModel = MyViewModel()
Morpho.inflateWithBindings(container, inputStream, "login", viewModel)
```

**Layout with Binding Expressions:**
```json
{
  "root": {
    "type": "TextView",
    "attributes": {
      "text": "@{user.name}",
      "visibility": "@{user.isVisible ? 'visible' : 'gone'}"
    }
  }
}
```

---

## 📁 Project Structure

```
morpho/
├── build.gradle.kts                          # Root build (plugins only)
├── settings.gradle.kts                       # Module declarations
├── gradle.properties                         # JVM args (2048m heap)
├── gradle/libs.versions.toml                 # Version catalog
│
├── app/                                      # Android library module
│   ├── build.gradle.kts                      # App build config
│   ├── proguard-rules.pro                    # ProGuard rules
│   ├── consumer-rules.pro                    # Consumer ProGuard rules
│   ├── src/main/
│   │   ├── AndroidManifest.xml
│   │   ├── assets/layouts/                   # JSON layout files
│   │   │   ├── sample.json
│   │   │   └── sample_login.json
│   │   ├── java/com/morpho/                  # 113+ Kotlin files
│   │   │   ├── api/                          # Public API (Morpho, InflateException)
│   │   │   ├── annot/                        # KSP annotations (@MorphoView, @MorphoAttr)
│   │   │   ├── adapters/                     # Built-in widget adapters (legacy)
│   │   │   ├── integration/                  # Activity/Compose integration
│   │   │   ├── sdui/                         # Server-driven UI
│   │   │   └── core/                         # Core engine (22 sub-packages)
│   │   │       ├── init/                     # Initialization facade (MorphoInitializer)
│   │   │       ├── inflate/                  # Inflation service (LayoutInflationService)
│   │   │       ├── view/                     # Adapter registry (BuiltinAdapters, ViewFactoryRegistry)
│   │   │       └── ...                       # Other core packages (parser, ir, pool, etc.)
│   │   ├── res/                              # Android resources
│   │   └── resources/morpho/schema/          # JSON schema
│   ├── src/test/                             # Unit tests
│   ├── src/androidTest/                      # Instrumented tests
│   │   └── src/testFixtures/                 # Test fixtures (Java + Kotlin)
│
├── ksp-processor/                            # KSP annotation processor
│   ├── build.gradle.kts
│   └── src/main/kotlin/com/morpho/ksp/
│       ├── MorphoProcessor.kt                # Main processor
│       └── generator/                        # Generator implementations
│           ├── CodeGenerator.kt              # Generator interface + data classes
│           ├── CompiledAttrsGenerator.kt
│           ├── CompiledAdaptersGenerator.kt
│           ├── CompiledAttributeSettersGenerator.kt
│           └── PrecompiledBlueprintsGenerator.kt
│
├── morpho-gradle-plugin/                     # Gradle plugin
│   ├── build.gradle.kts
│   └── src/main/kotlin/com/morpho/gradle/
│       └── MorphoGradlePlugin.kt
│
├── docs/
│   ├── API_REFERENCE.md                      # Complete API docs
│   └── OPTIMIZATION_STRATEGIES.md            # Optimization guide
│
├── .github/workflows/                        # GitHub Actions CI/CD
│   └── ci.yml
│
└── graphify-out/                             # Knowledge graph output
```

---

## 🧩 Built-in View Adapters (35 Total)

All adapters are automatically registered when calling `Morpho.initialize(context)`.

### Selective Registration (for smaller app size)

```kotlin
// Register only what you need:
BuiltinAdapters.registerBasicViews()        // 8 adapters
BuiltinAdapters.registerLayoutContainers()  // 8 adapters
BuiltinAdapters.registerMaterialWidgets()   // 8 adapters
BuiltinAdapters.registerLegacyViews()       // 7 adapters
BuiltinAdapters.registerAdditionalWidgets() // 3 adapters

// Or register all 35:
BuiltinAdapters.registerAll(context)
```

### Basic Views
| Adapter | View Type | Key Attributes |
|---------|-----------|----------------|
| `TextViewAdapter` | `TextView` | text, textSize, textColor, gravity, maxLines, fontFamily, hint, lineSpacingExtra |
| `ImageViewAdapter` | `ImageView` | src, scaleType, adjustViewBounds, cropToPadding, maxWidth, maxHeight |
| `ButtonAdapter` | `Button` | text, textColor, background, onClick |
| `ScrollViewAdapter` | `ScrollView` | fillViewport, overScrollMode |
| `FrameLayoutAdapter` | `FrameLayout` | foreground, measureAllChildren |

### Layout Containers
| Adapter | View Type | Key Attributes |
|---------|-----------|----------------|
| `LinearLayoutAdapter` | `LinearLayout` | orientation, gravity, weight, divider, showDividers |
| `ConstraintLayoutAdapter` | `ConstraintLayout` | constraints, bias, chains, dimension ratios |
| `CoordinatorLayoutAdapter` | `CoordinatorLayout` | statusBarBackground |
| `GridLayoutAdapter` | `GridLayout` | columnCount, rowCount, alignmentMode, useDefaultMargins |
| `HorizontalScrollViewAdapter` | `HorizontalScrollView` | fillViewport, overScrollMode |
| `NestedScrollViewAdapter` | `NestedScrollView` | fillViewport, nestedScrollingEnabled |
| `ViewPager2Adapter` | `ViewPager2` | orientation, offscreenPageLimit |
| `ToolbarAdapter` | `Toolbar` | title, subtitle, titleTextColor, navigationIcon, logo |
| `TabLayoutAdapter` | `TabLayout` | tabMode, tabGravity, tabIndicatorColor, tabTextColor |

### Material & Advanced Widgets
| Adapter | View Type | Key Attributes |
|---------|-----------|----------------|
| `CardViewAdapter` | `CardView` | cardCornerRadius, cardElevation, cardBackgroundColor, contentPadding |
| `ChipAdapter` | `Chip` | chipText, chipIcon, chipBackgroundColor, closeIcon, checkedIcon |
| `ChipGroupAdapter` | `ChipGroup` | singleSelection, selectionRequired, singleLine, chipSpacing |
| `MaterialButtonAdapter` | `MaterialButton` | icon, iconGravity, iconTint, cornerRadius, rippleColor |
| `ExtendedFloatingActionButtonAdapter` | `ExtendedFloatingActionButton` | icon, text, fabSize, cornerRadius |
| `BottomNavigationViewAdapter` | `BottomNavigationView` | itemIconTint, itemTextColor, itemRippleColor, labelVisibilityMode |
| `SwitchCompatAdapter` | `SwitchCompat` | switchTextOn, switchTextOff, checked, thumbTint, trackTint |
| `ProgressBarAdapter` | `ProgressBar` | progress, progressMax, indeterminate |

### Legacy & Specialized
| Adapter | View Type | Key Attributes |
|---------|-----------|----------------|
| `ListViewAdapter` | `ListView` | divider, dividerHeight, entries |
| `GridViewAdapter` | `GridView` | numColumns, columnWidth, horizontalSpacing, verticalSpacing, stretchMode |
| `RatingBarAdapter` | `RatingBar` | rating, numStars, stepSize, isIndicator |
| `WebViewAdapter` | `WebView` | javascriptEnabled, loadUrl, userAgent |
| `TextInputLayoutAdapter` | `TextInputLayout` | hint, helperText, errorText, counterEnabled, boxBackgroundMode |
| `ComposeViewAdapter` | `ComposeView` | composeViewFactory, viewCompositionStrategy |
| `MorphoOptimizedViewGroupAdapter` | `MorphoOptimizedViewGroup` | clipChildren, animateLayoutChanges |
| `MorphoTextureViewAdapter` | `MorphoTextureView` | surfaceTextureListener |

### Registering Custom Adapters
```kotlin
@MorphoView(type = "MyCustomView", priority = 10, attrs = ["customAttr"])
class MyCustomViewAdapter : ViewAdapter<MyCustomView> {
    override fun createView(context: Context): MyCustomView = MyCustomView(context)
    
    override fun applyAttribute(view: MyCustomView, attrId: Int, value: Any) {
        when (attrId) {
            CompiledAttrs.CUSTOM_ATTR -> view.setCustomAttr(value as String)
        }
    }
}

// Register manually (if not using KSP)
ViewFactoryRegistry.register("MyCustomView", MyCustomViewAdapter())
```

---

## ⚡ Performance Characteristics

### Pipeline Collapse: Attribute Lookup

| Before (6 stages) | After (2 stages) |
|-------------------|------------------|
| `JSON → LayoutNode → SparseArray → blueprint.getAttr(k) → SparseArray.binarySearch() → box → unbox` | `JSON → PackedAttributeArray → blueprint.getIntAttr(k) → O(1) int[].get()` |

### Zero-Allocation Inflation Path

1. **PackedAttributeArray** — int-array-backed store (2 parallel int arrays); iterative quicksort
2. **MorphoArena** — arena-allocated `IntArrayView`/`FloatArrayView` — no per-frame heap allocations
3. **DirectAttributeSetters** — `Array<(View,Any)->Unit?>` indexed by attrId — no boxing, no `ConcurrentHashMap`, no try-catch in hot path
4. **ViewPropertyApplier** — `if` checks instead of `?.let{}` lambdas — saves 9 lambda allocations per attribute pass
5. **ViewInflator** — caches default `wrap_content` `LayoutParams` singleton
6. **ViewAdapter.applyAttribute()** — calls `DirectAttributeSetters.apply()` directly — saves ~7-object allocation
7. **MoshiStreamingParser** — pre-sized `ArrayList` instead of `filterNotNull().toMutableList()`

### Caching Strategy

| Tier | Implementation | Size |
|------|---------------|------|
| **Memory** | `LruCache<String, DirectMappedBinary>` | 16 entries |
| **Disk** | `filesDir/morpho_ir/<key>.mir` | Unlimited (mmap) |

### Object Pooling Hierarchy

```
ThreadLocalBuffers (per-thread, no sync)
  └─ ViewPool (typed views, LRU eviction)
       └─ AdaptiveViewPool (self-tuning via hit-rate)
            └─ MorphoArena (primitive arrays, bump allocator)
```

---

## 🎯 Key Features Deep Dive

### Server-Driven UI (`SduiEngine`)

```kotlin
val sdui = SduiEngine(context, "https://api.example.com")

// Fetch and inflate with variant support
sdui.inflateRemote(
    path = "home",
    variant = LayoutVariant.Tablet,
    onComplete = { view ->
        container.addView(view)
    }
)

// Preload layouts for offline support
sdui.preload(listOf("home", "profile", "settings"))

// Check metrics
val metrics = sdui.getMetrics()
println("Cache hit rate: ${metrics.hitRate()}")

// Get cache stats
val stats = sdui.getCacheStats()
println("Entries: ${stats.entryCount}, Size: ${stats.totalJsonSizeBytes} bytes")

// Evict expired entries
sdui.evictExpiredEntries()
```

**Layout Variants:** `Default`, `Tablet`, `Landscape`, `DarkMode`, `Foldable`, `Compact`, `Accessibility`

**SduiEngine Features:**
- ETag/Last-Modified conditional requests (304 Not Modified support)
- Exponential backoff retry logic (configurable base delay, max retries)
- Request deduplication (prevents duplicate network calls)
- Comprehensive metrics (cache hits/misses, network requests, retries, bytes)
- Cache statistics (entry count, size, age, hit rate)
- Parallel preload with configurable concurrency (Semaphore-based)
- TTL-based cache eviction

### Data Binding

```kotlin
// Layout JSON
{
  "root": {
    "type": "TextView",
    "attributes": {
      "text": "@{user.name}",
      "textColor": "@{user.isOnline ? '#00FF00' : '#FF0000'}",
      "visibility": "@{user.showProfile ? 'visible' : 'gone'}"
    }
  }
}

// Kotlin
data class User(val name: String, val isOnline: Boolean, val showProfile: Boolean)

val binder = Morpho.inflateWithBindings(container, stream, "profile", User("John", true, true))
// Later - reactive updates:
binder.setBindingVariable("user", User("Jane", false, true))
binder.rebind()
```

**Expression Language Features:**
- Property access: `@{user.name}`
- Method calls: `@{user.getDisplayName()}`
- Conditionals: `@{condition ? 'value1' : 'value2'}`
- Arithmetic: `@{item.price * quantity}`
- String interpolation: `@{"Hello, ${user.name}!"}`
- Null safety: `@{user?.name ?: "Guest"}`
- Collections: `@{items.joinToString(", ")}`

### State Management & Incremental Diff

```kotlin
// Automatic dirty tracking
view.markDirty()
val isDirty = view.isStateDirty()

// Manual diff/patch
val patch = IncrementalPatchEngine.applyIncremental(oldView, newBlueprint, oldBlueprint)
// patch.applied = number of attributes changed
// patch.skipped = number of unchanged attributes

// State synchronization
StateSyncEngine.syncViews(views, newState)
```

### View Pooling

```kotlin
// Configure pooling
ViewPool.configure(PoolConfig(
    defaultSize = 10,
    maxSize = 50,
    enableWarmup = true
))

// Warmup from blueprints
ViewPool.warmupFromBlueprints(context, blueprints, countPerType = 3)

// Get metrics
val metrics = ViewPool.getMetrics()
println("Hit rate: ${metrics.hitRate}")  // 0.0 - 1.0
```

### Binary IR & Direct Mapping

```kotlin
// Save compiled IR to disk
val node = parser.parse(inputStream)
val ir = IREncoder.encode(node)
IRCacheManager.save(context, "layout_key", ir)

// Load via memory mapping (zero-parse)
val directBinary = IRCacheManager.loadDirectMapped(context, "layout_key")
val view = DirectViewInflation.fromMappedBinary(context, directBinary).inflate(0)
```

---

## 🔧 Advanced Configuration

### Morpho Gradle Plugin Extension

```kotlin
morpho {
    resDir = "${project.projectDir}/src/main/res/values"    // Resource directory
    packageName = "com.morpho.generated"                     // Generated code package
    rPackageName = "com.myapp"                               // R class package
    layoutDir = "${project.projectDir}/src/main/assets/layouts"
    enablePreprocessing = true
    enableValidation = true
    minSdk = 24
}
```

### KSP Processor Options

```kotlin
ksp {
    arg("module", "morpho")
    arg("generateCompatCompanion", "true")
    arg("allowAllTargets", "true")
    arg("assetsDir", "src/main/assets/layouts")
    arg("projectDir", project.projectDir.absolutePath)
}
```

### Morpho Runtime Configuration

```kotlin
// Enable/disable features
Morpho.enableBinaryCache = true      // Binary IR caching (default: true)
Morpho.enablePrecompiled = true      // Precompiled blueprints (default: true)
Morpho.enableMirAssets = true        // Load from assets as MIR (default: true)
Morpho.setFallbackEnabled(true)      // Fallback to sync on async failure
Morpho.setBinaryCacheEnabled(false)  // Disable binary cache

// Clear caches
Morpho.clearCache()
IRCacheManager.clearCache(context)
```

---

## 🧪 Testing

### Unit Tests

```bash
./gradlew :app:testDebugUnitTest
```

**Test Files:**
- `MorphoParserTest` — Parser + compiler integration
- `BinaryIRTest` — Binary IR save/load round-trip
- `ArchitectureOptimizationTest` — Bit-packed flags, dispatcher coalescing
- `ViewStateTest` — Serializer round-trips
- `MorphoProcessorTest` — KSP code generator compliance
- `ViewPropertyApplierTest` — Typed getter attribute application

### Instrumented Tests

```bash
./gradlew :app:connectedAndroidTest
```

### Benchmarks

```bash
./gradlew :app:benchmark
```

---

## 📚 Documentation

- **[API Reference](docs/API_REFERENCE.md)** — Complete API documentation
- **[Optimization Strategies](docs/OPTIMIZATION_STRATEGIES.md)** — Performance optimization guide
- **[Project Documentation](PROJECT_DOCUMENTATION.md)** — Detailed architecture & file reference
- **[Performance Audit](PERFORMANCE_AUDIT.md)** — Performance analysis results
- **[Improvement Plan](IMPROVEMENT_PLAN.md)** — Future roadmap

---

## 🤝 Contributing

1. Fork the repository
2. Create a feature branch (`git checkout -b feature/amazing-feature`)
3. Run tests: `./gradlew test`
4. Run lint: `./gradlew lint`
5. Commit changes (`git commit -m 'Add amazing feature'`)
6. Push to branch (`git push origin feature/amazing-feature`)
7. Open a Pull Request

### Code Style

- Kotlin 2.2.10 with `-Xjvm-default=all`
- Follow Android Kotlin Style Guide
- `@JvmStatic` on all public object methods
- `@JvmOverloads` on methods with default parameters

---

## 📄 License

```
Copyright 2024 Morpho Contributors

Licensed under the Apache License, Version 2.0 (the "License");
you may not use this file except in compliance with the License.
You may obtain a copy of the License at

    http://www.apache.org/licenses/LICENSE-2.0

Unless required by applicable law or agreed to in writing, software
distributed under the License is distributed on an "AS IS" BASIS,
WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
See the License for the specific language governing permissions and
limitations under the License.
```

---

## 🙏 Acknowledgments

- **Moshi** — JSON parsing
- **Kotlin Symbol Processing (KSP)** — Annotation processing
- **AndroidX** — Core Android libraries
- **Kotlin Coroutines** — Async operations
- **FlatBuffers** — Binary serialization
- **All contributors** — Issues, PRs, feedback

---

## 📞 Support

- **Issues**: [GitLab Issues](https://gitlab.com/abdoomar43335/morpho/-/issues)
- **Discussions**: [GitLab Discussions](https://gitlab.com/abdoomar43335/morpho/-/discussions)
- **Wiki**: [Project Wiki](https://gitlab.com/abdoomar43335/morpho/-/wikis)

---

*Built with ❤️ for high-performance Android UI development*