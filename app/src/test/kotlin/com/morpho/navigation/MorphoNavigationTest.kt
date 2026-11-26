package com.morpho.navigation

import android.view.View
import com.morpho.core.events.ActionRegistry
import com.morpho.core.parser.ActionBinding
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment

@RunWith(RobolectricTestRunner::class)
class MorphoNavigationTest {
    private val ctx get() = RuntimeEnvironment.getApplication()

    private fun fire(action: String, target: String?) =
        ActionRegistry.getHandler(action)!!.handle(ctx, View(ctx), ActionBinding(action, target))

    @Test fun navigatesOnlyToAllowedRoutes() {
        val seen = mutableListOf<String>()
        MorphoNavigation.install(setOf("detail")) { _, route -> seen += route }
        fire("navigate", "detail")
        fire("navigate", "admin")
        fire("navigate", null)
        fire("navigate", " ")
        assertEquals(listOf("detail"), seen)
    }

    @Test fun nullAllowListAllowsAnyRouteAndBackIsRegistered() {
        val seen = mutableListOf<String>()
        var backs = 0
        MorphoNavigation.install(null, onBack = { backs++ }) { _, route -> seen += route }
        fire("navigate", "anything")
        fire("back", null)
        assertEquals(listOf("anything"), seen)
        assertEquals(1, backs)
        assertNotNull(ActionRegistry.getHandler("back"))
    }
}
