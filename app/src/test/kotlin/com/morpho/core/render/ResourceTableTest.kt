package com.morpho.core.render

import com.morpho.core.resource.ResourceTable
import org.junit.After
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment

@RunWith(RobolectricTestRunner::class)
class ResourceTableTest {
    private val ctx get() = RuntimeEnvironment.getApplication()

    @After fun reset() = MorphoResources.resetLookup()

    @Test fun parsesLinesAndSkipsBadOnes() {
        val t = ResourceTable.parse(arrayOf("string hello 7f0b0001\ncolor red 7f060002\nbroken line\nstring bad zz\n", "drawable icon 7f080003"))
        assertEquals(0x7f0b0001, t.id("string", "hello"))
        assertEquals(0x7f060002, t.id("color", "red"))
        assertEquals(0x7f080003, t.id("drawable", "icon"))
        assertEquals(0, t.id("string", "bad"))
        assertEquals(0, t.id("string", "nothing"))
        assertEquals(3, t.size)
    }

    @Test fun libraryNamesResolveFromTableWithAnyPackageAndNoGetIdentifier() {
        MorphoResources.register(ResourceTable.parse(arrayOf("string from_lib ${Integer.toHexString(android.R.string.ok)}")))
        MorphoResources.strict = true
        assertEquals(android.R.string.ok, MorphoResources.idOf(ctx, "@com.some.library:string/from_lib"))
        assertEquals(android.R.string.ok, MorphoResources.idOf(ctx, "@string/from_lib"))
        // strict: unknown names are 0, no getIdentifier fallback
        assertEquals(0, MorphoResources.idOf(ctx, "@string/not_there"))
        assertEquals(0, MorphoResources.idOf(ctx, "@com.some.library:string/not_there"))
    }

    @Test fun androidIdsCoverCommonNamesWithoutLookup() {
        MorphoResources.strict = true
        assertEquals(android.R.string.cancel, MorphoResources.idOf(ctx, "@android:string/cancel"))
        assertEquals(android.R.drawable.ic_menu_add, MorphoResources.idOf(ctx, "@android:drawable/ic_menu_add"))
        assertEquals(android.R.attr.colorAccent, MorphoResources.attrId(ctx, "?android:attr/colorAccent"))
        // a rare framework name is not in the built-in table, so strict gives 0
        assertEquals(0, MorphoResources.idOf(ctx, "@android:string/emptyPhoneNumber"))
        MorphoResources.strict = false
        assertNotEquals(0, MorphoResources.idOf(ctx, "@android:string/emptyPhoneNumber"))
    }

    @Test fun frameworkNamesFromTableWorkInStrictMode() {
        MorphoResources.register(ResourceTable.parse(arrayOf("android:string emptyPhoneNumber 7f0b0042\nandroid:attr colorAccent 1010435")))
        MorphoResources.strict = true
        assertEquals(0x7f0b0042, MorphoResources.idOf(ctx, "@android:string/emptyPhoneNumber"))
        assertEquals(0x1010435, MorphoResources.attrId(ctx, "?android:attr/colorAccent"))
    }
}
