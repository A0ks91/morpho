package com.morpho.core.resource

import com.morpho.core.render.ResourceLookup
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment

@RunWith(RobolectricTestRunner::class)
class ResourcesBridgeTest {
    private val ctx get() = RuntimeEnvironment.getApplication()
    private val fallback = ResourceLookup { _, _, _ -> 99 }

    @Test fun bridgeAnswersKnownNames() {
        val bridge = ResourcesBridge { t, n -> if (t == ResourcesTypes.COLOR && n == "brand") 7 else 0 }
        assertEquals(7, bridge.asLookup(fallback).id(ctx, "color", "brand"))
    }

    @Test fun unknownNamesAndTypesFallBack() {
        val bridge = ResourcesBridge { _, _ -> 0 }
        val l = bridge.asLookup(fallback)
        assertEquals(99, l.id(ctx, "color", "missing"))
        assertEquals(99, l.id(ctx, "xml", "whatever"))
    }
}
