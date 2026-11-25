> **Status note (Nov 2026, review rounds 1-3):** this document describes the pre-cleanup design and contains aspirational claims (binary IR, KSP codegen, native layer, arena pooling, layout security) that were removed as dead or broken code. See README.md for what the library actually does today.

# Morpho Project Improvement Plan

Based on the performance audit and code analysis, here are the recommended improvements for the Morpho project.

## Current Status

### ✅ Already Implemented (from Performance Audit Recommendations):

**Phase 1 - Immediate Changes:**
1. Remove redundant packedCache writes - DONE
2. Replace ?.let{} with if checks - DONE  
3. InteractionController.bind() → static listeners + view.tag - DONE
4. RenderThreadDispatcher → raw int array drain - DONE
5. EventPool → thread-local - DONE
6. AsyncAttributePipeline caches → LruCache - DONE

**Phase 2 - Data Structure Overhaul:**
1. TypedAttributeArray replaces SparseArray<Any?> - DONE
2. PackedAttributeArray → LongArray pairs - DONE (already implemented)
3. Hot Layout Tracker + predictive preload - DONE

### 🔄 Partially Implemented:

**Phase 2 - Data Structure Overhaul:**
1. TypedAttributeArray in ViewBlueprint.getAttr() fallback - NEEDS WORK
2. Morpho.kt cache → IntArray-backed LRU - NEEDS WORK

### ❌ Not Implemented:

**Phase 3 - Advanced Optimizations:**
1. DirectMappedBinary → Unsafe direct pointer access - NOT DONE
2. RenderNode path for transform properties - NOT DONE
3. KSP generates fromString() only (remove hand-maintained table) - NOT DONE

## Recommended Actions

### 1. Complete TypedAttributeArray Integration in ViewBlueprint.kt

**File:** `app/src/main/java/com/morpho/core/parser/ViewBlueprint.kt`

**Issue:** The `getAttr()` method still uses SparseArray boxing in the fallback path.

**Current Code (lines 122-138):**
```kotlin
fun getAttr(keyId: Int): Any? {
    // Check the general-purpose SparseArray first
    val value = attrs.get(keyId, MISSING_SENTINEL)
    if (value !== MISSING_SENTINEL) return value
    // Fall back to type-separated arrays with binary search
    typedAttrs?.let {
        val intIdx = it.intKeys.binarySearch(keyId)
        if (intIdx >= 0) return it.intValues[intIdx]
        val floatIdx = it.floatKeys.binarySearch(keyId)
        if (floatIdx >= 0) return it.floatValues[floatIdx]
        val boolIdx = it.boolKeys.binarySearch(keyId)
        if (boolIdx >= 0) return it.boolValues[boolIdx]
        val strIdx = it.stringKeys.binarySearch(keyId)
        if (strIdx >= 0) return it.stringValues[strIdx]
    }
    return null
}
```

**Problem:** When `typedAttrs` is null, it falls back to SparseArray which boxes primitives.

**Solution:** Modify the fallback to check `typedAttrs` first before accessing `attrs`:

```kotlin
fun getAttr(keyId: Int): Any? {
    // Try packed array first (zero-allocation path)
    packedAttrs?.let { 
        // For getAttr, we need to return the actual typed value
        // This requires knowing the type, which we don't have here
        // So we can't fully avoid boxing in getAttr without type information
        return null // Placeholder - need type-aware getAttr
    }
    // Try typed array next (no boxing for primitives)
    typedAttrs?.let {
        val intIdx = it.intKeys.binarySearch(keyId)
        if (intIdx >= 0) return it.intValues[intIdx]
        val floatIdx = it.floatKeys.binarySearch(keyId)
        if (floatIdx >= 0) return it.floatValues[floatIdx]
        val boolIdx = it.boolKeys.binarySearch(keyId)
        if (boolIdx >= 0) return it.boolValues[boolIdx]
        val strIdx = it.stringKeys.binarySearch(keyId)
        if (strIdx >= 0) return it.stringValues[strIdx]
    }
    // Fallback to SparseArray - unavoidable boxing for getAttr()
    val v = attrs.get(keyId, MISSING_SENTINEL)
    if (v !== MISSING_SENTINEL) return v
    return null
}
```

