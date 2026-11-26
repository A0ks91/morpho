package com.morpho.core.render

import android.view.View
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit

@RunWith(RobolectricTestRunner::class)
class DirectAttributeSettersTest {
    @After fun reset() = DirectAttributeSetters.clear()

    @Test fun registerGrowsAndApplies() {
        val seen = mutableListOf<Any>()
        DirectAttributeSetters.register(500) { _, v -> seen += v }
        assertTrue(DirectAttributeSetters.hasSetter(500))
        assertFalse(DirectAttributeSetters.hasSetter(499))
        assertFalse(DirectAttributeSetters.apply(View(RuntimeEnvironment.getApplication()), -1, 1))
        assertTrue(DirectAttributeSetters.apply(View(RuntimeEnvironment.getApplication()), 500, "x"))
        assertEquals(listOf<Any>("x"), seen)
    }

    @Test fun concurrentRegistrationLosesNothing() {
        val pool = Executors.newFixedThreadPool(8)
        (0 until 400).forEach { id -> pool.execute { DirectAttributeSetters.register(id * 3) { _, _ -> } } }
        pool.shutdown(); pool.awaitTermination(10, TimeUnit.SECONDS)
        assertTrue((0 until 400).all { DirectAttributeSetters.hasSetter(it * 3) })
    }
}
