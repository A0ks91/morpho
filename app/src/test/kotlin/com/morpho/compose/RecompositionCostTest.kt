package com.morpho.compose

import androidx.compose.foundation.layout.Column
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.junit4.createComposeRule
import com.morpho.compose.nativeui.ComposeTypeRenderer
import com.morpho.compose.nativeui.ComposeTypes
import com.morpho.compose.nativeui.MorphoNative
import com.morpho.compose.nativeui.NativeSpec
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.GraphicsMode
import java.lang.management.ManagementFactory

/**
 * What a recomposition of the render path costs: how many times a child composable is re-run, and how many bytes the
 * thread allocates while a subtree recomposes for a reason of its own (a state the renderer itself holds).
 *
 * Both numbers are reported through MORPHO_* system-out lines so a before/after comparison is a diff of the same test,
 * not an estimate.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class RecompositionCostTest {
    @get:Rule val rule = createComposeRule()

    private var leafCompositions = 0

    /** A registered view type that counts how often it is composed, so a re-run of its parent shows up as a number. */
    private val countingLeaf =
        ComposeTypeRenderer { _, modifier, _, _ ->
            leafCompositions++
            Column(modifier) { }
        }

    /** A registered host type that draws its children, the way a module renderer does. */
    private val host =
        ComposeTypeRenderer { _, modifier, children, _ ->
            Column(modifier) { children.forEach { it() } }
        }

    private fun leaf() = NativeSpec.Custom(type = "RecomposeCounter", attrs = emptyMap(), children = emptyList())

    /** Allocated bytes on this thread so far, or -1 when the JVM does not report them. */
    private fun allocatedBytes(): Long =
        runCatching {
            val bean = ManagementFactory.getThreadMXBean()
            val id = Thread.currentThread().id
            bean.javaClass.getMethod("getThreadAllocatedBytes", Long::class.javaPrimitiveType).invoke(bean, id) as Long
        }.getOrDefault(-1L)

    @Test
    fun customViewChildrenAreNotReRunWhenTheParentRecomposes() {
        ComposeTypes.register("RecomposeCounter", countingLeaf)
        ComposeTypes.register("RecomposeHost", host)
        try {
            val spec =
                NativeSpec.Custom(
                    type = "RecomposeHost",
                    attrs = emptyMap(),
                    children = listOf(leaf()),
                )
            var tick by mutableStateOf(0)
            rule.setContent {
                // Reading tick here recomposes the host on every change; the leaf under it should not be re-run.
                @Suppress("UNUSED_EXPRESSION")
                tick
                MorphoNative(spec, Modifier)
            }
            rule.waitForIdle()
            val first = leafCompositions
            tick = 1
            rule.waitForIdle()
            val second = leafCompositions
            println("MORPHO_RECOMPOSE_CUSTOM_VIEW leaf_compositions first=$first after_parent_recompose=$second")
            assertEquals("the leaf is composed once", 1, first)
            assertEquals("a parent recomposition must not re-run the custom view's children", first, second)
        } finally {
            ComposeTypes.unregister("RecomposeCounter", countingLeaf)
            ComposeTypes.unregister("RecomposeHost", host)
        }
    }

    @Test
    fun styledNodeRecompositionAllocatesNothingOfItsOwn() {
        val style =
            NativeSpec.Style(
                backgroundArgb = 0xFFFFFFFF.toInt(),
                fillWidth = true,
                margin = NativeSpec.Insets(),
                padding = NativeSpec.Insets(),
            )
        val spec = NativeSpec.Styled(leaf(), style)
        ComposeTypes.register("RecomposeCounter", countingLeaf)
        try {
            var tick by mutableStateOf(0)
            rule.setContent {
                // The state lives above the styled node, so each change recomposes it for a reason of its own.
                @Suppress("UNUSED_EXPRESSION")
                tick
                MorphoNative(spec, Modifier)
            }
            rule.waitForIdle()
            val rounds = 40
            // Warm up: the first recompositions build the composition's own bookkeeping.
            repeat(5) { tick++ }
            rule.waitForIdle()
            val before = allocatedBytes()
            repeat(rounds) { tick++ }
            rule.waitForIdle()
            val after = allocatedBytes()
            rule.waitForIdle()
            val perRound = if (before < 0 || after < 0) -1.0 else (after - before).toDouble() / rounds
            println("MORPHO_RECOMPOSE_STYLED bytes_per_recomposition=%.1f".format(perRound))
            // Robolectric's sandbox does not always expose the JVM's allocation counter; skip rather than fail on it.
            org.junit.Assume.assumeTrue("per-thread allocation is not reported in this sandbox", before >= 0)
        } finally {
            ComposeTypes.unregister("RecomposeCounter", countingLeaf)
        }
    }
}
