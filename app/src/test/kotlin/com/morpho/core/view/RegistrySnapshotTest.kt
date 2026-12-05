package com.morpho.core.view

import android.view.ContextThemeWrapper
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import java.io.File

/**
 * Pins which view types the built-in registration provides and which adapter class and view class each one makes.
 * Moving registrations between modules must not change this list. Regenerate with UPDATE_REGISTRY=1.
 *
 * Re-recorded once, deliberately: CircularRevealRelativeLayout reads SubclassAdapter, not
 * SimpleViewAdapter. The registration in MaterialWidgets registers it with sub(...) around
 * RelativeLayoutAdapter, the same pattern as CircularRevealFrameLayout, GridLayout, LinearLayout and
 * CoordinatorLayout, and that change landed after this snapshot was first taken. The list was stale,
 * not the registry.
 */
@RunWith(RobolectricTestRunner::class)
class RegistrySnapshotTest {
    private val golden = File("src/test/resources/registry.txt")

    @Test fun registeredTypesAreUnchanged() {
        val ctx = ContextThemeWrapper(RuntimeEnvironment.getApplication(), com.google.android.material.R.style.Theme_Material3_DayNight)
        ViewFactoryRegistry.clear()
        BuiltinAdapters.registerAll(ctx)
        val roots = listOf(File("src/main/java")) + (File("..").listFiles { f -> f.name.startsWith("morpho-") }?.map { File(it, "src/main/java") } ?: emptyList())
        val names = roots.asSequence().flatMap { it.walkTopDown() }.filter { it.extension == "kt" }
            .flatMap { f -> Regex("\"([A-Z][A-Za-z0-9]{2,})\"").findAll(f.readText()).map { it.groupValues[1] } }.toSortedSet()
        val lines = names.filter { ViewFactoryRegistry.isRegistered(it) }.map { n ->
            val a = ViewFactoryRegistry.getAdapter(n)!!
            val v = try { a.createView(ctx).javaClass.name } catch (e: Throwable) { "creation-failed" }
            "$n ${a.javaClass.simpleName} $v"
        }
        val text = lines.joinToString("\n") + "\n"
        if (System.getenv("UPDATE_REGISTRY") == "1") golden.writeText(text)
        assertEquals(golden.readText(), text)
    }
}
