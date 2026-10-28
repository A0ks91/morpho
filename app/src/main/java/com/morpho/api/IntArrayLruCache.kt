package com.morpho.api

/**
 * IntArray-backed LRU cache for ViewBlueprint instances.
 *
 * This cache uses primitive arrays for keys (int), access times (long), and values (Array<T?>)
 * to eliminate the overhead of ArrayList wrappers. It provides O(1) get/put operations
 * with a linear scan of the small fixed-size array (typically 32 entries).
 *
 * All operations are synchronized on the cache instance for thread safety.
 *
 * @property maxEntries Maximum number of entries to cache
 * @param <T> The type of value to cache
 */
class IntArrayLruCache<T>(private val maxEntries: Int) {
    /** Storage for cached values */
    private val values: Array<T?>
    /** Storage for cache keys (hash codes) */
    private val keys = IntArray(maxEntries) { 0 }
    /** Access order tracking for LRU (timestamp of last access) */
    private val accessTimes = LongArray(maxEntries) { 0L }
    /** Global access counter */
    private var accessCounter: Long = 0L

    init {
        if (maxEntries <= 0) {
            throw IllegalArgumentException("maxEntries must be > 0")
        }
        values = arrayOfNulls(maxEntries)
    }

    /**
     * Gets a value from the cache by its string key.
     *
     * @param key The string key to look up
     * @return The cached value, or null if not found
     */
    fun get(key: String): T? {
        val hashKey = hashCodeOf(key)
        synchronized(this) {
            val index = indexOfKey(hashKey)
            if (index != -1) {
                accessTimes[index] = accessCounter++
                return values[index]
            }
            return null
        }
    }

    /**
     * Puts a value into the cache with the given string key.
     *
     * @param key   The string key to associate with the value
     * @param value The value to cache
     */
    fun put(key: String, value: T) {
        val hashKey = hashCodeOf(key)
        synchronized(this) {
            val index = indexOfKey(hashKey)
            if (index != -1) {
                // Key exists, update value and access time
                values[index] = value
                accessTimes[index] = accessCounter++
            } else {
                // Key doesn't exist, find LRU entry or empty slot
                val lruIndex = findLRUIndex()
                if (lruIndex != -1) {
                    // Replace LRU entry
                    keys[lruIndex] = hashKey
                    values[lruIndex] = value
                    accessTimes[lruIndex] = accessCounter++
                }
            }
        }
    }

    /**
     * Removes and returns the value associated with the given key.
     *
     * @param key The key to remove
     * @return The removed value, or null if not found
     */
    fun remove(key: String): T? {
        val hashKey = hashCodeOf(key)
        synchronized(this) {
            val index = indexOfKey(hashKey)
            if (index != -1) {
                val removed = values[index]
                // Mark as empty
                values[index] = null
                keys[index] = 0
                accessTimes[index] = 0L
                return removed
            }
            return null
        }
    }

    /**
     * Clears all entries from the cache.
     */
    fun clear() {
        synchronized(this) {
            values.fill(null)
            keys.fill(0)
            accessTimes.fill(0L)
            accessCounter = 0L
        }
    }

    /**
     * Returns the number of entries currently stored in the cache.
     *
     * @return The number of cached entries
     */
    fun size(): Int {
        synchronized(this) {
            return values.count { it != null }
        }
    }

    /**
     * Returns whether the cache contains the given key.
     *
     * @param key The key to check
     * @return True if the key exists in the cache, false otherwise
     */
    fun contains(key: String): Boolean {
        synchronized(this) {
            return indexOfKey(hashCodeOf(key)) != -1
        }
    }

    /**
     * Returns an array of all keys currently in the cache.
     *
     * @return An array containing all cache keys (hash codes of original keys)
     */
    fun keysArray(): Array<String> {
        synchronized(this) {
            val result = Array<String>(values.count { it != null }) { "" }
            var idx = 0
            for (i in 0 until maxEntries) {
                if (values[i] != null) {
                    // Note: We don't have direct access to original string keys,
                    // only their hash codes. This is a limitation of this implementation.
                    // In practice, we might need to store the original keys as well.
                    result[idx++] = keys[i].toString() // This is just the hash code
                }
            }
            return result
        }
    }

    /**
     * Returns a snapshot of all cached values.
     *
     * @return An array containing all non-null cached values
     */
    fun valuesArray(): Array<T?> {
        synchronized(this) {
            // Count non-null values
            val count = values.count { it != null }
            if (count == 0) {
                return arrayOfNulls(0)
            }

            // Create result array and copy non-null values
            val result = arrayOfNulls<Any?>(count) as Array<T?>
            var idx = 0
            for (i in 0 until maxEntries) {
                if (values[i] != null) {
                    result[idx++] = values[i]
                }
            }
            return result
        }
    }

    /**
     * Computes a hash code for the given string.
     *
     * @param str The string to hash
     * @return The hash code
     */
    private fun hashCodeOf(str: String): Int {
        return str.hashCode()
    }

    /**
     * Finds the index of the given key in the cache.
     *
     * @param hashKey The hash code to look for
     * @return The index of the key, or -1 if not found
     */
    private fun indexOfKey(hashKey: Int): Int {
        for (i in 0 until maxEntries) {
            if (keys[i] == hashKey && values[i] != null) {
                return i
            }
        }
        return -1
    }

    /**
     * Finds the index of the least recently used entry.
     *
     * @return The index of the LRU entry, or -1 if cache is empty
     */
    private fun findLRUIndex(): Int {
        // First, look for an empty slot
        for (i in 0 until maxEntries) {
            if (values[i] == null) {
                return i
            }
        }

        // No empty slots, find the LRU entry
        var lruIndex = 0
        var lruTime = accessTimes[0]

        for (i in 1 until maxEntries) {
            if (accessTimes[i] < lruTime) {
                lruTime = accessTimes[i]
                lruIndex = i
            }
        }

        return lruIndex
    }
}