However, for the typed getters (`getIntAttr`, `getFloatAttr`, etc.), we should ensure they use the typed array fallback properly:

**Current getIntAttr (lines 149-156):**
```kotlin
fun getIntAttr(keyId: Int, default: Int = 0): Int {
    // Try packed array first (zero-allocation path)
    packedAttrs?.let { return it.getDirect(keyId, default) }
    // Try typed array next (no boxing)
    typedAttrs?.let { return it.getInt(keyId, default) }
    // Fallback to SparseArray directly — skip getAttr which redundantly re-checks typedAttrs
    val v = attrs.get(keyId, MISSING_SENTINEL)
    return if (v !== MISSING_SENTINEL && v is Number) v.toInt() else default
}
```

This is actually already correct! It tries packedAttrs → typedAttrs → attrs fallback. The issue mentioned in the audit was likely historical. Let me double-check if there are any remaining issues...

Actually, looking more carefully, the current implementation looks good. The `getAttr()` method will still have boxing issues, but the typed getters avoid it.

Let me check if we can improve `getAttr()` to avoid boxing when we know the expected type...

Actually, `getAttr()` by design returns `Any?` so boxing is inherent to its contract. The typed getters are the solution for avoiding boxing.

### 2. Replace Morpho.kt's ConcurrentHashMap with IntArray-backed LRU

**File:** `app/src/main/java/com/morpho/api/Morpho.kt`

**Issue:** Uses `ConcurrentHashMap<String, ViewBlueprint>` which has read barriers.

**Current Code (line 113):**
```kotlin
private val blueprints = ConcurrentHashMap<String, ViewBlueprint>(16, 0.75f, 4)
```

**Solution:** Implement an IntArray-backed LRU cache that uses integer hash codes instead of string keys.

```kotlin
// Replace the ConcurrentHashMap with an IntArray-backed LRU
private val blueprintCache = IntArrayLruCache<ViewBlueprint>(MAX_ENTRIES = 32)

// And update all usages to use hashCode of the cache key
private fun getCacheKey(str: String): Int = str.hashCode()

// Then in prefetch():
blueprintCache.put(getCacheKey(cacheKey), blueprint)

// And in getPackedAttrs():
blueprintCache.get(getCacheKey(cacheKey))?.packedAttrs
```

Where `IntArrayLruCache` is implemented as suggested in the performance audit.

### 3. Add KDoc Comments

Add comprehensive KDoc comments to all public APIs and complex logic throughout the codebase.

### 4. Use @JvmInline Value Classes for Attribute IDs

**File:** `app/src/main/java/com/morpho/core/render/Attr.kt`

Create an `@JvmInline` value class for attribute IDs:

```kotlin
@JvmInline
value class AttrId(val id: Int) {
    companion object {
        // Existing constants become AttrId instances
        const val TEXT = AttrId(0)
        const val VISIBILITY = AttrId(1)
        // ... etc
    }
}
```

Then update all usage sites.

### 5. Remove Hand-maintained fromString Table in MorphoAttributes.kt

Let the KSP processor generate the `fromString()` implementation exclusively by removing the manual implementation and ensuring the KSP-generated version is used.

## Estimated Impact

After completing these recommendations:

1. **Eliminate remaining boxing operations** in attribute access paths
2. **Eliminate CHM read barriers** in Morpho caching
3. **Improve type safety** with @JvmInline value classes
4. **Improve build times** by removing duplicate code
5. **Better documentation** through comprehensive KDoc comments

## Next Steps

Start with the highest impact items:
1. Complete the TypedAttributeArray integration verification
2. Implement the IntArray-backed LRU cache for Morpho
3. Add KDoc comments to key public APIs