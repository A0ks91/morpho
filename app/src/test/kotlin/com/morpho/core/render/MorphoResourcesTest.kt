package com.morpho.core.render

import org.robolectric.RuntimeEnvironment
import org.junit.After
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class MorphoResourcesTest {
    private val ctx get() = RuntimeEnvironment.getApplication()
    @After fun reset() = MorphoResources.resetLookup()

    @Test fun parsesReferences() {
        val r = MorphoResources.parse("@android:drawable/ic_menu_add")!!
        assertEquals("android", r.pkg); assertEquals("drawable", r.type); assertEquals("ic_menu_add", r.name)
        val l = MorphoResources.parse("@style/Foo")!!
        assertNull(l.pkg); assertEquals("style", l.type)
        assertNull(MorphoResources.parse("#fff")); assertNull(MorphoResources.parse("@x")); assertNull(MorphoResources.parse("@drawable/"))
    }

    @Test fun androidPackageDrawableAndFreshInstances() {
        val a = MorphoResources.drawable(ctx, "@android:drawable/ic_menu_add")
        val b = MorphoResources.drawable(ctx, "@android:drawable/ic_menu_add")
        assertNotNull(a); assertNotSame(a, b)
        assertNull(MorphoResources.drawable(ctx, "@drawable/definitely_missing_xyz"))
    }

    @Test fun customLookupIsUsedAndClearsCache() {
        assertNull(ResourceResolver.resolve(ctx, "@string/hello_x"))
        var asked: Pair<String, String>? = null
        MorphoResources.lookup = ResourceLookup { _, type, name -> asked = type to name; android.R.string.ok }
        val v = ResourceResolver.resolve(ctx, "@string/hello_x")
        assertEquals("string" to "hello_x", asked)
        assertEquals(ctx.getString(android.R.string.ok), v)
    }
}
