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

    @Test fun anyPackageFallsBackToAppPackageAndLookup() {
        // A library package has no resources of its own at run time, so the app package and the lookup answer.
        assertEquals(0, MorphoResources.idOf(ctx, "@com.example.lib:string/nothing_here"))
        MorphoResources.lookup = ResourceLookup { _, _, _ -> android.R.string.ok }
        assertEquals(android.R.string.ok, MorphoResources.idOf(ctx, "@com.example.lib:string/anything"))
        assertEquals(ctx.getString(android.R.string.ok), ResourceResolver.resolve(ctx, "@com.example.lib:string/anything"))
        // @android: never goes to the lookup.
        assertNotEquals(android.R.string.ok, MorphoResources.idOf(ctx, "@android:string/cancel"))
        assertEquals(android.R.string.cancel, MorphoResources.idOf(ctx, "@android:string/cancel"))
    }

    @Test fun themeAttributesResolve() {
        assertEquals(android.R.attr.textColorPrimary, MorphoResources.attrId(ctx, "?android:attr/textColorPrimary"))
        assertEquals(android.R.attr.textColorPrimary, MorphoResources.attrId(ctx, "?android:textColorPrimary"))
        assertEquals(0, MorphoResources.attrId(ctx, "?attr/definitely_missing_xyz"))
        assertEquals(0, MorphoResources.attrId(ctx, "?style/x"))
        assertNull(ResourceResolver.resolve(ctx, "?attr/definitely_missing_xyz"))
        assertNotNull(ResourceResolver.resolve(ctx, "?android:attr/colorAccent"))
    }
}
