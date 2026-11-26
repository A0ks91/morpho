package com.morpho.view.adapter

import android.app.Application
import android.graphics.Typeface
import android.text.InputType
import android.widget.CheckBox
import android.widget.EditText
import android.widget.RadioGroup
import android.widget.SeekBar
import android.widget.TextView
import org.robolectric.RuntimeEnvironment
import com.morpho.core.inflate.ViewInflator
import com.morpho.core.parser.BlueprintCompiler
import com.morpho.core.parser.LayoutNode
import com.morpho.core.view.BuiltinAdapters
import com.morpho.core.view.ViewFactoryRegistry
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@org.junit.runner.RunWith(org.robolectric.RobolectricTestRunner::class)
class MoreWidgetsTest {
    private val context: Application get() = RuntimeEnvironment.getApplication()

    @Before fun setUp() {
        ViewFactoryRegistry.clear()
        BuiltinAdapters.registerAll(context)
    }

    private fun inflate(type: String, attrs: Map<String, Any>) =
        ViewInflator(context).inflate(BlueprintCompiler().compile(LayoutNode(type = type, attributes = attrs)))

    @Test fun editTextTakesHintInputTypeAndMaxLines() {
        val v = inflate("EditText", mapOf("hint" to "Email", "inputType" to "textEmailAddress", "maxLines" to 2)) as EditText
        assertEquals("Email", v.hint.toString())
        assertEquals(InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_EMAIL_ADDRESS, v.inputType)
        assertEquals(2, v.maxLines)
    }

    @Test fun textStyleAndText() {
        val v = inflate("TextView", mapOf("text" to "hi", "textStyle" to "bold|italic")) as TextView
        assertEquals("hi", v.text.toString())
        assertEquals(Typeface.BOLD_ITALIC, v.typeface.style)
    }

    @Test fun checkBoxChecked() {
        val v = inflate("CheckBox", mapOf("text" to "ok", "checked" to true)) as CheckBox
        assertTrue(v.isChecked)
    }

    @Test fun seekBarAndRadioGroup() {
        val s = inflate("SeekBar", mapOf("progressMax" to 50, "progress" to 20)) as SeekBar
        assertEquals(50, s.max); assertEquals(20, s.progress)
        assertTrue(inflate("RadioGroup", emptyMap()) is RadioGroup)
    }

    @Test fun everyNewTypeIsRegistered() {
        for (t in listOf("EditText", "TextInputEditText", "CheckBox", "RadioButton", "RadioGroup",
            "ToggleButton", "SeekBar", "ImageButton", "View", "Space")) {
            assertTrue(t, ViewFactoryRegistry.isRegistered(t))
        }
    }
}
