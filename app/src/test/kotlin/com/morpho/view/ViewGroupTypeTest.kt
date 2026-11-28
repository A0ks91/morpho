package com.morpho.view

import com.morpho.core.view.BuiltinAdapters
import com.morpho.core.view.ViewFactoryRegistry
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class ViewGroupTypeTest {
    @Test fun abstractViewGroupTypeIsRegisteredAsAContainer() {
        ViewFactoryRegistry.clear()
        BuiltinAdapters.registerAll(org.robolectric.RuntimeEnvironment.getApplication())
        val a = ViewFactoryRegistry.getAdapter("ViewGroup")
        assertNotNull(a)
        assertTrue(a is com.morpho.view.adapter.FrameLayoutAdapter)
    }
}
