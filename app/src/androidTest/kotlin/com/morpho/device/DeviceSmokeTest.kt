package com.morpho.device

import android.view.ContextThemeWrapper
import android.view.View
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.morpho.core.inflate.ViewInflator
import com.morpho.core.parser.BlueprintCompiler
import com.morpho.core.parser.MoshiStreamingParser
import com.morpho.core.pool.ViewPool
import com.morpho.core.view.BuiltinAdapters
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Runs on a real device or emulator, any Android version from API 24. It checks that the guarded attrs
 * (the ones that need a newer Android or a newer Material) never crash on this device, and that the key views
 * inflate to their own classes. Run with: ./gradlew :app:connectedDebugAndroidTest
 */
@RunWith(AndroidJUnit4::class)
class DeviceSmokeTest {
    private val ctx = ContextThemeWrapper(
        InstrumentationRegistry.getInstrumentation().targetContext,
        com.google.android.material.R.style.Theme_Material3_DayNight,
    )

    @Before fun setUp() {
        BuiltinAdapters.registerAll(ctx)
        ViewPool.reset()
    }

    private fun inflate(type: String, attrs: String = ""): View {
        val json = """{"version":1,"root":{"type":"$type","attributes":{$attrs}}}"""
        return ViewInflator(ctx).inflate(BlueprintCompiler().compile(MoshiStreamingParser().parse(json.byteInputStream())))
    }

    @Test fun keyViewsInflateToTheirOwnClass() {
        val types = mapOf(
            "TextView" to "android.widget.TextView",
            "Button" to "android.widget.Button",
            "LinearLayout" to "android.widget.LinearLayout",
            "FrameLayout" to "android.widget.FrameLayout",
            "RecyclerView" to "androidx.recyclerview.widget.RecyclerView",
            "MaterialButton" to "com.google.android.material.button.MaterialButton",
            "MaterialCardView" to "com.google.android.material.card.MaterialCardView",
            "NavigationRailView" to "com.google.android.material.navigationrail.NavigationRailView",
            "TextInputLayout" to "com.google.android.material.textfield.TextInputLayout",
            "Slider" to "com.google.android.material.slider.Slider",
            "Chip" to "com.google.android.material.chip.Chip",
            "AppCompatButton" to "androidx.appcompat.widget.AppCompatButton",
        )
        for ((type, cls) in types) assertEquals(type, cls, inflate(type).javaClass.name)
    }

    @Test fun textAttrsThatNeedANewerAndroidNeverCrash() {
        // autoSize needs API 26, the baseline attrs need API 28: older devices skip them.
        val v = inflate("TextView", "\"text\":\"hi\",\"autoSizeTextType\":\"uniform\",\"firstBaselineToTopHeight\":\"8dp\",\"lastBaselineToBottomHeight\":\"8dp\"")
        assertNotNull(v)
    }

    @Test fun cursorColorOnTextInputNeverCrashes() {
        // cursorColor needs API 29: older devices skip it.
        assertNotNull(inflate("TextInputLayout", "\"cursorColor\":\"#FF0000\""))
    }

    @Test fun sliderTickModesNeverCrash() {
        assertNotNull(inflate("Slider", "\"tickVisibilityMode\":\"hidden\""))
    }
}
