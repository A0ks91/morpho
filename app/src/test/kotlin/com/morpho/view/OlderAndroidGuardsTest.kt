package com.morpho.view

import android.view.ContextThemeWrapper
import android.widget.TextView
import com.google.android.material.textfield.TextInputLayout
import com.morpho.core.parser.BlueprintCompiler
import com.morpho.core.parser.MoshiStreamingParser
import com.morpho.core.parser.ViewBlueprint
import com.morpho.core.view.BuiltinAdapters
import com.morpho.view.adapter.FamilyAttrs
import com.morpho.view.adapter.textSnapshot
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

private fun blueprint(
    type: String,
    attrs: String,
): ViewBlueprint = BlueprintCompiler().compile(MoshiStreamingParser().parse("""{"version":1,"root":{"type":"$type","attributes":{$attrs}}}""".byteInputStream()))

private const val TEXT_ATTRS =
    "\"autoSizeTextType\":\"uniform\",\"autoSizeMinTextSize\":9,\"autoSizeMaxTextSize\":60,\"autoSizeStepGranularity\":2," +
        "\"autoSizePresetSizes\":\"12,14\",\"firstBaselineToTopHeight\":30,\"lastBaselineToBottomHeight\":20"
private const val CURSOR_ATTRS = "\"cursorColor\":\"#0000FF\",\"cursorErrorColor\":\"#FF0000\""

/** Android 7 (API 24, the library minimum): attrs that need a newer Android are skipped, nothing crashes. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [24])
class Android24GuardsTest {
    private val ctx = ContextThemeWrapper(RuntimeEnvironment24.app(), com.google.android.material.R.style.Theme_Material3_DayNight)

    init {
        BuiltinAdapters.registerAll(ctx)
    }

    @Test fun textAttrsThatNeedAndroid8Or9AreSkippedWithoutCrash() {
        val v = TextView(ctx)
        val baselineBefore = v.paint.fontMetricsInt.ascent
        FamilyAttrs.apply(v, blueprint("TextView", TEXT_ATTRS))
        assertEquals(baselineBefore, v.paint.fontMetricsInt.ascent)
        FamilyAttrs.restore(v)
        assertNotNull(textSnapshot(v))
    }

    @Test fun cursorColorsNeedAndroid10AndAreSkippedWithoutCrash() {
        val til = TextInputLayout(ctx)
        FamilyAttrs.apply(til, blueprint("TextInputLayout", CURSOR_ATTRS))
        FamilyAttrs.restore(til)
    }
}

/** Android 9 (API 28): autoSize and baseline attrs work, cursor colors (API 29) are still skipped. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [28])
class Android28GuardsTest {
    private val ctx = ContextThemeWrapper(RuntimeEnvironment24.app(), com.google.android.material.R.style.Theme_Material3_DayNight)

    init {
        BuiltinAdapters.registerAll(ctx)
    }

    @Test fun autoSizeAndBaselineAttrsApply() {
        val v = TextView(ctx)
        FamilyAttrs.apply(v, blueprint("TextView", TEXT_ATTRS))
        assertEquals(1, v.autoSizeTextType)
        val plain = TextView(ctx).apply {
            setFirstBaselineToTopHeight(30)
            setLastBaselineToBottomHeight(20)
        }
        assertEquals(plain.firstBaselineToTopHeight, v.firstBaselineToTopHeight)
        assertEquals(plain.lastBaselineToBottomHeight, v.lastBaselineToBottomHeight)
        FamilyAttrs.restore(v)
        assertNotNull(textSnapshot(v))
    }

    @Test fun cursorColorsAreStillSkippedBelowAndroid10() {
        val til = TextInputLayout(ctx)
        FamilyAttrs.apply(til, blueprint("TextInputLayout", CURSOR_ATTRS))
        FamilyAttrs.restore(til)
    }
}

/** Android 8 (API 26): autoSize works; baseline attrs (API 28) and cursor colors (API 29) are skipped. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [26])
class Android26GuardsTest {
    private val ctx = ContextThemeWrapper(RuntimeEnvironment24.app(), com.google.android.material.R.style.Theme_Material3_DayNight)

    init {
        BuiltinAdapters.registerAll(ctx)
    }

    @Test fun autoSizeAppliesButBaselineAttrsAreSkipped() {
        val v = TextView(ctx)
        FamilyAttrs.apply(v, blueprint("TextView", TEXT_ATTRS))
        assertEquals(1, v.autoSizeTextType)
        FamilyAttrs.restore(v)
        assertNotNull(textSnapshot(v))
    }

    @Test fun cursorColorsAreStillSkippedBelowAndroid10() {
        val til = TextInputLayout(ctx)
        FamilyAttrs.apply(til, blueprint("TextInputLayout", CURSOR_ATTRS))
        FamilyAttrs.restore(til)
    }
}

private object RuntimeEnvironment24 {
    fun app(): android.app.Application = org.robolectric.RuntimeEnvironment.getApplication()
}
