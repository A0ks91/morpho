package com.morpho.view

import android.content.Context
import android.widget.TextView
import com.morpho.core.inflate.ViewInflator
import com.morpho.core.parser.BlueprintCompiler
import com.morpho.core.parser.LayoutNode
import com.morpho.core.pool.ViewPool
import com.morpho.core.view.BuiltinAdapters
import com.morpho.view.adapter.CustomViews
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment

class Gauge(context: Context) : TextView(context) {
    var max = 0
    var level = 0f
    var unit = ""
    var animated = false
}

@RunWith(RobolectricTestRunner::class)
class CustomViewsTest {
    private lateinit var context: Context

    @Before fun setUp() {
        context = android.view.ContextThemeWrapper(RuntimeEnvironment.getApplication(), com.google.android.material.R.style.Theme_Material3_DayNight)
        BuiltinAdapters.registerAll(context)
        ViewPool.reset()
        // A custom view's attribute names are declared in the build and committed to the catalog, so
        // the test seeds them the way generated code does. Nothing is allocated at runtime.
        listOf("gaugeMax", "gaugeLevel", "gaugeUnit", "gaugeAnimated")
            .forEachIndexed { i, n -> com.morpho.core.render.attrs.CustomAttributes.seed(n, 3100 + i) }
        CustomViews.register("Gauge", { Gauge(it) }) {
            intAttr("gaugeMax", default = 100) { v, x -> v.max = x }
            floatAttr("gaugeLevel", default = 0f) { v, x -> v.level = x }
            stringAttr("gaugeUnit") { v, x -> v.unit = x }
            boolAttr("gaugeAnimated", default = true) { v, x -> v.animated = x }
        }
    }

    @After fun tearDown() {
        CustomViews.unregister("Gauge")
    }

    private fun inflate(attrs: Map<String, Any>) =
        ViewInflator(context).inflate(BlueprintCompiler().compile(LayoutNode(type = "Gauge", attributes = attrs))) as Gauge

    @Test fun customAttributesReachTheCustomView() {
        val g = inflate(mapOf("gaugeMax" to 50, "gaugeLevel" to 0.4f, "gaugeUnit" to "km", "gaugeAnimated" to false))
        assertEquals(50, g.max)
        assertEquals(0.4f, g.level, 0.001f)
        assertEquals("km", g.unit)
        assertEquals(false, g.animated)
    }

    @Test fun leftOutAttributesTakeTheirDefault() {
        val g = inflate(mapOf("gaugeUnit" to "m"))
        assertEquals(100, g.max)
        assertEquals(0f, g.level, 0f)
        assertTrue(g.animated)
    }

    @Test fun aPooledViewDoesNotKeepTheLastScreensValues() {
        val first = inflate(mapOf("gaugeMax" to 7))
        ViewPool.release("Gauge", first)
        val next = ViewPool.acquire(context, "Gauge") as Gauge
        val bp = BlueprintCompiler().compile(LayoutNode(type = "Gauge", attributes = emptyMap()))
        com.morpho.core.view.ViewFactoryRegistry.getAdapter("Gauge")!!.let {
            @Suppress("UNCHECKED_CAST")
            (it as com.morpho.view.adapter.ViewAdapter<android.view.View>).applyAttributes(next, bp)
        }
        assertEquals(100, next.max)
    }
}
