package com.morpho.core.view

import android.view.ContextThemeWrapper
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.GridLayout
import android.widget.LinearLayout
import android.widget.RelativeLayout
import com.google.android.flexbox.FlexboxLayout
import com.morpho.core.inflate.LayoutParamsFactory
import com.morpho.core.parser.LayoutParamsBlueprint
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import java.io.File
import java.lang.reflect.Modifier

/**
 * Builds docs/COVERAGE_LAYOUT.md from code and checks each listed layout attribute for real.
 * The keys are read from the layout-param sources (one list per parent type). Each key is then put on a
 * LayoutParamsBlueprint for a real parent view, and the resulting LayoutParams must differ from the one built
 * without it, so a key that is listed but does nothing fails this test. Regenerate with UPDATE_COVERAGE=1.
 */
@RunWith(RobolectricTestRunner::class)
class LayoutParamAttributeTableTest {
    private val golden = File("../docs/COVERAGE_LAYOUT.md")
    private val ctx = ContextThemeWrapper(RuntimeEnvironment.getApplication(), com.google.android.material.R.style.Theme_Material3_DayNight)

    /** Helper keys that only modify another key (guide orientation), so they cannot change the params alone. */
    private val modifiers = setOf("orientation")

    private fun keysIn(source: String, funName: String): Set<String> {
        val start = source.indexOf("fun $funName(")
        require(start >= 0) { "missing $funName" }
        val next = Regex("\\n    (private |public )?fun ").find(source, start + 5)?.range?.first ?: source.length
        val body = source.substring(start, next)
        val out = java.util.TreeSet<String>()
        Regex("e\\[\"(\\w+)\"\\]").findAll(body).forEach { out += it.groupValues[1] }
        Regex("\\b(?:id|px|dflt)\\(\"(\\w+)\"\\)").findAll(body).forEach { out += it.groupValues[1] }
        Regex("\"(\\w+)\" to (?:RelativeLayout)").findAll(body).forEach { out += it.groupValues[1] }
        Regex("spec\\(extras, \"(\\w+)\", \"(\\w+)\"\\)").findAll(body).forEach { out += it.groupValues[1]; out += it.groupValues[2] }
        Regex("\"(\\w+)\" in e").findAll(body).forEach { out += it.groupValues[1] }
        return out
    }

    private fun state(lp: ViewGroup.LayoutParams): String {
        val sb = StringBuilder()
        for (f in lp.javaClass.fields) {
            if (Modifier.isStatic(f.modifiers)) continue
            val v = runCatching { f.get(lp) }.getOrNull()
            sb.append(f.name).append('=').append(if (v is GridLayout.Spec) v.hashCode() else v).append(';')
        }
        for (m in lp.javaClass.methods) {
            if (m.parameterCount != 0 || Modifier.isStatic(m.modifiers) || !(m.name.startsWith("get") || m.name.startsWith("is"))) continue
            if (m.declaringClass == Any::class.java || m.name == "getClass") continue
            val v = runCatching { m.invoke(lp) }.getOrNull()
            sb.append(m.name).append('=').append(if (v is IntArray) v.toList() else v).append(';')
        }
        return sb.toString()
    }

    private val probes: List<Any> = listOf(7, 0.5, "other", "spread", "packed", "chain", "wrap", "percent", "16:9", true, "flex_end", "center", "parent")

    private fun create(parent: ViewGroup, extras: Map<String, Any>?): ViewGroup.LayoutParams =
        LayoutParamsFactory.create(parent, LayoutParamsBlueprint(-2, -2, extras = extras)) { 4242 }

    private fun changes(parent: ViewGroup, key: String): Boolean {
        val base = state(create(parent, null))
        return probes.any { v -> runCatching { state(create(parent, mapOf(key to v))) != base }.getOrDefault(false) }
    }

    @Test fun tableMatchesTheFactoriesAndEveryKeyChangesTheParams() {
        com.morpho.core.view.BuiltinAdapters.registerAll(ctx)
        val core = File("../morpho-xml/src/main/java/com/morpho/core/inflate/LayoutParamsFactory.kt").readText()
        val extra = File("../morpho-extras/src/main/java/com/morpho/view/adapter/ExtrasLayoutParams.kt").readText()
        val relative = keysIn(core, "applyRelative")
        val grid = keysIn(core, "create")
        val flex = keysIn(extra, "applyFlex")
        val constraint = keysIn(extra, "applyConstraints") - modifiers
        val parents: List<Triple<String, ViewGroup, Set<String>>> =
            listOf(
                Triple("RelativeLayout", RelativeLayout(ctx), relative),
                Triple("GridLayout", GridLayout(ctx), grid),
                Triple("FlexboxLayout", FlexboxLayout(ctx), flex),
                Triple("ConstraintLayout", androidx.constraintlayout.widget.ConstraintLayout(ctx), constraint),
            )
        val missing = (relative + grid + flex + constraint + modifiers).filter { it !in com.morpho.core.parser.LayoutKeys.KNOWN }
        assertTrue("LayoutKeys.KNOWN lacks $missing", missing.isEmpty())
        val sb = StringBuilder()
        sb.append("# Layout parameters (`layout_*`) by parent type\n\n")
        sb.append("Generated by `LayoutParamAttributeTableTest` (regenerate with `UPDATE_COVERAGE=1`). The keys are read from the layout-param sources; the test then sets each one on a real parent and fails if the LayoutParams do not change. ")
        sb.append("Names are matched ignoring case, underscores, a `layout_` prefix, a `constraint`/`constrain` prefix and a trailing `Of`, so `layout_constraintTop_toBottomOf` and `topToBottom` are the same key. Targets are view ids (or `parent`).\n\n")
        sb.append("## Every parent type\n\n`width`, `height` and the margins (`margin`, `marginLeft`, `marginTop`, `marginRight`, `marginBottom`, `marginStart`, `marginEnd`, `marginHorizontal`, `marginVertical`) apply to every parent whose params support margins.\n\n")
        sb.append("## LinearLayout\n\n`weight`, `gravity`\n\n## FrameLayout and CoordinatorLayout\n\n`gravity`\n\n")
        val failures = ArrayList<String>()
        for ((name, view, keys) in parents) {
            sb.append("## $name (${keys.size})\n\n").append(keys.joinToString(", ") { "`$it`" }).append("\n\n")
            for (k in keys) if (!changes(view, k)) failures += "$name.$k"
        }
        sb.append("Modifier only (changes nothing on its own): `orientation` on ConstraintLayout guidelines.\n")
        assertTrue("layout keys that change nothing: $failures", failures.isEmpty())
        val text = sb.toString()
        if (System.getenv("UPDATE_COVERAGE") == "1") golden.writeText(text)
        assertEquals(golden.readText(), text)
        // sanity: the typed params still apply on the plain parents
        val lin = create(LinearLayout(ctx), null)
        assertTrue(lin is LinearLayout.LayoutParams && create(FrameLayout(ctx), null) is FrameLayout.LayoutParams)
    }
}
