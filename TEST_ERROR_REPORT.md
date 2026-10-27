# Morpho — Project Test Report

**Date:** 2026-10-18
**Environment:** Gradle 9.8.0, JDK 25 (Android Studio JBR), AGP 9.1.1, Kotlin 2.2.10
**Commands run:**
```bash
JAVA_HOME=/home/abdo/android-studio/jbr ./gradlew build
JAVA_HOME=/home/abdo/android-studio/jbr ./gradlew :app:testDebugUnitTest
JAVA_HOME=/home/abdo/android-studio/jbr ./gradlew :ksp-processor:test :morpho-gradle-plugin:test
```

## Result: ❌ BUILD FAILED — 0 tests executed

Tests never ran because **compilation fails first**. The `:app` module is broken in two
separate ways: resource linking (release) and Kotlin compilation (both variants).

| Task | Status |
|---|---|
| `:morpho-gradle-plugin:*` | ✅ OK (no test sources) |
| `:ksp-processor:*` | ✅ OK (no test sources) |
| `:app:verifyReleaseResources` | ❌ FAILED |
| `:app:compileDebugKotlin` | ❌ FAILED (413 errors) |
| `:app:testDebugUnitTest` | ❌ Not reached (compilation failure) |

---

## Error 1 — Missing Android resources (release build) ❌

```
Execution failed for task ':app:verifyReleaseResources'
> Android resource linking failed
  ERROR: AAPT: error: resource style/Theme.MaterialComponents.Light
         (aka com.morpho:style/Theme.MaterialComponents.Light) not found.
```

**Cause:** `app/src/main/res/values/themes.xml` declares
`parent="Theme.MaterialComponents.Light"`, but the `com.google.android.material:material`
library is **never declared in `app/build.gradle.kts`**.

Note: `material` exists in `gradle/libs.versions.toml` (line 97) but is not referenced in
the `dependencies {}` block.

---

## Error 2 — 413 Kotlin compilation errors ❌

Breakdown by error type:

| Type | Count |
|---|---|
| Unresolved reference | 361 |
| `'x' overrides nothing` | 18 |
| Syntax error (`Expecting ','`) | 12 |
| Argument type mismatch | 12 |
| Too many arguments | 6 |
| Redeclaration | 2 |
| Cannot use `T` as reified type parameter | 2 |

### Errors per file

| File | Errors |
|---|---|
| `view/adapter/ViewPropertyApplier.kt` | 58 |
| `view/adapter/ChipAdapter.kt` | 53 |
| `view/adapter/TextInputLayoutAdapter.kt` | 50 |
| `view/adapter/MaterialButtonAdapter.kt` | 37 |
| `view/adapter/CardViewAdapter.kt` | 29 |
| `core/benchmark/ViewBlueprintBenchmark.kt` | 29 |
| `view/adapter/ChipGroupAdapter.kt` | 27 |
| `view/adapter/TabLayoutAdapter.kt` | 26 |
| `view/adapter/FlexboxLayoutAdapter.kt` | 25 |
| `view/adapter/ExtendedFloatingActionButtonAdapter.kt` | 25 |
| `view/adapter/BottomNavigationViewAdapter.kt` | 18 |
| `view/adapter/ViewPropertyApplyer.kt` | 10 |
| `core/inflate/MorphoTags.kt` | 9 |
| `view/adapter/GridViewAdapter.kt` | 4 |
| `view/adapter/GridLayoutAdapter.kt` | 4 |
| `view/adapter/SwitchCompatAdapter.kt` | 3 |
| `view/adapter/RatingBarAdapter.kt` | 2 |
| `view/adapter/ProgressBarAdapter.kt` | 2 |
| `api/IntArrayLruCache.kt` | 2 |

---

## Root causes (5 distinct bugs)

### 🔴 A. Missing Gradle dependencies (~252 errors, ~61%)

The `app/build.gradle.kts` `dependencies {}` block does not include libraries that the
adapters import:

| Missing dependency | Imported as |
|---|---|
| `com.google.android.material:material` | `MaterialButton`, `TextInputLayout`, `TabLayout`, `Chip`, `ChipGroup`, `BottomNavigationView`, `ExtendedFloatingActionButton` |
| `androidx.cardview:cardview` | `androidx.cardview.widget.CardView` |
| `com.google.android.flexbox:flexbox` | `com.google.android.flexbox.FlexboxLayout` |

