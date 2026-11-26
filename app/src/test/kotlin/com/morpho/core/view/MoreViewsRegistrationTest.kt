package com.morpho.core.view

import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment

@RunWith(RobolectricTestRunner::class)
class MoreViewsRegistrationTest {
    @Test fun newMaterialAndAndroidxViewsAreRegistered() {
        ViewFactoryRegistry.clear(); BuiltinAdapters.registerAll(RuntimeEnvironment.getApplication())
        val types = listOf("Slider", "RangeSlider", "DrawerLayout", "NavigationView", "CollapsingToolbarLayout",
            "BottomAppBar", "MaterialSwitch", "LinearProgressIndicator", "CircularProgressIndicator")
        for (t in types) {
            assertTrue("$t not registered", ViewFactoryRegistry.isRegistered(t))
            assertTrue("$t not listed", t in BuiltinAdapters.getRegisteredTypes())
        }
    }
}
