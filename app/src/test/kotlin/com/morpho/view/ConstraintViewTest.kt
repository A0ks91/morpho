package com.morpho.view

import android.view.View
import androidx.constraintlayout.widget.ConstraintLayout
import com.morpho.core.inflate.ViewInflator
import com.morpho.core.parser.BlueprintCompiler
import com.morpho.core.parser.MoshiStreamingParser
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment

/** Real ConstraintLayout measure and layout (the solver is the library's own, pure Java). */
@RunWith(RobolectricTestRunner::class)
class ConstraintViewTest {
    private val ctx = RuntimeEnvironment.getApplication()

    @org.junit.Before fun registerAdapters() {
        com.morpho.core.view.ViewFactoryRegistry.clear(); com.morpho.core.view.BuiltinAdapters.registerAll(ctx)
    }

    private fun build(children: String, w: Int = 400, h: Int = 400): ConstraintLayout {
        val node = MoshiStreamingParser().parse("""{"version":1,"root":{"type":"ConstraintLayout","layoutParams":{"width":"match_parent","height":"match_parent"},"children":[$children]}}""".byteInputStream())
        val v = ViewInflator(ctx).inflate(BlueprintCompiler().compile(node)) as ConstraintLayout
        v.measure(View.MeasureSpec.makeMeasureSpec(w, View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(h, View.MeasureSpec.EXACTLY))
        v.layout(0, 0, w, h)
        return v
    }
    private fun View.byId(root: View, id: String) = root.findViewById<View>(ViewInflator.stableViewId(id))

    private fun box(id: String, lp: String) = """{"type":"View","id":"$id","layoutParams":{$lp}}"""
    private val ends = """"layout_constraintStart_toStartOf":"parent","layout_constraintEnd_toEndOf":"parent","layout_constraintTop_toTopOf":"parent""""

    @Test fun dimensionRatioDerivesHeightFromWidth() {
        val r = build(box("a", """"width":"0dp","height":"0dp","dimensionRatio":"2:1",$ends"""))
        val a = r.byId(r, "a"); assertEquals(400, a.width); assertEquals(200, a.height)
    }

    @Test fun widthPercentIsAFractionOfTheParent() {
        val r = build(box("a", """"width":"0dp","height":"50px","layout_constraintWidth_percent":0.25,$ends"""))
        assertEquals(100, r.byId(r, "a").width)
    }

    @Test fun verticalGuidelineByPercentPositionsAChild() {
        val r = build("""{"type":"Guideline","id":"g","layoutParams":{"orientation":"vertical","guidePercent":0.5,"width":"0dp","height":"0dp"}},""" +
            box("a", """"width":"20px","height":"20px","layout_constraintStart_toEndOf":"g","layout_constraintTop_toTopOf":"parent""""))
        assertEquals(200, r.byId(r, "a").left)
    }

    @Test fun guidelineFromEnd() {
        val r = build("""{"type":"Guideline","id":"g","layoutParams":{"orientation":"horizontal","guideEnd":"100px","width":"0dp","height":"0dp"}},""" +
            box("a", """"width":"20px","height":"20px","layout_constraintTop_toBottomOf":"g","layout_constraintStart_toStartOf":"parent""""))
        assertEquals(300, r.byId(r, "a").top)
    }

    @Test fun packedChainCentersTheGroup() {
        val a = box("a", """"width":"50px","height":"50px","layout_constraintStart_toStartOf":"parent","layout_constraintEnd_toStartOf":"@id/b","layout_constraintHorizontal_chainStyle":"packed","layout_constraintTop_toTopOf":"parent"""")
        val b = box("b", """"width":"50px","height":"50px","layout_constraintStart_toEndOf":"@id/a","layout_constraintEnd_toEndOf":"parent","layout_constraintTop_toTopOf":"parent"""")
        val r = build("$a,$b")
        assertEquals(150, r.byId(r, "a").left); assertEquals(200, r.byId(r, "b").left)
    }

    @Test fun barrierSitsAfterTheWidestReferencedView() {
        val a = box("a", """"width":"60px","height":"20px","layout_constraintStart_toStartOf":"parent","layout_constraintTop_toTopOf":"parent"""")
        val b = box("b", """"width":"100px","height":"20px","layout_constraintStart_toStartOf":"parent","layout_constraintTop_toBottomOf":"@id/a"""")
        val bar = """{"type":"Barrier","id":"bar","attributes":{"barrierDirection":"end","referencedIds":"a,b"},"layoutParams":{"width":"wrap_content","height":"wrap_content"}}"""
        val c = box("c", """"width":"10px","height":"10px","layout_constraintStart_toEndOf":"@id/bar","layout_constraintTop_toTopOf":"parent"""")
        val r = build("$a,$b,$bar,$c")
        assertEquals(100, r.byId(r, "c").left)
    }

    @Test fun unknownConstraintKeysNeverCrash() {
        val r = build(box("a", """"width":"10px","height":"10px","layout_constraintBogus_toNowhere":"@id/zzz","layout_constraintStart_toEndOf":"@id/missing""""))
        assertTrue(r.childCount == 1)
    }
}
