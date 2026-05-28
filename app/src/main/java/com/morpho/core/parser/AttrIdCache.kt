package com.morpho.core.parser

import com.morpho.core.render.Attr

class AttrIdCache(private val initialCapacity: Int = 256) {
    private val cache = HashMap<String, Int>(initialCapacity)

    fun get(name: String): Int {
        return cache.getOrPut(name) { Attr.fromString(name) }
    }

    fun clear() {
        cache.clear()
    }
}