This also causes the **18 `overrides nothing` errors**: the generic type
`ViewAdapter<MaterialButton>` fails to resolve, so `override fun applyAttributes(view: MaterialButton, …)`
no longer matches `ViewAdapter<T>.applyAttributes(view: T, …)`.

```
MaterialButtonAdapter.kt:14:5 'applyAttributes' overrides nothing. Potential signatures for overriding:
MaterialButtonAdapter.kt:14:40 Unresolved reference 'MaterialButton'.
```

Affected files: `MaterialButtonAdapter`, `TextInputLayoutAdapter`, `TabLayoutAdapter`,
`ChipAdapter`, `ChipGroupAdapter`, `CardViewAdapter`, `BottomNavigationViewAdapter`,
`ExtendedFloatingActionButtonAdapter`, `FlexboxLayoutAdapter`.

### 🔴 B. `Attr` object lost most of its constants (root cause of most unresolved refs)

`app/src/main/java/com/morpho/core/render/MorphoAttributes.kt` currently declares only
**37 `const val`s**, while the sibling backup file `MorphoAttributes.kt.bak` declares
**232**. The file appears to have been accidentally reverted/truncated.

Missing constants referenced by existing code include (120 distinct names):
`ELEVATION`, `FOCUSABLE`, `LONG_CLICKABLE`, `FOREGROUND`, `OVER_SCROLL_MODE`,
`FITS_SYSTEM_WINDOWS`, `CLIP_TO_PADDING`, `CLIP_CHILDREN`, `TRANSITION_NAME`,
`LAYOUT_MARGIN*`, `PADDING_START/END`, `MIN_WIDTH/HEIGHT`, `VISIBLE`,
`NEXT_FOCUS_FORWARD/LEFT/RIGHT`, `CHECKED`, `PROGRESS`, `RATING`, `CORNER_RADIUS`,
`STROKE_*`, `ICON*`, `RIPPLE_COLOR`, `BACKGROUND_TINT`, `GRID_*`, `NUM_COLUMNS`,
`STRETCH_MODE`, `SWITCH_TEXT_ON/OFF`, `BOX_*` (TextInputLayout), `CARD_*`,
`CHIP_*`, `TAB_*`, `FLEX_*`, `FAB_*`, `HELPER_TEXT`, `COUNTER_*`, etc.

Evidence — the new `.bak` contains them:
```
MorphoAttributes.kt       :  37 consts  ← in use
MorphoAttributes.kt.bak   : 232 consts  ← has everything
```

### 🔴 C. Duplicate `ApplyResult` + two near-identical applier classes (8 errors)

Both files exist and both define `ApplyResult`:

- `ViewPropertyApplier.kt` (untracked/new) → `value class ApplyResult(val packed: Long)` + `ApplyResult.of(Int, Int, Int)`
- `ViewPropertyApplyer.kt` (tracked/old) → `data class ApplyResult(updated, skipped, total)`

```
ViewPropertyApplier.kt:275:13 Redeclaration: data class ApplyResult
ViewPropertyApplyer.kt:76:12  Redeclaration: class ApplyResult
ViewPropertyApplyer.kt:51:37  Too many arguments for 'constructor(packed: Long): ApplyResult'
```

Note the filename spelling differs only by one letter (`Applier` vs `Applyer`). Several
adapters call the old class (`TextViewAdapter`, `LinearLayoutAdapter`, `ImageViewAdapter`,
`ScrollViewAdapter` → `ViewPropertyApplyer.applyCommonAttributes`), others call the new one
(`ChipAdapter`, `CardAdapter`, `GridViewAdapter` → `ViewPropertyApplier.applyAll`). One of
the two files must be deleted/merged.

### 🔴 D. `PackedAttributeArray.getDirect*` methods do not exist in Kotlin (13 errors)

`ViewPropertyApplier.kt` calls `packed.getDirect(...)`, `packed.getDirectFloat(...)`.
Those methods exist only inside the native helper in
`app/src/main/cpp/ViewBlueprint.cpp` (`class PackedAttributeArray { jint getDirect(...) }`)
— they are **C++-only**, never exposed as Kotlin/JNI `external` functions.

`app/src/main/java/com/morpho/core/parser/PackedAttributeArray.kt` only has
`getInt`, `getFloat`, `getBoolean`, `getString`, `hasKey`, `toSparseArray`, `from`, `fromSparseArray`.

