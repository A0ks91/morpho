package com.morpho.core.init

import org.junit.Assert.assertNull
import org.junit.Test

class GeneratedCodeHooksTest {

    @Test
    fun `precompiled lookup returns null when no generated code is present`() {
        // The library's own test classpath has no com.morpho.generated classes.
        assertNull(GeneratedCodeHooks.precompiledBlueprint("anything"))
    }

    @Test
    fun `registerAll is a no-op when no generated code is present`() {
        GeneratedCodeHooks.registerAll()
    }
}
