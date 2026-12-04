package com.morpho.core.inflate

import com.morpho.core.parser.BlueprintCompiler
import com.morpho.core.parser.ViewBlueprint
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import org.junit.Assert.assertNotNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment

/** prefetchAll goes through the same parse and generation stamp as prefetch, so its entries are served. */
@RunWith(RobolectricTestRunner::class)
class PrefetchAllTest {
    private class MapCache : BlueprintCache {
        val map = HashMap<String, ViewBlueprint>()

        override fun get(key: String) = map[key]

        override fun put(
            key: String,
            blueprint: ViewBlueprint,
        ) {
            map[key] = blueprint
        }

        override fun contains(key: String) = map.containsKey(key)

        override fun clear() = map.clear()
    }

    @Test
    fun `prefetched layouts are served from the cache`() {
        val service = LayoutInflationService(BlueprintCompiler(), MapCache(), scope = CoroutineScope(Dispatchers.Unconfined))
        val json = """{"root":{"type":"TextView","id":"a","text":"hi"}}"""
        service.prefetchAll(RuntimeEnvironment.getApplication(), listOf("k1" to json.byteInputStream()))
        val r = service.parseBlueprint(json)
        assertNotNull("parse: " + r.exceptionOrNull()?.toString(), r.getOrNull())
        assertNotNull(service.getCachedBlueprint("k1"))
    }
}