```
ViewPropertyApplier.kt:68:41  Unresolved reference 'getDirect'.
ViewPropertyApplier.kt:231:48 Unresolved reference 'getDirectFloat'.
```

### 🔴 E. Scala-style string interpolation syntax (12 syntax errors)

`core/benchmark/ViewBlueprintBenchmark.kt` uses `s"…"` (Scala/Python f-string style),
which is invalid Kotlin:

```kotlin
.append(s"getAttr(): ${getAttrTime}ms for $ITERATIONS iterations\n")   // ❌ Syntax error
.append("getAttr(): ${getAttrTime}ms for $ITERATIONS iterations\n")     // ✅ Kotlin
```
Lines 147–160 (12 occurrences). Also `ViewBlueprint.nativeEnabled` on line 160 is unresolved
— no such member exists on `ViewBlueprint`.

---

## Secondary errors (not compile-blocking, but wrong code)

### F. `MorphoTags.kt` — `setTag(Int, Any?)` called with `String` key (9 errors)

```kotlin
private val KEY_BLUEPRINT_ID = "morpho_blueprint_id"   // String
view?.setTag(KEY_BLUEPRINT_ID, blueprintId)            // ❌ setTag requires Int key
```
`View.setTag(int key, Object tag)` needs an `Int` resource-id-style key. Either use the
single-arg `view.tag = …` (with a wrapper object) or define `Int` keys.

### G. `IntArrayLruCache.kt` — reified `T` used in non-inline class (2 errors)

```kotlin
values = arrayOfNulls<T?>(maxEntries)   // ❌ line 29
return arrayOfNulls(0)                  // ❌ line 169
```
`arrayOfNulls` is `reified`, but `IntArrayLruCache<T>` is a plain class. Use
`arrayOfNulls<T>` only inside an `inline fun` with `reified T`, or build the array with
`java.lang.reflect.Array.newInstance` / `arrayOfNulls<Any?>(n) as Array<T?>`.

### H. Stale/backup files polluting the source tree

Untracked files that will be compiled by Gradle (only `.kt` is compiled; `.bak`/`.corrupted`
are ignored by the Kotlin compiler but should be cleaned up):

```
app/src/main/java/com/morpho/view/adapter/ComposeViewAdapter.kt.corrupted
app/src/main/java/com/morpho/view/adapter/ConstraintLayoutAdapter.kt.bak
app/src/main/java/com/morpho/core/dispatch/RenderThreadDispatcher.kt.bak
app/src/main/java/com/morpho/core/parser/ViewBlueprint.kt.bak
app/src/main/java/com/morpho/core/render/MorphoAttributes.kt.bak
app/src/main/java/com/morpho/core/state/IncrementalPatchEngine.kt.bak
app/src/main/java/com/morpho/api/IntArrayLruCache.kt.backup2
```

### I. `ViewBlueprint.kt` uncommitted modification

```diff
-            ?: attrs.size()
+            ?: attrs.size()
+            ?: 0          // ← unreachable elvis (left side is already Int)
```
`attrs.size()` returns non-null `Int`, so `?: 0` is dead code (warning, not error).

---

## Recommended fix order

1. **Add the 3 missing dependencies** to `app/build.gradle.kts` → fixes ~252 errors + the
   release resource error (material also provides `Theme.MaterialComponents.Light`).
   ```kotlin
   implementation(libs.material)   // already in libs.versions.toml
   implementation("androidx.cardview:cardview:1.0.0")
   implementation("com.google.android.flexbox:flexbox:3.0.0")
   ```
2. **Restore `MorphoAttributes.kt` from `MorphoAttributes.kt.bak`** (37 → 232 consts)
   → fixes ~100 more errors.
3. **Delete either `ViewPropertyApplier.kt` or `ViewPropertyApplyer.kt`** and repoint callers.
4. **Add `getDirect`/`getDirectFloat`/`getDirectBoolean`** to Kotlin
   `PackedAttributeArray` (or declare them `external` with matching JNI signatures).
5. **Rewrite the 12 `s"…"` strings** in `ViewBlueprintBenchmark.kt` as plain Kotlin strings;
   remove/replace `ViewBlueprint.nativeEnabled`.
6. **Fix `MorphoTags` keys** (String → Int) and `IntArrayLruCache` reified usage.
7. Re-run: `JAVA_HOME=/home/abdo/android-studio/jbr ./gradlew build :app:testDebugUnitTest`
