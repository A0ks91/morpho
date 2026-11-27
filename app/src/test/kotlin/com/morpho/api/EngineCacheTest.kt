package com.morpho.api

import android.content.Context
import android.widget.FrameLayout
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment

/**
 * One blueprint cache backs inflation and reads (review round 4 F15):
 * getCachedBlueprint must see what inflate cached, and clearCache must clear it.
 */
@RunWith(RobolectricTestRunner::class)
class EngineCacheTest {

    private lateinit var context: Context

    @Before fun setUp() {
        context = RuntimeEnvironment.getApplication()
        Morpho.initialize(context)
    }

    @Test
    fun inflatedLayoutIsReadableFromCache() {
        val engine = MorphoEngine()
        val container = FrameLayout(context)
        val json = """{"version":1,"root":{"type":"TextView"}}"""
        val result = engine.inflateSync(container, json.byteInputStream(), "k-cache")
        assertTrue(result.isSuccess)
        assertNotNull(engine.getCachedBlueprint("k-cache"))
    }

    @Test
    fun clearCacheDropsInflatedLayouts() {
        val engine = MorphoEngine()
        val container = FrameLayout(context)
        val json = """{"version":1,"root":{"type":"TextView"}}"""
        engine.inflateSync(container, json.byteInputStream(), "k-clear")
        assertNotNull(engine.getCachedBlueprint("k-clear"))
        engine.clearCache()
        assertNull(engine.getCachedBlueprint("k-clear"))
    }

    @Test
    fun bindingInflationSharesTheSameCache() {
        val engine = MorphoEngine()
        val container = FrameLayout(context)
        val json = """{"version":1,"root":{"type":"TextView"}}"""
        val result = engine.inflateWithBindings(container, json.byteInputStream(), "k-bind")
        assertTrue(result.isSuccess)
        assertNotNull(engine.getCachedBlueprint("k-bind"))
    }
}
